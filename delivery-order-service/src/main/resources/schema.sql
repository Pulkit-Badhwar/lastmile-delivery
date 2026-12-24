CREATE TABLE IF NOT EXISTS delivery_order (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  order_no VARCHAR(36) NOT NULL UNIQUE,
  status VARCHAR(20) NOT NULL,
  weight_kg DECIMAL(5,2) NOT NULL,
  otp VARCHAR(4) NOT NULL,
  rider_id BIGINT, rider_name VARCHAR(255),
  attempt_count INT NOT NULL,
  idempotency_key VARCHAR(255) UNIQUE,
  version BIGINT NOT NULL,
  name VARCHAR(255) NOT NULL, phone VARCHAR(10) NOT NULL, line1 VARCHAR(255) NOT NULL,
  pincode VARCHAR(6) NOT NULL, zone VARCHAR(3) NOT NULL,
  window_date DATE NOT NULL, slot VARCHAR(20) NOT NULL,
  INDEX idx_status (status),
  INDEX idx_zone_date (zone, window_date)
);
CREATE TABLE IF NOT EXISTS delivery_attempt (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  order_id BIGINT NOT NULL,
  attempt_no INT NOT NULL,
  outcome VARCHAR(20) NOT NULL,
  reason VARCHAR(255),
  attempted_at TIMESTAMP(6) NOT NULL,
  FOREIGN KEY (order_id) REFERENCES delivery_order(id)
);
CREATE TABLE IF NOT EXISTS proof_of_delivery (
  order_id BIGINT PRIMARY KEY,
  received_by VARCHAR(255) NOT NULL,
  delivered_at TIMESTAMP(6) NOT NULL,
  FOREIGN KEY (order_id) REFERENCES delivery_order(id)
);
CREATE TABLE IF NOT EXISTS processed_message (
  message_id VARCHAR(100) PRIMARY KEY,
  processed_at TIMESTAMP(6) NOT NULL
);
CREATE TABLE IF NOT EXISTS outbox_message (
  message_id VARCHAR(36) PRIMARY KEY,
  destination VARCHAR(100) NOT NULL,
  type_id VARCHAR(100) NOT NULL,
  payload VARCHAR(4000) NOT NULL,
  request_id VARCHAR(255),
  created_at TIMESTAMP(6) NOT NULL,
  published_at TIMESTAMP(6),
  INDEX idx_outbox_pending (published_at, created_at)
);
