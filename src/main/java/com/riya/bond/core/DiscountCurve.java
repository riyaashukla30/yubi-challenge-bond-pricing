package com.riya.bond.core;

import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;

/**
 * Zero curve: tenor in years to zero rate (decimal).
 * Linear between points, flat before the first and after the last point.
 */
public final class DiscountCurve {

    private final NavigableMap<Double, Double> points;

    public DiscountCurve(Map<Double, Double> zeroRates) {
        if (zeroRates == null || zeroRates.isEmpty()) {
            throw new IllegalArgumentException("curve needs at least one point");
        }
        for (Map.Entry<Double, Double> point : zeroRates.entrySet()) {
            Double rate = point.getValue();
            if (!(point.getKey() > 0) || rate == null || !(rate > -0.5 && rate < 10)) {
                throw new IllegalArgumentException("invalid curve point: " + point);
            }
        }
        this.points = new TreeMap<>(zeroRates);
    }

    public double zeroRate(double years) {
        Map.Entry<Double, Double> low = points.floorEntry(years);
        Map.Entry<Double, Double> high = points.ceilingEntry(years);
        if (low == null) {
            return high.getValue();
        }
        if (high == null || low.getKey().equals(high.getKey())) {
            return low.getValue();
        }
        double weight = (years - low.getKey()) / (high.getKey() - low.getKey());
        return low.getValue() + weight * (high.getValue() - low.getValue());
    }
}
