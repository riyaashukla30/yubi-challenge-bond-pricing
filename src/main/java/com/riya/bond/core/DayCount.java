package com.riya.bond.core;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** Market conventions that turn two dates into a fraction of a year. */
public enum DayCount {
    THIRTY_360, THIRTY_E_360, ACT_360, ACT_365F, ACT_ACT_ICMA;

    /**
     * refStart and refEnd are the regular coupon period around the dates.
     * Only ACT/ACT ICMA needs them.
     */
    public double yearFraction(LocalDate start, LocalDate end,
                               LocalDate refStart, LocalDate refEnd, int frequency) {
        return switch (this) {
            case THIRTY_360 -> thirty360(start, end, false);
            case THIRTY_E_360 -> thirty360(start, end, true);
            case ACT_360 -> days(start, end) / 360.0;
            case ACT_365F -> days(start, end) / 365.0;
            case ACT_ACT_ICMA -> days(start, end) / (double) (days(refStart, refEnd) * frequency);
        };
    }

    private static long days(LocalDate start, LocalDate end) {
        return ChronoUnit.DAYS.between(start, end);
    }

    private static double thirty360(LocalDate start, LocalDate end, boolean european) {
        int d1 = Math.min(start.getDayOfMonth(), 30);
        int d2 = end.getDayOfMonth();
        if (d2 == 31 && (european || d1 == 30)) {
            d2 = 30;
        }
        int days = 360 * (end.getYear() - start.getYear())
                + 30 * (end.getMonthValue() - start.getMonthValue())
                + (d2 - d1);
        return days / 360.0;
    }
}
