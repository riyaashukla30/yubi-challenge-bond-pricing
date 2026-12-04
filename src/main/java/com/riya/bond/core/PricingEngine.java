package com.riya.bond.core;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * Stateless pricing functions, safe to call from many threads.
 * Yield compounds at the coupon frequency. StrictMath keeps results identical across machines.
 */
public final class PricingEngine {

    private static final double MIN_YIELD = -0.5;
    private static final double MAX_YIELD = 10.0;

    /** A future payment: amount and its distance from settlement in coupon periods. */
    private record Payment(double amount, double periods) {
    }

    private record Position(List<Payment> payments, double accrued) {
    }

    public PriceResult priceFromYield(Bond bond, LocalDate settlement, double yield) {
        if (!(yield >= MIN_YIELD && yield <= MAX_YIELD)) {
            throw new IllegalArgumentException("yield must be between -0.5 and 10");
        }
        Position position = position(bond, settlement);
        int f = bond.frequency();
        double base = 1 + yield / f;

        double dirty = 0;
        double weightedTime = 0;
        double weightedConvexity = 0;
        for (Payment p : position.payments()) {
            double pv = p.amount() / StrictMath.pow(base, p.periods());
            dirty += pv;
            weightedTime += pv * p.periods() / f;
            weightedConvexity += pv * p.periods() * (p.periods() + 1);
        }
        double macaulay = weightedTime / dirty;
        double modified = macaulay / base;
        double convexity = weightedConvexity / (dirty * f * f * base * base);

        return new PriceResult(dirty, dirty - position.accrued(), position.accrued(), yield,
                macaulay, modified, convexity, modified * dirty * 0.0001);
    }

    /** Discounts each payment at its own zero rate (plus a spread). Returns the dirty price. */
    public double priceFromCurve(Bond bond, LocalDate settlement,
                                 DiscountCurve curve, double spread) {
        int f = bond.frequency();
        double dirty = 0;
        for (Payment p : position(bond, settlement).payments()) {
            double base = 1 + (curve.zeroRate(p.periods() / f) + spread) / f;
            if (!(base > 0)) {
                throw new IllegalArgumentException("zero rate plus spread is too negative");
            }
            dirty += p.amount() / StrictMath.pow(base, p.periods());
        }
        return dirty;
    }

    /**
     * Newton's method, falling back to bisection whenever a step leaves the bracket.
     * Price falls as yield rises, so the bracket always closes on the single answer.
     */
    public double yieldFromCleanPrice(Bond bond, LocalDate settlement, double cleanPrice) {
        if (!(cleanPrice > 0) || Double.isInfinite(cleanPrice)) {
            throw new IllegalArgumentException("cleanPrice must be a positive number");
        }
        double low = MIN_YIELD;
        double high = MAX_YIELD;
        if (cleanPrice > priceFromYield(bond, settlement, low).cleanPrice()
                || cleanPrice < priceFromYield(bond, settlement, high).cleanPrice()) {
            throw new IllegalArgumentException("no yield between -0.5 and 10 gives this price");
        }
        double guess = Math.max(bond.couponRate(), 0.05);
        for (int i = 0; i < 200; i++) {
            PriceResult result = priceFromYield(bond, settlement, guess);
            double error = result.cleanPrice() - cleanPrice;
            if (Math.abs(error) < 1e-10) {
                return guess;
            }
            if (error > 0) {
                low = guess;
            } else {
                high = guess;
            }
            double next = guess + error / (result.modifiedDuration() * result.dirtyPrice());
            guess = (next > low && next < high) ? next : (low + high) / 2;
            if (high - low < 1e-14) {
                return guess;
            }
        }
        throw new IllegalStateException("yield did not converge");
    }

    private Position position(Bond bond, LocalDate settlement) {
        if (settlement == null || settlement.isBefore(bond.issueDate())) {
            throw new IllegalArgumentException("settlement must be on or after issueDate");
        }
        List<Payment> payments = new ArrayList<>();
        double accrued = 0;
        double periods = 0;
        for (CashFlow flow : Schedule.build(bond)) {
            // A coupon dated on or before settlement belongs to the seller.
            if (!flow.accrualEnd().isAfter(settlement)) {
                continue;
            }
            if (payments.isEmpty()) {
                double elapsed = elapsedShare(bond, flow, settlement);
                accrued = flow.coupon() * elapsed;
                periods = flow.periods() * (1 - elapsed);
            } else {
                periods += flow.periods();
            }
            payments.add(new Payment(flow.amount(), periods));
        }
        if (payments.isEmpty()) {
            throw new IllegalArgumentException("bond has already matured or been repaid");
        }
        return new Position(payments, accrued);
    }

    /** Share of the current coupon period that has passed, using the bond's day count. */
    private double elapsedShare(Bond bond, CashFlow flow, LocalDate settlement) {
        LocalDate start = flow.accrualStart();
        LocalDate end = flow.accrualEnd();
        int f = bond.frequency();
        if (bond.dayCount() == DayCount.ACT_ACT_ICMA) {
            return ChronoUnit.DAYS.between(start, settlement)
                    / (double) ChronoUnit.DAYS.between(start, end);
        }
        double total = bond.dayCount().yearFraction(start, end, start, end, f);
        double done = bond.dayCount().yearFraction(start, settlement, start, end, f);
        // A very short stub (30th to 31st) has zero days under 30/360.
        return total == 0 ? 0 : Math.min(1.0, done / total);
    }
}
