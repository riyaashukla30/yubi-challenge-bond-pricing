package com.riya.bond.core;

import java.time.LocalDate;
import java.util.Map;
import java.util.TreeMap;

/**
 * Term sheet of a fixed rate bond.
 * couponRate is a decimal (0.08 means 8%). Prices are per 100 of face value.
 * repayments maps a coupon date to the principal repaid on it (for amortising bonds).
 */
public record Bond(LocalDate issueDate, LocalDate maturityDate, double couponRate, int frequency,
                   DayCount dayCount, BusinessDay businessDay, Map<LocalDate, Double> repayments) {

    public static final double FACE = 100.0;

    public Bond {
        if (issueDate == null || maturityDate == null || dayCount == null) {
            throw new IllegalArgumentException("issueDate, maturityDate and dayCount are required");
        }
        if (!maturityDate.isAfter(issueDate)) {
            throw new IllegalArgumentException("maturityDate must be after issueDate");
        }
        if (maturityDate.isAfter(issueDate.plusYears(100))) {
            throw new IllegalArgumentException("tenor above 100 years is not supported");
        }
        if (!(couponRate >= 0 && couponRate <= 1)) {
            throw new IllegalArgumentException("couponRate must be between 0 and 1");
        }
        if (frequency != 1 && frequency != 2 && frequency != 4 && frequency != 12) {
            throw new IllegalArgumentException("frequency must be 1, 2, 4 or 12");
        }
        businessDay = businessDay == null ? BusinessDay.NONE : businessDay;
        repayments = repayments == null ? Map.of() : new TreeMap<>(repayments);

        double total = 0;
        for (Double amount : repayments.values()) {
            if (amount == null || !(amount > 0)) {
                throw new IllegalArgumentException("every repayment must be positive");
            }
            total += amount;
        }
        if (total > FACE + 1e-9) {
            throw new IllegalArgumentException("repayments cannot exceed face value of 100");
        }
    }
}
