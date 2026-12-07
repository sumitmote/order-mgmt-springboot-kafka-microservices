# Kafka Order Management

A Spring Boot microservices order-management application with an Angular 21 UI, JWT authentication, optional Google/Slack OAuth2 login, Apache Kafka event processing, Eureka service discovery, and MySQL persistence.

## Application URLs

| Component | URL |
|---|---|
| Angular UI | http://localhost:4200 |
| API Gateway | http://localhost:9090 |
| Auth Service | http://localhost:8085 |
| Eureka Dashboard | http://localhost:8761 |
| Product Service | http://localhost:8081 |
| Inventory Service | http://localhost:8082 |
| Order Service | http://localhost:8083 |
| Notification Service | http://localhost:8084 |
| MySQL | localhost:3307 |
| Kafka | localhost:9092 |

Default local admin:

```text
Username: admin
Password: Admin@12345
```

Change these credentials through environment variables instead of using the defaults in deployed environments.

## Architecture

```text
Angular UI (:4200)
    |-- /api/** ------------------> API Gateway (:9090)
    |                                  |-- Eureka load balancing
    |                                  |-- JWT verification
    |                                  +-- Microservices
    |
    +-- /oauth2/authorization/** --> Auth Service (:8085)

Auth Service
    |-- RS256 access/refresh tokens
    |-- Optional Google OIDC login
    |-- Optional Slack OIDC login
    +-- RSA public JWKS at /.well-known/jwks.json

Microservices communicate with MySQL and Apache Kafka
```

### Services

| Service | Port | Responsibility | Database |
|---|---:|---|---|
| Eureka Server | 8761 | Service discovery | — |
| API Gateway | 9090 | Routes and validates requests | — |
| Auth Service | 8085 | Login, registration, refresh, OAuth2, JWKS | `auth_db` |
| Product Service | 8081 | Product catalogue | `product_db` |
| Inventory Service | 8082 | Stock and reservations | `inventory_db` |
| Order Service | 8083 | Orders, wallets, profile, cancellation | `order_db` |
| Notification Service | 8084 | Order notifications | `notification_db` |
| Angular UI | 4200 | Customer and administrator interface | — |

## Features

### Customer UI

A customer can:

- Register and log in.
- Browse products and stock levels.
- Add products to the cart.
- Place orders using the customer wallet.
- View and cancel placed or confirmed orders.
- Edit email, mobile number, address, and profile picture.
- Receive in-app order notifications.

### Admin UI

Signing in with a `ROLE_ADMIN` account shows an admin-only dashboard instead of the customer shop. The dashboard provides:

- Product stock management.
- User list and email/password editing.
- User removal.
- All placed orders across customers.
- Order cancellation for placed or confirmed orders.
- Editing the administrator profile.

Customer shopping controls, wallet controls, and cart placement are hidden for admins.

## Authentication

### JWT login

The auth service:

- Uses RSA/RS256 JWT access tokens.
- Issues access tokens for 15 minutes.
- Issues random refresh tokens for 7 days.
- Stores only SHA-256 refresh-token hashes.
- Rotates refresh tokens on refresh.
- Publishes public signing keys at:

```text
http://localhost:8085/.well-known/jwks.json
```

JWT endpoints:

```text
POST /api/auth/register
POST /api/auth/login
POST /api/auth/refresh
POST /api/auth/logout
GET  /api/auth/me
GET  /api/auth/admin/users
PUT  /api/auth/admin/users/{id}
DELETE /api/auth/admin/users/{id}
```

Admin user endpoints require `ROLE_ADMIN`.

### OAuth2 login

Google and Slack use OpenID Connect. OAuth2 is optional and is disabled unless real provider credentials are supplied.

#### Google configuration

Create a **Web application** OAuth client in Google Cloud Console.

Authorized redirect URI:

```text
http://localhost:8085/login/oauth2/code/google
```

Add the credentials to `.env`:

```dotenv
GOOGLE_CLIENT_ID=your-google-client-id.apps.googleusercontent.com
GOOGLE_CLIENT_SECRET=your-google-client-secret
```

For testing apps, add test users in Google Cloud Console. Do not commit real credentials.

#### Slack configuration

Create a Slack app and configure an OAuth redirect URL:

```text
http://localhost:8085/login/oauth2/code/slack
```

Add scopes `openid`, `profile`, and `email`, then add:

```dotenv
SLACK_CLIENT_ID=your-slack-client-id
SLACK_CLIENT_SECRET=your-slack-client-secret
```

## Configuration

Copy the example environment file:

```powershell
Copy-Item .env.example .env
```

Available Docker variables:

```dotenv
DOCKER_REGISTRY=sumitmote
IMAGE_TAG=1.0.1

ADMIN_USERNAME=admin
ADMIN_PASSWORD=Admin@12345
ADMIN_EMAIL=admin@example.com

GOOGLE_CLIENT_ID=
GOOGLE_CLIENT_SECRET=
SLACK_CLIENT_ID=
SLACK_CLIENT_SECRET=
```

MySQL configuration:

```text
Host from Docker: mysql:3306
Host from Windows: localhost:3307
Username: kafkaapp
Password: kafkaapp
Root password: rootpassword
```

The init script creates:

```text
auth_db
product_db
inventory_db
order_db
notification_db
```

The RSA key pair persists in the Docker `auth-keys` volume. Removing that volume invalidates previously issued tokens.

## Run with Docker Compose

### Prerequisites

- Docker Desktop running
- Windows PowerShell
- 8 GB RAM recommended

### Start

From the project root:

```powershell
docker compose up -d --build
```

Check status:

```powershell
docker compose ps
```

Start or restart only the auth stack:

```powershell
docker compose up -d --build mysql auth-service eureka-server api-gateway kafka-shop-ui
```

### Stop

```powershell
docker compose down
```

Remove containers and local database/JWT-key volumes:

```powershell
docker compose down -v
```

The `-v` form deletes MySQL data and JWT signing keys.

## Test the application

### 1. Open the UI

```text
http://localhost:4200
```

Use **Ctrl+F5** after rebuilding the UI to bypass browser cache.

### 2. Test customer registration

```powershell
$body = @{
  username = "customer1"
  email = "customer1@example.com"
  password = "Customer@12345"
} | ConvertTo-Json

Invoke-RestMethod `
  -Uri "http://localhost:8085/api/auth/register" `
  -Method Post `
  -ContentType "application/json" `
  -Body $body
```

### 3. Test login

```powershell
$body = @{
  username = "admin"
  password = "Admin@12345"
} | ConvertTo-Json

$tokens = Invoke-RestMethod `
  -Uri "http://localhost:8085/api/auth/login" `
  -Method Post `
  -ContentType "application/json" `
  -Body $body

$tokens
```

### 4. Test the access token

```powershell
Invoke-RestMethod `
  -Uri "http://localhost:8085/api/auth/me" `
  -Headers @{ Authorization = "Bearer $($tokens.accessToken)" }
```

### 5. Verify JWKS

```powershell
Invoke-RestMethod "http://localhost:8085/.well-known/jwks.json"
```

### 6. Test through the gateway

```powershell
Invoke-RestMethod `
  -Uri "http://localhost:9090/api/products" `
  -Headers @{ Authorization = "Bearer $($tokens.accessToken)" }
```

### 7. Test profile saving

Log in with the same customer name used for shopping, open the profile dialog, and update:

- Email
- Mobile
- Address
- Profile picture or preset avatar

The profile is saved in `order_db.user_profiles`.

### 8. Test admin features

Log in as `admin`, then verify:

- Stock values can be changed.
- Users can have their email/password updated.
- Non-admin users can be removed.
- Orders placed by customers are visible.
- A placed or confirmed order can be cancelled.

The admin account itself cannot be removed from the UI.

## Kafka event flow

```text
Order placed
  -> Inventory Service reserves stock
  -> Inventory result sent back to Order Service
  -> Order becomes CONFIRMED or REJECTED
  -> Notification Service creates order notifications

Order cancelled
  -> Inventory stock is restored
  -> Wallet is refunded
  -> Cancellation notification is created
```

Useful Kafka command:

```powershell
docker exec kafka-shop-kafka /opt/kafka/bin/kafka-console-consumer.sh `
  --bootstrap-server localhost:9092 `
  --topic order.placed `
  --from-beginning
```

## REST endpoints

### Auth

```text
POST /api/auth/register
POST /api/auth/login
POST /api/auth/refresh
POST /api/auth/logout
GET  /api/auth/me
GET  /api/auth/admin/users
PUT  /api/auth/admin/users/{id}
DELETE /api/auth/admin/users/{id}
```

### Products

```text
GET    /api/products
POST   /api/products
GET    /api/products/{id}
PUT    /api/products/{id}
DELETE /api/products/{id}
```

### Inventory

```text
GET    /api/inventory
POST   /api/inventory
GET    /api/inventory/{productId}
PUT    /api/inventory/{productId}
DELETE /api/inventory/{productId}
```

### Orders

```text
GET  /api/orders
POST /api/orders
GET  /api/orders/{id}
POST /api/orders/{id}/cancel
GET  /api/orders/wallet/{customerName}
GET  /api/orders/profile/{customerName}
PUT  /api/orders/profile/{customerName}
```

### Notifications

```text
GET    /api/notifications
GET    /api/notifications/unread-count
PUT    /api/notifications/read-all
DELETE /api/notifications/{id}
DELETE /api/notifications
```

## Troubleshooting

### Auth service does not start

```powershell
docker compose ps mysql auth-service
docker compose logs --tail=100 auth-service
```

Confirm MySQL is healthy and `auth_db` is granted to `kafkaapp`.

### JWKS is unavailable

```powershell
curl.exe -v http://localhost:8085/.well-known/jwks.json
```

A working response is HTTP `200` with a JSON `keys` array.

### Google OAuth reports invalid client

Confirm:

- `.env` contains a real Google client ID and secret.
- The Google OAuth client is a **Web application**.
- This redirect URI is registered:

```text
http://localhost:8085/login/oauth2/code/google
```

- The Google OAuth app includes the tester account under Test users.
- Auth service was recreated after changing `.env`.

### Profile update fails

Confirm `order_db.user_profiles` exists:

```powershell
docker exec kafka-shop-mysql mysql -uroot -prootpassword `
  -e "SHOW TABLES FROM order_db;"
```

The table should include a `profile_picture LONGTEXT` column. Restart the order service after rebuilding:

```powershell
docker compose up -d --build order-service
```

### View logs

```powershell
docker compose logs -f auth-service
docker compose logs -f order-service
docker compose logs -f inventory-service
docker compose logs -f notification-service
docker compose logs -f kafka-shop-ui
```

## Postman

Import:

```text
postman/kafka-order-management.postman_collection.json
```

The collection contains authentication and microservice requests.

## Run locally without Docker

Prerequisites:

- JDK 21+
- Maven
- Node 22+
- Local MySQL on port 3306
- Local Kafka on port 9092

Build:

```powershell
mvn clean package -DskipTests
```

Start Eureka and the services individually, then Angular:

```powershell
java -jar eureka-server/target/eureka-server-1.0.0-SNAPSHOT.jar
java -jar auth-service/target/auth-service-1.0.0-SNAPSHOT.jar
java -jar api-gateway/target/api-gateway-1.0.0-SNAPSHOT.jar
java -jar product-service/target/product-service-1.0.0-SNAPSHOT.jar
java -jar inventory-service/target/inventory-service-1.0.0-SNAPSHOT.jar
java -jar order-service/target/order-service-1.0.0-SNAPSHOT.jar
java -jar notification-service/target/notification-service-1.0.0-SNAPSHOT.jar

cd kafka-shop-ui
npm install
npm start
```

## Known design gaps

- The notification model is currently not associated with a single customer, so notification access is not fully isolated by customer.
- Kafka publishing is not protected by an outbox transaction.
- OAuth2 providers require externally created real credentials.

## Contributor

Sumit Mote — project creator and maintainer
