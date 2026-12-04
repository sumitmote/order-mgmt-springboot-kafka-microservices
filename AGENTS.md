# Project Context for AI Contributors

Read this file first for repository orientation, then inspect the relevant code before making changes. Keep this file concise; put user-facing setup instructions in `README.md` and H2 details in `H2-DATABASE-HELP.md`.

## Project

Learning/demo e-commerce system: Java 21, Spring Boot 3.3.4, Maven, Kafka, H2, and Angular 21.

| Module | Port | Purpose |
|---|---:|---|
| `product-service` | 8081 | Product catalogue CRUD; publishes `product.created` |
| `inventory-service` | 8082 | Inventory CRUD; reserves stock on `order.placed`, restores stock on `order.cancelled` |
| `order-service` | 8083 | Orders, wallet, and user profile APIs |
| `notification-service` | 8084 | In-app notifications and email/SMS dispatch |
| `kafka-shop-ui` | 4200 | Angular storefront; `/api/*` requests proxy to the services |

Each Spring service owns its H2 database and local event DTOs; Kafka JSON messages have no type headers. Kafka is expected at `localhost:9092`.

## Important Flows

- Product creation emits `product.created` for inventory initialization.
- Order placement checks and deducts the customer's wallet; inventory asynchronously confirms/rejects the order. Rejected orders are refunded.
- Cancelling an eligible order refunds the wallet and emits `order.cancelled`; inventory restores reserved quantities and notifications are generated.
- Wallet starts at `$2000` per customer. UI available balance is wallet balance minus the current cart total; the backend remains authoritative.
- Profile API is `GET/PUT /api/orders/profile/{customerName}` and stores email, mobile, address, and profile picture.
- Notification API includes `DELETE /api/notifications/{id}` and `DELETE /api/notifications`.
- Notification delivery currently uses local SMTP defaults (`localhost:1025`) and a free SMS gateway attempt. Real delivery depends on available SMTP/provider configuration; don't describe delivery as guaranteed or assume credentials exist.

## Work and Validation

- Backend: run `mvn test` from the repository root; `mvn clean package` builds all services.
- Frontend: run `npm run build` from `kafka-shop-ui`.
- Check the existing patterns in the relevant service before changing APIs, Kafka events, persistence, or UI state. Keep event record shapes consistent across producer and consumers.
- Do not commit credentials, local H2 data, generated build output, or frontend dependencies.
- Consult `README.md` for startup instructions and `postman/kafka-order-management.postman_collection.json` for API examples.
