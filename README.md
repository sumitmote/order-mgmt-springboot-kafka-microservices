# Kafka Order Management (Spring Boot + Angular)

A learning project: four Spring Boot microservices communicating through Apache Kafka, with an Angular 21 UI.

```
 Angular UI (4200) ── proxy ──► product 8081 | inventory 8082 | order 8083 | notification 8084

 product-service   --product.created-->  inventory-service  (creates stock row, default 10)
 order-service     --order.placed----->  inventory-service  (reserves stock, idempotent)
                                    └->  notification-service ("Order X placed")
 inventory-service --inventory.result->  order-service (PLACED -> CONFIRMED / REJECTED, refunds wallet if rejected)
                                    └->  notification-service ("Laptop stock reduced by 2, 8 left")
 order-service     --order.cancelled-->  inventory-service  (reverts reserved stock)
                                    └->  notification-service ("Order X cancelled, refunded to wallet")
```

| Service | Port | Responsibility | REST |
|---|---|---|---|
| product-service | 8081 | Catalogue (icon, name, price, description) | `GET/POST /api/products`, `GET/PUT/DELETE /api/products/{id}` |
| inventory-service | 8082 | Stock levels, reservation | `GET/POST /api/inventory`, `GET/PUT/DELETE /api/inventory/{productId}` |
| order-service | 8083 | Places/cancels orders, user wallet ($2000 default), user profile | `POST/GET /api/orders`, `GET /api/orders/{id}`, `POST /api/orders/{id}/cancel`, `GET /api/orders/wallet/{customerName}`, `GET/PUT /api/orders/profile/{customerName}` |
| notification-service | 8084 | Stores notifications, sends free Email & SMS to profile email/mobile | `GET/DELETE /api/notifications`, `DELETE /api/notifications/{id}`, `/unread-count`, `PUT /read-all` |

Each service has its own file-based H2 database (`<service>/data/`, gitignored; console at `/h2-console`, JDBC URL `jdbc:h2:file:./data/<name>-db`) using Spring Data JPA.

## Kafka concepts shown
- Producers: `KafkaTemplate` + `JsonSerializer` (no type headers), messages keyed by id (same key -> same partition -> ordering).
- Consumers: `@KafkaListener` with String deserializer + `StringJsonMessageConverter`, so each service owns its own event records (no shared classes).
- Independent consumer groups: both inventory and notification receive every `order.placed`.
- Topics created in code with `NewTopic` (3 partitions).
- Idempotent consumer: inventory records processed order ids so redelivery doesn't double-reduce stock.
- Learning note: there's a small window between the DB commit and publishing in each service (dual-write). The outbox pattern solves it.

## Run
Prerequisites: JDK 21+, Maven, Node 22+, Kafka on `localhost:9092` (your Docker container).

```
mvn clean install -DskipTests
java -jar product-service/target/product-service-1.0.0-SNAPSHOT.jar
java -jar inventory-service/target/inventory-service-1.0.0-SNAPSHOT.jar
java -jar order-service/target/order-service-1.0.0-SNAPSHOT.jar
java -jar notification-service/target/notification-service-1.0.0-SNAPSHOT.jar

cd kafka-shop-ui
npm install
npm start        # http://localhost:4200
```
Start the services from their own folder (or the repo root) consistently so the `data/` folders are reused.

## Postman
Import `postman/kafka-order-management.postman_collection.json`.

## Watching Kafka
```
docker exec kafka-setup-kafka-1 /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic order.placed --from-beginning
```
In Git Bash prefix with `MSYS_NO_PATHCONV=1`.

## Docker (MySQL + Kafka)

Copy the example environment file and set your Docker Hub username:

```powershell
Copy-Item .env.example .env
notepad .env
```

Start the complete application:

```powershell
docker compose up --build -d
docker compose ps
```

Open:

- Angular UI: `http://localhost:4200`
- Product: `http://localhost:8081`
- Inventory: `http://localhost:8082`
- Order: `http://localhost:8083`
- Notification: `http://localhost:8084`
- MySQL: `localhost:3306`

The MySQL container creates `product_db`, `inventory_db`, `order_db`, and `notification_db`. Data is retained in the `mysql-data` volume.

Useful commands:

```powershell
docker compose logs -f
docker compose logs -f product-service
docker compose down
docker compose down -v   # removes all database data
```

Connect to MySQL:

```powershell
docker exec -it kafka-shop-mysql mysql -u kafkaapp -pkafkaapp
```

### Push images

Log in and run the provided script:

```powershell
.\push-images.ps1
```

Or override the defaults explicitly:

```powershell
.\push-images.ps1 -Registry "sumitmote" -Tag "1.0.0"
```

The script builds and pushes:

- `sumitmote/product-service:1.0.0`
- `sumitmote/inventory-service:1.0.0`
- `sumitmote/order-service:1.0.0`
- `sumitmote/notification-service:1.0.0`
- `sumitmote/kafka-shop-ui:1.0.0`

## Contributors

- **Sumit Mote** — project creator and maintainer
