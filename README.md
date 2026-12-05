# Kafka Order Management (Spring Boot + Angular)

A learning project: Spring Boot microservices that talk through Apache Kafka, discovered via Eureka, fronted by a Spring Cloud Gateway, with an Angular 21 UI. Persistence is MySQL 8 (one database per service). Everything runs locally or via Docker Compose.

> **Implementation reference:** this README is the source of truth for the current architecture. Read it before making any implementation change, and update it when the architecture changes.

## Architecture

```
Browser ── :4200 ──► kafka-shop-ui (nginx) ── /api/ ──► api-gateway :9090
                                                          │  (lb:// via Eureka)
                  ┌──────────────┬──────────────┬─────────┴─────┬──────────────────┐
                  ▼              ▼              ▼               ▼
           product-service  inventory-service  order-service  notification-service
              :8081            :8082            :8083           :8084
                  ▲                                 │
                  └───── PRODUCT_SERVICE_URL ───────┘  (order-service calls product-service over HTTP)

Service discovery: eureka-server :8761 (all services and the gateway register here)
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
| api-gateway | 9090 | Routes `/api/**` to services by name (`lb://`) | — | — |
| product-service | 8081 | Catalogue (icon, name, price, description) | `/api/products/**` | `product_db` |
| inventory-service | 8082 | Stock levels and reservation | `/api/inventory/**` | `inventory_db` |
| order-service | 8083 | Orders, cancellation, wallet ($2000 default), user profile | `/api/orders/**` | `order_db` |
| notification-service | 8084 | Stores notifications, sends free Email & SMS to profile email/mobile | `/api/notifications/**` | `notification_db` |
| kafka-shop-ui | 4200 | Angular UI served by nginx; `/api/` proxied to the gateway | — | — |

### REST endpoints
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

## Configuration
- Each service reads its settings from `src/main/resources/application.properties`, pointing at `localhost` for local runs.
- Under Docker Compose, `docker-compose.yml` overrides those values through environment variables: the MySQL URL uses host `mysql`, Kafka uses `kafka:9092`, and Eureka uses `http://eureka-server:8761/eureka`.
- Datasource credentials are `kafkaapp` / `kafkaapp`. The MySQL init script `docker/mysql/init.sql` creates the four databases and grants access.
- `spring.jpa.hibernate.ddl-auto=update` creates and updates tables on startup.
- `.env` (copied from `.env.example`) sets `DOCKER_REGISTRY` and `IMAGE_TAG` for Compose and for image names. Do not commit real credentials.

## Run locally (without Docker for the services)

Prerequisites: JDK 21+, Maven, Node 22+. MySQL and Kafka must be reachable on `localhost` (`3306` and `9092`). Start Eureka first, then the rest.

```
mvn clean install -DskipTests
java -jar eureka-server/target/eureka-server-1.0.0-SNAPSHOT.jar
java -jar api-gateway/target/api-gateway-1.0.0-SNAPSHOT.jar
java -jar product-service/target/product-service-1.0.0-SNAPSHOT.jar
java -jar inventory-service/target/inventory-service-1.0.0-SNAPSHOT.jar
java -jar order-service/target/order-service-1.0.0-SNAPSHOT.jar
java -jar notification-service/target/notification-service-1.0.0-SNAPSHOT.jar

cd kafka-shop-ui
npm install
npm start        # http://localhost:4200 (proxies /api to localhost:9090)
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
- Eureka dashboard: `http://localhost:8761`
- Product: `http://localhost:8081`, Inventory: `http://localhost:8082`, Order: `http://localhost:8083`, Notification: `http://localhost:8084`
- MySQL: `localhost:3307` (user `kafkaapp`, password `kafkaapp`)
- Kafka: `localhost:9092`

Useful commands:

```powershell
docker compose logs -f
docker compose logs -f order-service
docker compose down
docker compose down -v   # removes all database data (mysql-data volume)
docker exec -it kafka-shop-mysql mysql -u kafkaapp -pkafkaapp
```

### Push images

```powershell
.\push-images.ps1
.\push-images.ps1 -Registry "sumitmote" -Tag "1.0.0"
```

The script builds and pushes `<registry>/<service>:<tag>` for eureka-server, api-gateway, product-service, inventory-service, order-service, notification-service and kafka-shop-ui. Log in to Docker Hub first.

Each backend Dockerfile is a two-stage build: Maven (`maven:3.9-eclipse-temurin-21`) packages the module, then `eclipse-temurin:21-jre` runs the jar. The UI Dockerfile builds with Node 22 and serves the result with nginx.

## Watching Kafka
```
docker exec kafka-shop-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic order.placed --from-beginning
```
In Git Bash, prefix with `MSYS_NO_PATHCONV=1`.

## Postman
Import `postman/kafka-order-management.postman_collection.json`.

## Notes
- The services now point at MySQL. Any `data/` folders left from the earlier file-based H2 setup are not used by the current configuration. The H2 console is disabled in `order-service`.
- `H2-DATABASE-HELP.md` covers the old H2 setup.

## Contributors

- **Sumit Mote** — project creator and maintainer
