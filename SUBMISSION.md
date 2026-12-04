# Submission: Problem 1 – High-Precision Bond Pricing Engine

Candidate Name: Riya Shukla
Institution & Roll Identifier: VIT Bhopal | [23BCE11293]
GitHub Repository Link: [https://github.com/riyaashukla30/yubi-challenge-bond-pricing.git]


## 1. Problem Definition
Given a bond's term sheet and market data, compute its price, yield and risk correctly and repeatably, fast enough for large portfolios. Small convention mistakes (day count, stubs, month-ends) change prices.

## 2. Solution Approach with Use Case
1. User sends a term sheet, settlement date, and a yield, price or zero curve.
2. The engine validates input and builds the coupon schedule.
3. It returns clean and dirty price, accrued interest, duration, convexity and DV01.
4. Portfolios go to the batch endpoint; a bad bond returns its own error.

Trade-off: I use double with StrictMath, not BigDecimal. Discounting needs fractional powers, which BigDecimal does not provide. This is for analytics, not ledger accounting.

## 3. User Interface
A web page served by Spring Boot at /, calling the REST API:
- term sheet form, including amortisation and weekend payment rules
- price and risk cards, price-yield chart and cash flow schedule
- yield from price, pricing on a zero curve, demand elasticity

Invalid input shows the API's error message.

## 4. System Architecture and Technical Approach
Plain Java core, thin Spring Boot layer.

- Dirty price = sum of CF_k / (1 + y/f)^n_k, where n_k is the time in coupon periods.
- Accrued = coupon × share of the current period elapsed under the day count.
- Day counts: 30/360, 30E/360, ACT/360, ACT/365F, ACT/ACT ICMA.
- Schedules are generated backwards from maturity: short first stub, month-end rule, amortisation, weekend adjustment of payment dates.
- Yield: Newton's method with bisection fallback.
- Curve: linear interpolation of zero rates plus spread.
- Demand elasticity: log-log least squares on observed (price, quantity) pairs. Duration separately gives price sensitivity to yield.
- Data structures: ArrayList for cash flows, TreeMap for curve lookup in O(log n), fixed thread pool for CPU-bound batches. The engine is stateless, so no locks are needed.

## 5. Invariants, Concurrency and Edge Conditions
Invariants tested (2,000 random bonds):
- dirty = clean + accrued
- accrued is never negative
- price falls when yield rises
- price → yield recovers the original yield
- principal repaid equals 100

Other tests: published Excel PRICE, YIELD and MDURATION examples; duration and convexity against numerical derivatives; batch order, error isolation and determinism; month-end and stub schedules; zero-day 30/360 stub; invalid input.

## 6. Empirical Benchmarks
Environment: 2 cores, 7 GB RAM, Linux container, OpenJDK 21. Data: 100,000 random bonds (seed 42), tenor 7 to 30 years.

| Metric | Result |
|---|---|
| Single-thread latency p50 / p99 | about 6 µs / 40 µs |
| Batch, 1 thread | about 55,000 bonds/s |
| Batch, 2 threads | about 120,000 bonds/s |

These are simple timers, not JMH, and exclude HTTP. Runs vary.

QuantLib 1.44 cross-check (3,000 random bonds): accrued interest agrees within about 1e-14 on four day counts. Price agrees within about 1e-12 for 30/360 and ACT/ACT ICMA. ACT/360 and ACT/365F prices differ (up to 1.5 and 0.11 per 100) because this engine discounts by coupon-period count, while QuantLib was configured to discount by day-count time.

## 7. Trade-Offs and Scalability Limits
- Schedules are rebuilt on every call: simple and stateless, but repeated work, especially in yield solving. At 10× load, cache schedules per bond.
- One task per bond adds queue overhead; chunk the batch instead.
- The batch queue is unbounded and a request is capped at 10,000. At scale, use a bounded queue, or Kafka with horizontally scaled workers.
- Not modelled: holiday calendars, long or last stubs, floating rate, call/put options, ex-coupon dates, curve bootstrapping. The final period is compounded, not simple interest.

## 8. AI Assistance Audit Log
Tool: Claude (Anthropic). It chose the design with me as requester, and generated the code, tests, benchmark and the draft of this document.

Flaw found: for a 30/360 stub from the 30th to the 31st, the period has zero days. The generated accrued-interest code computed 0/0 and returned NaN for every price and risk figure. The first 15 tests passed and did not catch it.

Diagnosis and fix: a targeted edge-case probe exposed it. The elapsed share is now 0 when the period has zero days, and a regression test covers it.

I built and ran the application locally on Windows with Maven, and checked the price API response. I asked for a web interface and chose its theme.
