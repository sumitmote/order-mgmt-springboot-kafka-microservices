# Kafka Order Management (Spring Boot + Angular)

A learning project: Spring Boot microservices behind a Spring Cloud Gateway, discovered through Eureka, talking to each other over Apache Kafka and HTTP, with MySQL persistence and an Angular 21 UI.

> **Implementation reference:** this README is the source of truth for the current architecture. Read it before making any implementation change, and update it when the architecture changes.

## Architecture

```
Browser ── :4200 ──► kafka-shop-ui (nginx) ── /api/ ──► api-gateway :9090
                          │ /oauth2/authorization/*          │  (lb:// via Eureka)
                          ▼                                   │
                    auth-service :8085 ◄────────────────────────┤
                                                                │
                  ┌──────────────┬──────────────┬───────────────┴──┬──────────────────┐
                  ▼              ▼              ▼                  ▼
           product-service  inventory-service  order-service  notification-service
              :8081            :8082            :8083           :8084
                  ▲                                 │                  │
                  └───── PRODUCT-SERVICE (lb) ──────┘                  │
                                                      ORDER-SERVICE (lb)┘

Service discovery: eureka-server :8761 (every service above registers here)
Messaging:        Kafka (apache/kafka 3.9.1, :9092)
Storage:          MySQL 8.0 (:3307 on host, :3306 in the container), one schema per service
```

### Kafka event flow

```
product-service   --product.created-->  inventory-service  (creates stock row, default 10)
order-service     --order.placed----->  inventory-service  (reserves stock, idempotent)
                                    └->  notification-service ("Order X placed")
inventory-service --inventory.result->  order-service (PLACED -> CONFIRMED / REJECTED, refunds wallet if rejected)
                                    └->  notification-service ("Laptop stock reduced by 2, 8 left")
order-service     --order.cancelled-->  inventory-service  (reverts reserved stock)
                                    └->  notification-service ("Order X cancelled, refunded to wallet")
```

## Services

| Service | Port | Responsibility | Gateway route | Database |
|---|---|---|---|---|
| eureka-server | 8761 | Service registry (does not register itself) | — | — |
| api-gateway | 9090 | Routes `/api/**` to services by name (`lb://`); verifies JWTs at the edge | — | — |
| auth-service | 8085 | Registration, login, refresh, Google/Slack OIDC login, JWT signing (RS256), JWKS | `/api/auth/**`, `/oauth2/**`, `/login/**`, `/.well-known/**` | `auth_db` |
| product-service | 8081 | Catalogue (icon, name, price, description) | `/api/products/**` | `product_db` |
| inventory-service | 8082 | Stock levels and reservation | `/api/inventory/**` | `inventory_db` |
| order-service | 8083 | Orders, cancellation, wallet ($2000 default), user profile | `/api/orders/**` | `order_db` |
| notification-service | 8084 | Stores notifications, sends free Email & SMS to profile email/mobile | `/api/notifications/**` | `notification_db` |
| kafka-shop-ui | 4200 | Angular UI served by nginx; `/api/` and `/oauth2/authorization/` proxied | — | — |

### REST endpoints
- auth: `POST /api/auth/register`, `POST /api/auth/login`, `POST /api/auth/refresh`, `POST /api/auth/logout`, `GET /api/auth/me`, `GET /.well-known/jwks.json`
- product: `GET/POST /api/products`, `GET/PUT/DELETE /api/products/{id}`
- inventory: `GET/POST /api/inventory`, `GET/PUT/DELETE /api/inventory/{productId}`
- order: `POST/GET /api/orders`, `GET /api/orders/{id}`, `POST /api/orders/{id}/cancel`, `GET /api/orders/wallet/{customerName}`, `GET/PUT /api/orders/profile/{customerName}`
- notification: `GET/DELETE /api/notifications`, `DELETE /api/notifications/{id}`, `/unread-count`, `PUT /read-all`

## Kafka conventions
- Producers use `KafkaTemplate` with `JsonSerializer`, with type headers disabled (`spring.json.add.type.headers=false`). Messages are keyed by id, so the same key goes to the same partition and keeps its order.
- Consumers use `@KafkaListener` with String deserializers and `StringJsonMessageConverter`. Each service owns its own event records, so there are no shared classes between services.
- Independent consumer groups: inventory and notification both receive every `order.placed`.
- Topics are created in code with `NewTopic` (3 partitions).
- The inventory consumer is idempotent: it records processed order ids, so redelivery does not reduce stock twice.
- Known gap: there is a window between the DB commit and the Kafka publish in each service (dual-write). The outbox pattern would close it; it is not implemented yet.

## Authentication and roles

`auth-service` is the only issuer of tokens. The gateway and every other service verify access tokens offline using its public keys (`/.well-known/jwks.json`); nothing is trusted just because a request reached the gateway.

- **Tokens:** RS256-signed access tokens (15 min) carry `sub` (username), `email` and `roles`. Refresh tokens (7 days) are random, stored only as SHA-256 hashes, and rotated on every refresh.
- **Roles:** `ROLE_ADMIN` and `ROLE_CUSTOMER`. Self-registration always creates a customer. The first admin is created on startup from `ADMIN_USERNAME` / `ADMIN_PASSWORD` / `ADMIN_EMAIL`.
- **Google and Slack:** "Sign in with Google" and "Sign in with Slack" use OpenID Connect. The account is linked to a local user by verified email. New users get `ROLE_CUSTOMER`. The browser is redirected to `UI_CALLBACK_URL` with the tokens in the URL fragment.
- **Keys:** the RSA signing key pair is generated under `JWT_KEY_DIR` (default `./keys/`, git-ignored) on first start. Keep it stable between restarts, or every issued token becomes invalid — under Docker it lives in the `auth-keys` volume.

| Area | Anonymous | Customer | Admin |
|---|---|---|---|
| Product catalogue (GET) | yes | yes | yes |
| Product create/update/delete | no | no | yes |
| Inventory read | no | yes | yes |
| Inventory create/update/delete | no | no | yes |
| Orders: list, place, cancel, wallet, profile | no | own customer name only | all customers |
| Notifications: read, mark read, dismiss | no | yes | yes |
| Notifications: delete all | no | no | yes |

Notifications are not tied to a customer in the data model, so any signed-in customer can read and dismiss them. Per-customer notifications would need a customer field on the notification record.

Environment variables used by auth-service (defaults are for local development only):

- `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`: redirect URI `http://localhost:8085/login/oauth2/code/google`
- `SLACK_CLIENT_ID`, `SLACK_CLIENT_SECRET`: redirect URI `http://localhost:8085/login/oauth2/code/slack`
- `ADMIN_USERNAME`, `ADMIN_PASSWORD`, `ADMIN_EMAIL`, `UI_CALLBACK_URL`, `JWT_KEY_DIR`

Every resource service and the gateway read `AUTH_JWKS_URI` (default `http://localhost:8085/.well-known/jwks.json`).

Quick check with curl:

```
curl -X POST http://localhost:8085/api/auth/login -H "Content-Type: application/json" -d '{"username":"admin","password":"Admin@12345"}'
curl http://localhost:8081/api/products -H "Authorization: Bearer <accessToken>"
```

## Configuration
- Each service reads its settings from `src/main/resources/application.properties`, pointing at `localhost` for local runs.
- Under Docker Compose, `docker-compose.yml` overrides those values through environment variables: MySQL is reached at host `mysql`, Kafka at `kafka:9092`, Eureka at `http://eureka-server:8761/eureka`, and auth-service at `http://auth-service:8085`.
- Datasource credentials are `kafkaapp` / `kafkaapp`. The MySQL init script `docker/mysql/init.sql` creates the five databases (`auth_db`, `product_db`, `inventory_db`, `order_db`, `notification_db`) and grants access.
- `spring.jpa.hibernate.ddl-auto=update` creates and updates tables on startup.
- `.env` (copied from `.env.example`) sets `DOCKER_REGISTRY` and `IMAGE_TAG` for Compose and image names, plus the optional Google/Slack credentials above. Do not commit real secrets.

## Run locally (without Docker for the services)

Prerequisites: JDK 21+, Maven, Node 22+. MySQL and Kafka must be reachable on `localhost` (`3306` and `9092`). Start Eureka first, then auth-service, then the rest.

```
mvn clean install -DskipTests
java -jar eureka-server/target/eureka-server-1.0.0-SNAPSHOT.jar
java -jar auth-service/target/auth-service-1.0.0-SNAPSHOT.jar
java -jar api-gateway/target/api-gateway-1.0.0-SNAPSHOT.jar
java -jar product-service/target/product-service-1.0.0-SNAPSHOT.jar
java -jar inventory-service/target/inventory-service-1.0.0-SNAPSHOT.jar
java -jar order-service/target/order-service-1.0.0-SNAPSHOT.jar
java -jar notification-service/target/notification-service-1.0.0-SNAPSHOT.jar

cd kafka-shop-ui
npm install
npm start        # http://localhost:4200 (proxies /api and /oauth2/authorization to localhost:9090/8085)
```

## Run with Docker Compose

```powershell
Copy-Item .env.example .env
docker compose up --build -d
docker compose ps
```

Endpoints:

- Angular UI: `http://localhost:4200`
- API gateway: `http://localhost:9090`
- Auth service: `http://localhost:8085` (published directly so OAuth2 redirect URIs work)
- Eureka dashboard: `http://localhost:8761`
- Product: `http://localhost:8081`, Inventory: `http://localhost:8082`, Order: `http://localhost:8083`, Notification: `http://localhost:8084`
- MySQL: `localhost:3307` (user `kafkaapp`, password `kafkaapp`)
- Kafka: `localhost:9092`

Useful commands:

```powershell
docker compose logs -f
docker compose logs -f order-service
docker compose down
docker compose down -v   # removes all database data AND the generated JWT keys
docker exec -it kafka-shop-mysql mysql -u kafkaapp -pkafkaapp
```

### Push images

```powershell
.\push-images.ps1
.\push-images.ps1 -Registry "sumitmote" -Tag "1.0.0"
```

The script builds and pushes `<registry>/<service>:<tag>` for eureka-server, api-gateway, auth-service, product-service, inventory-service, order-service, notification-service and kafka-shop-ui. Log in to Docker Hub first (the script also runs `docker login` interactively).

Each backend Dockerfile is a two-stage build: Maven (`maven:3.9-eclipse-temurin-21`) packages the module, then `eclipse-temurin:21-jre` runs the jar. The UI Dockerfile builds with Node 22 and serves the result with nginx.

## Watching Kafka
```
docker exec kafka-shop-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic order.placed --from-beginning
```
In Git Bash, prefix with `MSYS_NO_PATHCONV=1`.

## Postman
Import `postman/kafka-order-management.postman_collection.json`. It has an Auth folder (register, login, refresh, me, logout) that saves `accessToken`/`refreshToken` as collection variables, sent as Bearer auth on every other request.

## Notes
- `H2-DATABASE-HELP.md` covers an earlier file-based H2 setup that is no longer used; every service now runs against MySQL by default, local and Docker alike.
- The outbox pattern (see Kafka conventions above) is a known, intentional gap.

## Contributors

- **Sumit Mote** — project creator and maintainer
