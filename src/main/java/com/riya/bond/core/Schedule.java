package com.riya.bond.core;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Builds coupon periods backwards from maturity, so any odd (stub) period is the first one. */
public final class Schedule {

    private Schedule() {
    }

    public static List<CashFlow> build(Bond bond) {
        int months = 12 / bond.frequency();

        // Regular coupon dates, newest first, until we reach or pass the issue date.
        List<LocalDate> dates = new ArrayList<>();
        dates.add(bond.maturityDate());
        for (int i = 1; dates.get(dates.size() - 1).isAfter(bond.issueDate()); i++) {
            dates.add(shift(bond.maturityDate(), -i * months));
        }
        Collections.reverse(dates);

        for (LocalDate date : bond.repayments().keySet()) {
            if (!dates.contains(date) || !date.isAfter(bond.issueDate())) {
                throw new IllegalArgumentException("repayment date " + date + " is not a coupon date");
            }
        }

        List<CashFlow> flows = new ArrayList<>();
        double outstanding = Bond.FACE;
        for (int i = 1; i < dates.size(); i++) {
            LocalDate refStart = dates.get(i - 1);
            LocalDate end = dates.get(i);
            LocalDate start = refStart.isBefore(bond.issueDate()) ? bond.issueDate() : refStart;

            double periods = 1.0;
            if (!start.equals(refStart)) {
                periods = ChronoUnit.DAYS.between(start, end)
                        / (double) ChronoUnit.DAYS.between(refStart, end);
            }

            double fraction = bond.dayCount()
                    .yearFraction(start, end, refStart, end, bond.frequency());
            // A regular 30/360 period pays exactly rate / frequency, even around February.
            boolean thirty = bond.dayCount() == DayCount.THIRTY_360
                    || bond.dayCount() == DayCount.THIRTY_E_360;
            if (thirty && periods == 1.0) {
                fraction = 1.0 / bond.frequency();
            }

            double principal = end.equals(bond.maturityDate())
                    ? outstanding
                    : Math.min(outstanding, bond.repayments().getOrDefault(end, 0.0));

            flows.add(new CashFlow(start, end, bond.businessDay().adjust(end), outstanding,
                    outstanding * bond.couponRate() * fraction, principal, periods));

            outstanding -= principal;
            if (outstanding <= 1e-9) {
                break;
            }
        }
        return flows;
    }

    /** Adds months to the maturity date and keeps month-end bonds on month-ends. */
    private static LocalDate shift(LocalDate maturity, int months) {
        LocalDate date = maturity.plusMonths(months);
        boolean monthEnd = maturity.getDayOfMonth() == maturity.lengthOfMonth();
        return monthEnd ? date.withDayOfMonth(date.lengthOfMonth()) : date;
    }
}
