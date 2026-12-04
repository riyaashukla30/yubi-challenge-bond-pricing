# High-Precision Bond Pricing Engine

Yubi Engineering Campus Challenge, **Problem 1**. Built with Java 21 and Spring Boot.

Give it a bond's term sheet and it returns price, yield, risk measures and the cash flow schedule, through a web page or a REST API.

## Quick start (one command)

Needs Docker and make.

    make run

This builds the image, runs the tests, prices sample bonds and prints a benchmark.

Without make:

    docker build -t bond-pricing .
    docker run --rm bond-pricing

## Run the web app

**With Docker:** `make serve`

**Without Docker** (JDK 21 or newer, and Maven):

    mvn clean package
    java -jar target/app.jar

Open http://localhost:8080 and press `Ctrl + C` in the terminal to stop.

## Screenshots

### Home page
![Home page](<img width="1347" height="679" alt="image" src="https://github.com/user-attachments/assets/3d099f84-6ef3-4325-ada6-e2760512559c" />
)

### Price and risk
![Price and risk results](<img width="1358" height="637" alt="image" src="https://github.com/user-attachments/assets/1521b511-53f0-4fdd-88c1-b80d68749a45" />
)

### Price vs yield chart and cash flows
![Chart and cash flow schedule](<img width="1342" height="618" alt="image" src="https://github.com/user-attachments/assets/ddd7827f-fc77-4a0d-be34-e6b602750bc5" />
)

### Find yield
![Find yield](<img width="1283" height="628" alt="image" src="https://github.com/user-attachments/assets/6322a600-82db-4dd3-85cd-31dc2a624399" />
)

### Market curve
![Zero curve pricing](<img width="1350" height="641" alt="image" src="https://github.com/user-attachments/assets/b9f51ad3-98c8-4033-8c57-3e6c087dcd93" />
)

## Features

- Day counts: 30/360, 30E/360, ACT/360, ACT/365F, ACT/ACT ICMA
- Coupons 1, 2, 4 or 12 times a year, short first stub, month-end rule
- Amortising bonds and weekend payment adjustment
- Clean price, dirty price, accrued interest
- Yield from price (Newton's method with bisection fallback)
- Macaulay duration, modified duration, convexity, DV01
- Pricing on a zero curve with a spread
- Multithreaded batch pricing
- Price elasticity of demand

## Architecture and execution flow

    Web page / API client
            |
            v
    BondController            validates the request; errors return HTTP 400
            |
            +--> PricingEngine ------> Schedule --> DayCount, BusinessDay
            +--> BatchPricer --------> PricingEngine (thread pool)
            +--> DiscountCurve
            +--> DemandElasticity

Pricing steps: build coupon dates backwards from maturity, work out each cash flow, measure accrued interest, then discount the future cash flows.

## Project layout

    src/main/java/com/riya/bond/core    pricing logic in plain Java
    src/main/java/com/riya/bond/api     Spring Boot REST layer
    src/main/java/com/riya/bond/Demo.java   sample run and benchmark
    src/main/resources/static           web page
    tests                               JUnit 5 tests
    verification                        cross-check against QuantLib
    SUBMISSION.md                       technical write-up

## REST API

All endpoints use POST with JSON. Rates are decimals (`0.09` means 9%). Prices are per 100 face value.

| Endpoint | Input | Output |
|---|---|---|
| `/api/price` | bond, settlement, yield | prices and risk measures |
| `/api/yield` | bond, settlement, cleanPrice | yield |
| `/api/curve-price` | bond, settlement, zeroRates, spread | dirty price |
| `/api/cashflows` | bond | coupon schedule |
| `/api/price/batch` | list of {id, bond, settlement, yield} | result or error for each |
| `/api/elasticity` | list of {price, quantity} | elasticity and R squared |

Example, with the server running:

    curl -H "Content-Type: application/json" -d @sample-request.json http://localhost:8080/api/price

Windows PowerShell:

    Invoke-RestMethod -Uri http://localhost:8080/api/price -Method Post -ContentType "application/json" -InFile sample-request.json

For the sample bond (8% coupon, 9% yield) the clean price is about 96.488 and accrued interest about 1.733.

## Tests

    mvn test

The tests cover published Excel PRICE, YIELD and MDURATION examples, invariants on random bonds, edge cases and the API.

Optional QuantLib cross-check (Linux or Mac, JDK 21 and Python 3):

    sh verification/run.sh

## Limitations

Not modelled: holiday calendars, long or last stubs, floating rates, call or put options, ex-coupon dates and curve bootstrapping.
