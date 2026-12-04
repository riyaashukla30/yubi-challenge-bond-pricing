package com.riya.bond;

import com.riya.bond.core.BatchPricer;
import com.riya.bond.core.Bond;
import com.riya.bond.core.BusinessDay;
import com.riya.bond.core.DayCount;
import com.riya.bond.core.PriceResult;
import com.riya.bond.core.PricingEngine;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Prices sample bonds and runs a benchmark. No framework needed. */
public final class Demo {

    public static void main(String[] args) {
        samples();
        benchmark();
    }

    private static void samples() {
        PricingEngine engine = new PricingEngine();
        LocalDate settlement = LocalDate.of(2026, 12, 3);
        Map<String, Bond> bonds = Map.of(
                "A: 5y semi-annual 30/360", bond(2025, 2031, 0.08, 2, DayCount.THIRTY_360, Map.of()),
                "B: 3y quarterly ACT/365F", bond(2026, 2029, 0.095, 4, DayCount.ACT_365F, Map.of()),
                "C: zero coupon", bond(2026, 2030, 0.0, 1, DayCount.ACT_ACT_ICMA, Map.of()),
                "D: amortising", bond(2025, 2030, 0.10, 2, DayCount.ACT_ACT_ICMA,
                        Map.of(LocalDate.of(2028, 3, 15), 40.0, LocalDate.of(2029, 3, 15), 30.0)));

        System.out.println("Sample bonds at 9% yield, settlement " + settlement);
        bonds.keySet().stream().sorted().forEach(name -> {
            PriceResult r = engine.priceFromYield(bonds.get(name), settlement, 0.09);
            System.out.printf("%-28s clean=%.6f accrued=%.6f modDur=%.4f dv01=%.6f%n",
                    name, r.cleanPrice(), r.accruedInterest(), r.modifiedDuration(), r.dv01());
        });
    }

    private static Bond bond(int issueYear, int maturityYear, double coupon, int frequency,
                             DayCount dayCount, Map<LocalDate, Double> repayments) {
        return new Bond(LocalDate.of(issueYear, 3, 15), LocalDate.of(maturityYear, 3, 15), coupon,
                frequency, dayCount, BusinessDay.MODIFIED_FOLLOWING, repayments);
    }

    private static void benchmark() {
        List<BatchPricer.Request> requests = randomRequests(100_000, 42);
        int cores = Runtime.getRuntime().availableProcessors();
        System.out.printf("%nBenchmark: %d random bonds, %d cores, Java %s%n",
                requests.size(), cores, System.getProperty("java.version"));

        PricingEngine engine = new PricingEngine();
        long[] nanos = new long[requests.size()];
        for (int round = 0; round < 3; round++) { // earlier rounds warm up the JIT
            for (int i = 0; i < requests.size(); i++) {
                BatchPricer.Request r = requests.get(i);
                long start = System.nanoTime();
                engine.priceFromYield(r.bond(), r.settlement(), r.yield());
                nanos[i] = System.nanoTime() - start;
            }
        }
        Arrays.sort(nanos);
        System.out.printf("Single thread latency: p50=%.1f us, p99=%.1f us%n",
                nanos[nanos.length / 2] / 1000.0, nanos[nanos.length * 99 / 100] / 1000.0);

        for (int threads : new int[] {1, cores}) {
            try (BatchPricer pricer = new BatchPricer(threads)) {
                pricer.price(requests);
                long start = System.nanoTime();
                pricer.price(requests);
                double seconds = (System.nanoTime() - start) / 1e9;
                System.out.printf("Batch throughput, %d thread(s): %.0f bonds/sec%n",
                        threads, requests.size() / seconds);
            }
        }
    }

    private static List<BatchPricer.Request> randomRequests(int count, long seed) {
        Random random = new Random(seed);
        int[] frequencies = {1, 2, 4, 12};
        List<BatchPricer.Request> requests = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            LocalDate issue = LocalDate.of(2020, 1, 1).plusDays(random.nextInt(2000));
            Bond bond = new Bond(issue, issue.plusMonths(84 + random.nextInt(277)),
                    random.nextDouble() * 0.15, frequencies[random.nextInt(4)],
                    DayCount.values()[random.nextInt(DayCount.values().length)],
                    BusinessDay.FOLLOWING, Map.of());
            requests.add(new BatchPricer.Request("B" + i, bond,
                    LocalDate.of(2026, 12, 3), random.nextDouble() * 0.20));
        }
        return requests;
    }
}
