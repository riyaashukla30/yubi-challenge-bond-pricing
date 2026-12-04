package com.riya.bond.core;

/** All price values are per 100 face. dv01 is the price change for a 1 basis point move. */
public record PriceResult(double dirtyPrice, double cleanPrice, double accruedInterest,
                          double yield, double macaulayDuration, double modifiedDuration,
                          double convexity, double dv01) {
}
