# High-Precision Bond Pricing Engine

Yubi Engineering Campus Challenge, Problem 1. Java 21 and Spring Boot.

## Run (one command)

    make run

Builds the Docker image, runs all tests, prices sample bonds and prints a benchmark.
Needs Docker and make.

## Web page

Run `make serve`, then open http://localhost:8080

## REST API

    make serve
    curl -H 'Content-Type: application/json' -d @sample-request.json http://localhost:8080/api/price

| Endpoint (POST) | Input | Output |
|---|---|---|
| /api/price | bond, settlement, yield | prices, accrued, duration, convexity, DV01 |
| /api/yield | bond, settlement, cleanPrice | yield |
| /api/curve-price | bond, settlement, zeroRates, spread | dirty price |
| /api/cashflows | bond | coupon schedule |
| /api/price/batch | list of {id, bond, settlement, yield} | result or error per item |
| /api/elasticity | list of {price, quantity} | elasticity, R squared |

Rates are decimals (0.09 = 9%). Prices are per 100 face value.

## Flow

    request -> BondController -> PricingEngine -> Schedule (cash flows) -> discounting
                              -> BatchPricer (thread pool) -> PricingEngine

## Layout

    src/main/java/com/riya/bond/core   pricing logic, plain Java
    src/main/java/com/riya/bond/api    Spring Boot layer
    tests                              JUnit 5
    verification                       QuantLib cross-check (sh verification/run.sh)
