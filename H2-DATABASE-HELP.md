# H2 Database Access Guide

Each microservice runs its own embedded file-based H2 database with the web console enabled.

## H2 Web Console URLs & Credentials

Ensure the target service is running, then open the corresponding console in your browser:

| Service | Port | Web Console URL | JDBC URL |
|---|---|---|---|
| **Product Service** | `8081` | http://localhost:8081/h2-console | `jdbc:h2:file:./data/product-db` |
| **Inventory Service** | `8082` | http://localhost:8082/h2-console | `jdbc:h2:file:./data/inventory-db` |
| **Order Service** | `8083` | http://localhost:8083/h2-console | `jdbc:h2:file:./data/order-db` |
| **Notification Service** | `8084` | http://localhost:8084/h2-console | `jdbc:h2:file:./data/notification-db` |

## Login Settings
- **Saved Settings**: Generic H2 (Embedded)
- **Setting Name**: Generic H2 (Embedded)
- **Driver Class**: `org.h2.Driver`
- **JDBC URL**: *(Copy from table above)*
- **User Name**: `sa`
- **Password**: *(leave empty)*

## Useful Tables to Query
- **Product**: `SELECT * FROM PRODUCTS;`
- **Inventory**: `SELECT * FROM INVENTORY;`
- **Order**: `SELECT * FROM CUSTOMER_ORDERS;` and `SELECT * FROM ORDER_LINES;`
- **Notification**: `SELECT * FROM NOTIFICATIONS;`
