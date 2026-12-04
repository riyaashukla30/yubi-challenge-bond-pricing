package com.riya.bond.core;

import java.time.DayOfWeek;
import java.time.LocalDate;

/** Moves a payment date that falls on a weekend. Holiday calendars are not modelled. */
public enum BusinessDay {
    NONE, FOLLOWING, MODIFIED_FOLLOWING;

    public LocalDate adjust(LocalDate date) {
        if (this == NONE) {
            return date;
        }
        LocalDate next = date;
        while (isWeekend(next)) {
            next = next.plusDays(1);
        }
        if (this == MODIFIED_FOLLOWING && next.getMonth() != date.getMonth()) {
            next = date;
            while (isWeekend(next)) {
                next = next.minusDays(1);
            }
        }
        return next;
    }

    private static boolean isWeekend(LocalDate date) {
        DayOfWeek day = date.getDayOfWeek();
        return day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY;
    }
}
