package com.riya.bond.core;

import java.time.LocalDate;

/**
 * One coupon period.
 * periods is the length of this period measured in regular periods (1.0 unless it is a stub).
 */
public record CashFlow(LocalDate accrualStart, LocalDate accrualEnd, LocalDate paymentDate,
                       double outstanding, double coupon, double principal, double periods) {

    public double amount() {
        return coupon + principal;
    }
}
