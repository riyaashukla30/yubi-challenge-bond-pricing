package com.riya.bond.api;

import com.riya.bond.core.BatchPricer;
import com.riya.bond.core.Bond;
import com.riya.bond.core.CashFlow;
import com.riya.bond.core.DemandElasticity;
import com.riya.bond.core.DiscountCurve;
import com.riya.bond.core.PriceResult;
import com.riya.bond.core.PricingEngine;
import com.riya.bond.core.Schedule;
import jakarta.annotation.PreDestroy;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class BondController {

    private static final int MAX_BATCH = 10_000;

    public record PriceRequest(Bond bond, LocalDate settlement, Double yield) {
    }

    public record YieldRequest(Bond bond, LocalDate settlement, Double cleanPrice) {
    }

    public record CurveRequest(Bond bond, LocalDate settlement,
                               Map<Double, Double> zeroRates, double spread) {
    }

    private final PricingEngine engine = new PricingEngine();
    private final BatchPricer batch = new BatchPricer(Runtime.getRuntime().availableProcessors());

    @PostMapping("/price")
    public PriceResult price(@RequestBody PriceRequest r) {
        require(r.bond(), "bond");
        require(r.yield(), "yield");
        return engine.priceFromYield(r.bond(), r.settlement(), r.yield());
    }

    @PostMapping("/yield")
    public Map<String, Double> solveYield(@RequestBody YieldRequest r) {
        require(r.bond(), "bond");
        require(r.cleanPrice(), "cleanPrice");
        return Map.of("yield", engine.yieldFromCleanPrice(r.bond(), r.settlement(), r.cleanPrice()));
    }

    @PostMapping("/curve-price")
    public Map<String, Double> curvePrice(@RequestBody CurveRequest r) {
        require(r.bond(), "bond");
        DiscountCurve curve = new DiscountCurve(r.zeroRates());
        return Map.of("dirtyPrice",
                engine.priceFromCurve(r.bond(), r.settlement(), curve, r.spread()));
    }

    @PostMapping("/cashflows")
    public List<CashFlow> cashFlows(@RequestBody Bond bond) {
        return Schedule.build(bond);
    }

    @PostMapping("/price/batch")
    public List<BatchPricer.Response> priceBatch(@RequestBody List<BatchPricer.Request> requests) {
        if (requests.size() > MAX_BATCH) {
            throw new IllegalArgumentException("batch limit is " + MAX_BATCH);
        }
        return batch.price(requests);
    }

    @PostMapping("/elasticity")
    public DemandElasticity.Result elasticity(@RequestBody List<DemandElasticity.Observation> data) {
        return DemandElasticity.estimate(data);
    }

    @PreDestroy
    void shutdown() {
        batch.close();
    }

    private static void require(Object value, String name) {
        if (value == null) {
            throw new IllegalArgumentException(name + " is required");
        }
    }
}
