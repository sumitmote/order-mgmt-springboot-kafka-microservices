CREATE DATABASE IF NOT EXISTS auth_db;
CREATE DATABASE IF NOT EXISTS product_db;
CREATE DATABASE IF NOT EXISTS inventory_db;
CREATE DATABASE IF NOT EXISTS order_db;
CREATE DATABASE IF NOT EXISTS notification_db;

GRANT ALL PRIVILEGES ON auth_db.* TO 'kafkaapp'@'%';
GRANT ALL PRIVILEGES ON product_db.* TO 'kafkaapp'@'%';
GRANT ALL PRIVILEGES ON inventory_db.* TO 'kafkaapp'@'%';
GRANT ALL PRIVILEGES ON order_db.* TO 'kafkaapp'@'%';
GRANT ALL PRIVILEGES ON notification_db.* TO 'kafkaapp'@'%';
FLUSH PRIVILEGES;
