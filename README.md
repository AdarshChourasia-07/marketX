# MarketX

A simulated stock-trading platform in the style of Groww or Zerodha, built as a learning project:
Spring Boot microservices, Apache Camel, Kafka, MySQL, Redis and an Angular front end.
Prices, money and IPOs are all simulated. No real market data and no paid services are used.

## Run it

You need Docker Desktop (with WSL 2 on Windows) and about 8 GB of free RAM.

```bash
cp .env.example .env          # Windows PowerShell: copy .env.example .env
docker compose build          # first time takes 10 to 20 minutes (downloads Maven and npm packages)
docker compose up -d
```

Open http://localhost:4200 once `docker compose ps` shows the services running (about two minutes after start).

| Login | Password | What you get |
|---|---|---|
| demo1@marketx.dev ... demo5@marketx.dev | Demo@1234 | Investor, KYC verified, ₹5,00,000. demo1 and demo2 also start with a few holdings. |
| admin@marketx.dev | Admin@1234 | Exchange admin console |

Stop with `docker compose down`. Add `-v` to also wipe the database and Kafka data and start fresh.

## What runs

| Container | Port (host) | Job |
|---|---|---|
| ui (nginx) | 4200 | Angular app; forwards `/api` to the gateway and `/ws/*` to market and notification services |
| api-gateway | 8091 | Spring Cloud Gateway (MVC): checks the JWT, adds user headers, routes to services |
| auth-service | internal 8090 | Sign-up, login, JWT (RS256), refresh tokens, KYC, admin users |
| wallet-service | internal 8092 | Balance, fund blocks, ledger, CSV statement |
| order-service | internal 8093 | Order saga: quote, block funds or shares, execute, settle, charges |
| portfolio-service | internal 8094 | Holdings, average price, realized P&L, watchlists |
| market-service | internal 8095 | Price simulator (1-second ticks), candles, companies, market hours, WebSocket `/ws/market` |
| ipo-service | internal 8096 | IPO lifecycle, bids, allotment (lottery), listing |
| notification-service | internal 8097 | Notifications, private WebSocket `/ws/user` |
| integration-service | internal 8098 | Apache Camel: end-of-day bhavcopy, contract notes, IPO allotment files, company CSV upload |
| mysql | 3306 | One MySQL server, one database per service |
| redis | 6379 | Latest prices for fast restarts |
| kafka | 9092 | Events between services (KRaft mode, no ZooKeeper) |
| kafka-ui | 8085 | Optional: `docker compose --profile tools up -d kafka-ui` |

Generated files (bhavcopy, contract notes, IPO allotment) appear in `runtime/files/`.
Drop a CSV into `runtime/files/inbox/companies/` to bulk-add companies; `runtime/samples/companies-sample.csv` shows the format. They arrive as unlisted.

## Layout

```
common/                 shared library: errors, auth headers, outbox, Kafka helpers, money and IST helpers
services/<name>/        one Spring Boot app per service, each with its own Liquibase changelog
ui/                     Angular 22 app (standalone components, signals, Angular Material)
infra/                  MySQL init script, Kafka topic script
docker/                 the single backend Dockerfile (all services share one image)
docker-compose.yml      everything, one command
docker-compose.debug.yml  attach IntelliJ's debugger to one service
```

## Changing code

- Backend: edit, then `docker compose build api-gateway` (builds the shared image) and `docker compose up -d <service>`.
- Front end with live reload: keep the stack running, then in `ui/` run `npm install` once and `npm start`.
  Open http://localhost:4300; API and WebSocket calls are proxied through http://localhost:4200.
- Debugging a service: see `docker-compose.debug.yml`.

## Simplifications compared with the design docs

- No Eureka or Config Server: services find each other by Docker DNS names and read settings from environment variables.
- Service-to-service calls on `/internal/**` use a shared `X-Internal-Key` header instead of a service JWT.
- Prices are not published to Kafka; the market service pushes them straight to browsers over STOMP.
- The market price stream is public; the per-user stream needs the JWT.
