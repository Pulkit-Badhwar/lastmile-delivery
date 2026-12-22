-- Runs automatically when MySQL starts with an empty database
CREATE DATABASE IF NOT EXISTS delivery;
CREATE USER IF NOT EXISTS 'delivery_user'@'%' IDENTIFIED BY 'delivery_pass';
GRANT ALL PRIVILEGES ON delivery.* TO 'delivery_user'@'%';

CREATE DATABASE IF NOT EXISTS rider;
CREATE USER IF NOT EXISTS 'rider_user'@'%' IDENTIFIED BY 'rider_pass';
GRANT ALL PRIVILEGES ON rider.* TO 'rider_user'@'%';

FLUSH PRIVILEGES;