package com.riya.bond.core;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** Prices many bonds on a fixed thread pool. Output order matches input order. */
public final class BatchPricer implements AutoCloseable {

    public record Request(String id, Bond bond, LocalDate settlement, double yield) {
    }

    /** Exactly one of result and error is set, so one bad bond cannot fail the batch. */
    public record Response(String id, PriceResult result, String error) {
    }

    private final PricingEngine engine = new PricingEngine();
    private final ExecutorService pool;

    public BatchPricer(int threads) {
        this.pool = Executors.newFixedThreadPool(threads);
    }

    public List<Response> price(List<Request> requests) {
        List<Future<Response>> futures = new ArrayList<>(requests.size());
        for (Request request : requests) {
            futures.add(pool.submit(() -> priceOne(request)));
        }
        List<Response> responses = new ArrayList<>(requests.size());
        try {
            for (Future<Response> future : futures) {
                responses.add(future.get());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("batch interrupted", e);
        } catch (ExecutionException e) {
            throw new IllegalStateException("batch failed", e.getCause());
        }
        return responses;
    }

    private Response priceOne(Request r) {
        if (r == null) {
            return new Response(null, null, "request is empty");
        }
        try {
            if (r.bond() == null) {
                throw new IllegalArgumentException("bond is required");
            }
            return new Response(r.id(), engine.priceFromYield(r.bond(), r.settlement(), r.yield()), null);
        } catch (IllegalArgumentException e) {
            return new Response(r.id(), null, e.getMessage());
        }
    }

    @Override
    public void close() {
        pool.shutdown();
    }
}
