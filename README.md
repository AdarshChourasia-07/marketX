# MarketX

A stock trading platform in the style of Groww and Zerodha: live prices, market orders with full charge breakdowns,
portfolio and P&L tracking, IPO applications with lottery allotment, and an exchange admin console.

Built as **nine Spring Boot microservices** that talk over **Kafka**, with **Apache Camel** batch jobs, **MySQL**,
**Redis** and an **Angular** front end. Everything runs in Docker with one command.

![Landing page](docs/screenshots/landing.png)

## Tech stack

| Layer | Technology |
|---|---|
| Backend | Java 21, Spring Boot 3.5, Spring Cloud Gateway (MVC), Spring Security (JWT, RS256), Spring Data JPA, Liquibase |
| Messaging and integration | Apache Kafka 4 (KRaft), Apache Camel 4 |
| Data | MySQL 8.4 (one database per service), Redis 7 |
| Frontend | Angular 22 (standalone components, signals), Angular Material, TradingView Lightweight Charts, STOMP over WebSocket |
| Delivery | Docker, Docker Compose, nginx, Jenkins |
| Testing | JUnit 5, AssertJ |

## Features

**Investors**
- Sign up, log in, PAN-based KYC
- Live prices every second, with 1D / 1M / 6M / 1Y line and candle charts
- Market orders with a preview of every charge (brokerage, STT, exchange charge, GST, stamp duty) before you confirm
- Portfolio with average price, unrealized and realized P&L, today's P&L and sector allocation
- Up to five watchlists
- IPO applications in lots, at a price or at cut-off; money is blocked until allotment
- Wallet with a full ledger and CSV statement
- Real-time notifications for fills, allotments and KYC
- Contract notes after each trading day

**Exchange admin**
- Add companies, set volatility and circuit limits, halt and resume trading
- Run an IPO end to end: publish, close, allot, list
- Open or close the market, manage holidays, run end-of-day jobs
- Search and lock user accounts; view batch job runs and generated files

## Architecture

```mermaid
flowchart TB
    B[Browser] -->|http://localhost:4200| N[nginx + Angular]
    N -->|/api/v1/**| G[API gateway<br/>JWT check, routing]
    N -->|/ws/market, /ws/user| WS[WebSockets]
    G --> S
    WS --> S
    subgraph S[Spring Boot services]
        AUTH[auth] --- WAL[wallet] --- ORD[order] --- POR[portfolio]
        MKT[market] --- IPO[ipo] --- NOT[notification] --- INT[integration<br/>Apache Camel]
    end
    S --> MY[(MySQL)]
    S <--> K{{Kafka}}
    MKT --> R[(Redis)]
```

Design points worth reading in the code:

- **Order saga** (`order-service/.../OrderService.java`): quote, block funds or shares, execute, settle, with compensation on failure.
- **Transactional outbox** (`common/.../events/OutboxPublisher.java`, `OutboxRelay.java`): an event is saved in the same database transaction as the change, then relayed to Kafka, so events are never lost or sent for rolled-back changes.
- **Idempotent consumers and dead-letter topics** (`common/.../events/EventSupport.java`, `KafkaErrorConfig.java`).
- **Price engine** (`market-service/.../engine/`): a random walk with per-stock volatility, a daily trend, circuit limits and ₹0.05 ticks, pushed to browsers over STOMP. Prices come from this built-in engine, not from an exchange data feed.
- **IPO allotment** (`ipo-service/.../AllotmentCalculator.java`): full allotment when undersubscribed, otherwise a seeded lottery so re-runs give the same result.
- **Camel routes** (`integration-service/.../routes/EodRoutes.java`): Kafka-triggered end-of-day bhavcopy and contract notes, and a file-drop route for bulk company upload.

## Screenshots

### Investor

| Dashboard | Portfolio |
|---|---|
| ![Dashboard with watchlist and market movers](docs/screenshots/dashboard.png) | ![Portfolio with live P&L and sector split](docs/screenshots/portfolio.png) |

| Orders with charges and step timeline | Sign up |
|---|---|
| ![Order detail with every charge and the order's steps](docs/screenshots/orders.png) | ![Sign-up form](docs/screenshots/signup.png) |

### Exchange admin

| Overview | Companies |
|---|---|
| ![Admin overview: market status, traded value, batch jobs](docs/screenshots/admin-overview.png) | ![Companies with volatility, circuit limits and halt](docs/screenshots/admin-companies.png) |

| IPO lifecycle | Create an IPO |
|---|---|
| ![IPO list with next-step actions](docs/screenshots/admin-ipos.png) | ![Create IPO dialog](docs/screenshots/admin-create-ipo.png) |

| Market control | Reports and Camel batch jobs |
|---|---|
| ![Market open, close and end-of-day controls](docs/screenshots/admin-market.png) | ![End-of-day bhavcopy and contract-note job runs](docs/screenshots/admin-reports.png) |

### Public site

| Products and how an order works | Pricing |
|---|---|
| ![Products and order steps](docs/screenshots/landing-products.png) | ![Top movers and pricing table](docs/screenshots/pricing.png) |

## Run it

You need Docker Desktop (with WSL 2 on Windows) and about 8 GB of free RAM.

```bash
cp .env.example .env
docker compose build          # first build takes 10 to 20 minutes
docker compose up -d
```

Open http://localhost:4200 about two minutes after start.

| Login | Password | Account |
|---|---|---|
| demo1@marketx.dev to demo5@marketx.dev | Demo@1234 | Investor, KYC verified, ₹5,00,000 (demo1 and demo2 also hold a few stocks) |
| admin@marketx.dev | Admin@1234 | Exchange admin |

Stop with `docker compose down`. Add `-v` to wipe all data and start fresh.

## What runs

| Container | Host port | Job |
|---|---|---|
| ui (nginx) | 4200 | Angular app; forwards `/api` to the gateway and `/ws/*` to the market and notification services |
| api-gateway | 8091 | Checks the JWT, adds user headers, routes to services |
| auth-service | internal 8090 | Sign-up, login, JWT, refresh tokens, KYC, admin users |
| wallet-service | internal 8092 | Balance, fund blocks, ledger, CSV statement |
| order-service | internal 8093 | Order saga and charges |
| portfolio-service | internal 8094 | Holdings, average price, realized P&L, watchlists |
| market-service | internal 8095 | Price engine, candles, companies, market hours, WebSocket `/ws/market` |
| ipo-service | internal 8096 | IPO lifecycle, bids, allotment, listing |
| notification-service | internal 8097 | Notifications, private WebSocket `/ws/user` |
| integration-service | internal 8098 | Apache Camel batch jobs |
| mysql | 3307 | One MySQL server, one database per service |
| redis | 6379 | Latest prices for fast restarts |
| kafka | 9092 | Events between services |
| kafka-ui | 8085 | Optional: `docker compose --profile tools up -d kafka-ui` |

## Tests

```bash
mvn test
```

Unit tests cover the charge calculator, IPO allotment, the price engine's circuit limits and tick rounding, and money rounding.

## CI

`Jenkinsfile` defines a declarative pipeline: unit tests with JUnit reports, then Docker image builds, triggered by new commits on `dev`.
A local Jenkins with JDK 21, Maven and the Docker CLI is in `infra/jenkins/`:

```bash
docker compose -f infra/jenkins/docker-compose.jenkins.yml up -d --build   # then http://localhost:8080
```

## Project layout

```
common/                   shared library: errors, auth headers, outbox, Kafka helpers, money and IST helpers
services/<name>/          one Spring Boot app per service, each with its own Liquibase changelog
ui/                       Angular app
infra/                    MySQL init, Kafka topics, Jenkins
docker/                   the backend Dockerfile (all services share one image)
docker-compose.yml        the whole stack
docker-compose.debug.yml  attach IntelliJ's debugger to one service
Jenkinsfile               CI pipeline
```

## Development

- **UI with live reload:** keep the stack running, then in `ui/` run `npm install` and `npm start`, and open http://localhost:4300.
- **Backend change:** `docker compose build api-gateway && docker compose up -d` (one image holds every service).
- **Debugging:** see `docker-compose.debug.yml`.
- **Database:** connect a MySQL client to `localhost:3307` with the root password from `.env`.

## Notes

- All passwords in `.env.example` and the fallbacks in `application.yml` are local development defaults. Set real values through environment variables for any deployment.
- No paid services or external APIs are used. Payments and PAN verification are handled inside the app and connect to no real bank or government service.

## License

[MIT](LICENSE)
