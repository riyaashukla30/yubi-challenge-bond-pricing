package com.riya.bond;

import com.riya.bond.core.BatchPricer;
import com.riya.bond.core.Bond;
import com.riya.bond.core.BusinessDay;
import com.riya.bond.core.CashFlow;
import com.riya.bond.core.DayCount;
import com.riya.bond.core.DemandElasticity;
import com.riya.bond.core.DiscountCurve;
import com.riya.bond.core.PriceResult;
import com.riya.bond.core.PricingEngine;
import com.riya.bond.core.Schedule;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PricingEngineTest {

    private final PricingEngine engine = new PricingEngine();

    private static LocalDate date(String text) {
        return LocalDate.parse(text);
    }

    private static Bond bond(String issue, String maturity, double coupon, int freq, DayCount dc) {
        return new Bond(date(issue), date(maturity), coupon, freq, dc, BusinessDay.NONE, Map.of());
    }

    // Reference values below are the published examples for Excel PRICE, YIELD and MDURATION.

    @Test
    void matchesExcelPriceExample() {
        Bond b = bond("2007-11-15", "2017-11-15", 0.0575, 2, DayCount.THIRTY_360);
        assertEquals(94.63436162,
                engine.priceFromYield(b, date("2008-02-15"), 0.065).cleanPrice(), 1e-7);
    }

    @Test
    void matchesExcelYieldExample() {
        Bond b = bond("2007-11-15", "2016-11-15", 0.0575, 2, DayCount.THIRTY_360);
        assertEquals(0.065, engine.yieldFromCleanPrice(b, date("2008-02-15"), 95.04287), 1e-6);
    }

    @Test
    void matchesExcelModifiedDurationExample() {
        Bond b = bond("2008-01-01", "2016-01-01", 0.08, 2, DayCount.ACT_ACT_ICMA);
        assertEquals(5.736, engine.priceFromYield(b, date("2008-01-01"), 0.09).modifiedDuration(), 5e-4);
    }

    @Test
    void parBondPricesAtPar() {
        Bond b = bond("2026-01-15", "2031-01-15", 0.08, 2, DayCount.THIRTY_360);
        assertEquals(100.0, engine.priceFromYield(b, date("2026-01-15"), 0.08).cleanPrice(), 1e-9);
    }

    @Test
    void invariantsHoldOnRandomBonds() {
        Random random = new Random(7);
        int[] frequencies = {1, 2, 4, 12};
        for (int i = 0; i < 2000; i++) {
            LocalDate issue = date("2020-01-01").plusDays(random.nextInt(2000));
            LocalDate maturity = issue.plusDays(200 + random.nextInt(10000));
            Bond b = new Bond(issue, maturity, random.nextDouble() * 0.15,
                    frequencies[random.nextInt(4)], DayCount.values()[random.nextInt(5)],
                    BusinessDay.FOLLOWING, Map.of());
            LocalDate settlement = issue.plusDays(random.nextInt(190));
            double yield = random.nextDouble() * 0.20;

            PriceResult r = engine.priceFromYield(b, settlement, yield);
            String context = b + " settlement=" + settlement + " yield=" + yield;

            assertEquals(r.dirtyPrice(), r.cleanPrice() + r.accruedInterest(), 1e-9, context);
            assertTrue(r.accruedInterest() >= 0, context);
            assertTrue(engine.priceFromYield(b, settlement, yield + 0.01).dirtyPrice()
                    < r.dirtyPrice(), context);
            assertEquals(yield,
                    engine.yieldFromCleanPrice(b, settlement, r.cleanPrice()), 1e-8, context);
            assertEquals(100.0, Schedule.build(b).stream()
                    .mapToDouble(CashFlow::principal).sum(), 1e-9, context);
        }
    }

    @Test
    void durationAndConvexityMatchNumericalDerivatives() {
        Bond b = bond("2025-03-15", "2035-03-15", 0.09, 4, DayCount.ACT_365F);
        LocalDate s = date("2026-12-03");
        double h = 1e-4;
        PriceResult mid = engine.priceFromYield(b, s, 0.08);
        double up = engine.priceFromYield(b, s, 0.08 + h).dirtyPrice();
        double down = engine.priceFromYield(b, s, 0.08 - h).dirtyPrice();

        assertEquals((down - up) / (2 * h * mid.dirtyPrice()), mid.modifiedDuration(), 1e-5);
        assertEquals((up + down - 2 * mid.dirtyPrice()) / (h * h * mid.dirtyPrice()),
                mid.convexity(), 1e-2);
    }

    @Test
    void flatCurveAgreesWithYield() {
        Bond b = bond("2025-03-15", "2030-03-15", 0.09, 2, DayCount.THIRTY_360);
        LocalDate s = date("2026-12-03");
        DiscountCurve flat = new DiscountCurve(Map.of(1.0, 0.07));
        assertEquals(engine.priceFromYield(b, s, 0.08).dirtyPrice(),
                engine.priceFromCurve(b, s, flat, 0.01), 1e-9);
    }

    @Test
    void curveInterpolatesAndStaysFlatAtEnds() {
        DiscountCurve curve = new DiscountCurve(Map.of(1.0, 0.06, 3.0, 0.08));
        assertEquals(0.07, curve.zeroRate(2.0), 1e-12);
        assertEquals(0.06, curve.zeroRate(0.25), 1e-12);
        assertEquals(0.08, curve.zeroRate(30), 1e-12);
    }

    @Test
    void dayCountsDifferAsExpected() {
        LocalDate a = date("2026-01-31");
        LocalDate b = date("2026-03-31");
        assertEquals(60 / 360.0, DayCount.THIRTY_360.yearFraction(a, b, a, b, 2), 1e-12);
        assertEquals(59 / 360.0, DayCount.ACT_360.yearFraction(a, b, a, b, 2), 1e-12);
        assertEquals(59 / 365.0, DayCount.ACT_365F.yearFraction(a, b, a, b, 2), 1e-12);
    }

    @Test
    void monthEndScheduleAndShortFirstStub() {
        Bond b = bond("2026-04-10", "2028-02-29", 0.08, 2, DayCount.ACT_ACT_ICMA);
        List<CashFlow> flows = Schedule.build(b);
        assertEquals(date("2026-08-31"), flows.get(0).accrualEnd());
        assertEquals(date("2027-02-28"), flows.get(1).accrualEnd());
        assertTrue(flows.get(0).periods() < 1);
        assertTrue(flows.get(0).coupon() < flows.get(1).coupon());
    }

    @Test
    void zeroDayThirty360StubGivesNumbersNotNaN() {
        Bond b = bond("2026-01-30", "2027-01-31", 0.08, 2, DayCount.THIRTY_360);
        PriceResult r = engine.priceFromYield(b, date("2026-01-30"), 0.09);
        assertEquals(0.0, r.accruedInterest());
        assertTrue(Double.isFinite(r.cleanPrice()));
    }

    @Test
    void weekendPaymentsMove() {
        // 31 Jan 2026 is a Saturday.
        assertEquals(date("2026-02-02"), BusinessDay.FOLLOWING.adjust(date("2026-01-31")));
        assertEquals(date("2026-01-30"), BusinessDay.MODIFIED_FOLLOWING.adjust(date("2026-01-31")));
    }

    @Test
    void amortisingBondRepaysExactlyFaceValue() {
        Bond b = new Bond(date("2025-03-15"), date("2028-03-15"), 0.10, 1, DayCount.THIRTY_360,
                BusinessDay.NONE, Map.of(date("2026-03-15"), 40.0, date("2027-03-15"), 30.0));
        List<CashFlow> flows = Schedule.build(b);
        assertEquals(10.0, flows.get(0).coupon(), 1e-9);
        assertEquals(6.0, flows.get(1).coupon(), 1e-9);
        assertEquals(3.0, flows.get(2).coupon(), 1e-9);
        assertEquals(30.0, flows.get(2).principal(), 1e-9);
    }

    @Test
    void rejectsBadInput() {
        Bond b = bond("2025-03-15", "2028-03-15", 0.10, 2, DayCount.THIRTY_360);
        assertThrows(IllegalArgumentException.class,
                () -> bond("2028-03-15", "2025-03-15", 0.10, 2, DayCount.THIRTY_360));
        assertThrows(IllegalArgumentException.class,
                () -> bond("2025-03-15", "2028-03-15", Double.NaN, 2, DayCount.THIRTY_360));
        assertThrows(IllegalArgumentException.class,
                () -> bond("2025-03-15", "2028-03-15", 0.10, 3, DayCount.THIRTY_360));
        assertThrows(IllegalArgumentException.class,
                () -> engine.priceFromYield(b, date("2028-03-15"), 0.08));
        assertThrows(IllegalArgumentException.class,
                () -> engine.priceFromYield(b, date("2024-01-01"), 0.08));
        assertThrows(IllegalArgumentException.class,
                () -> engine.priceFromYield(b, date("2026-01-01"), Double.NaN));
        assertThrows(IllegalArgumentException.class,
                () -> engine.yieldFromCleanPrice(b, date("2026-01-01"), 1_000_000));
    }

    @Test
    void batchKeepsOrderIsolatesErrorsAndIsDeterministic() {
        Bond b = bond("2025-03-15", "2030-03-15", 0.09, 2, DayCount.ACT_365F);
        List<BatchPricer.Request> requests = new ArrayList<>();
        for (int i = 0; i < 1000; i++) {
            LocalDate s = i == 500 ? date("2040-01-01") : date("2026-12-03");
            requests.add(new BatchPricer.Request("id" + i, b, s, 0.05 + i * 1e-5));
        }
        try (BatchPricer pricer = new BatchPricer(8)) {
            List<BatchPricer.Response> first = pricer.price(requests);
            assertEquals(first, pricer.price(requests));
            for (int i = 0; i < 1000; i++) {
                assertEquals("id" + i, first.get(i).id());
            }
            assertNull(first.get(500).result());
            assertNotNull(first.get(500).error());
            assertEquals(engine.priceFromYield(b, date("2026-12-03"), 0.05), first.get(0).result());
        }
    }

    @Test
    void recoversKnownDemandElasticity() {
        List<DemandElasticity.Observation> data = new ArrayList<>();
        for (double price = 90; price <= 110; price += 2) {
            data.add(new DemandElasticity.Observation(price, 1e9 * Math.pow(price, -2.5)));
        }
        DemandElasticity.Result r = DemandElasticity.estimate(data);
        assertEquals(-2.5, r.elasticity(), 1e-9);
        assertEquals(1.0, r.rSquared(), 1e-9);
    }
}
