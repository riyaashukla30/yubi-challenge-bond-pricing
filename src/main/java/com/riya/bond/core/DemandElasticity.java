package com.riya.bond.core;

import java.util.List;

/**
 * Price elasticity of demand from observed (price, quantity demanded) pairs.
 * Fits ln(quantity) = a + e * ln(price) by least squares; e is the elasticity.
 */
public final class DemandElasticity {

    public record Observation(double price, double quantity) {
    }

    public record Result(double elasticity, double rSquared) {
    }

    private DemandElasticity() {
    }

    public static Result estimate(List<Observation> data) {
        if (data == null || data.size() < 2) {
            throw new IllegalArgumentException("need at least 2 observations");
        }
        for (Observation o : data) {
            if (o == null || !(o.price() > 0) || !(o.quantity() > 0)) {
                throw new IllegalArgumentException("price and quantity must be positive");
            }
        }
        double meanX = data.stream().mapToDouble(o -> Math.log(o.price())).average().orElseThrow();
        double meanY = data.stream().mapToDouble(o -> Math.log(o.quantity())).average().orElseThrow();

        double sxx = 0;
        double sxy = 0;
        double syy = 0;
        for (Observation o : data) {
            double dx = Math.log(o.price()) - meanX;
            double dy = Math.log(o.quantity()) - meanY;
            sxx += dx * dx;
            sxy += dx * dy;
            syy += dy * dy;
        }
        if (sxx < 1e-18) {
            throw new IllegalArgumentException("prices must not all be the same");
        }
        double rSquared = syy < 1e-18 ? 1.0 : (sxy * sxy) / (sxx * syy);
        return new Result(sxy / sxx, rSquared);
    }
}
