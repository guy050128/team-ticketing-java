CREATE TABLE service_messages (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  ticket_id BIGINT NOT NULL,
  sender_id BIGINT NOT NULL,
  content VARCHAR(4000) NOT NULL,
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  CONSTRAINT fk_service_message_ticket FOREIGN KEY (ticket_id) REFERENCES service_tickets(id),
  CONSTRAINT fk_service_message_sender FOREIGN KEY (sender_id) REFERENCES users(id),
  INDEX idx_service_message_ticket_time (ticket_id, created_at)
);

CREATE TABLE service_notifications (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  ticket_id BIGINT NULL,
  title VARCHAR(120) NOT NULL,
  body VARCHAR(1000) NOT NULL,
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  read_at TIMESTAMP(6) NULL,
  CONSTRAINT fk_service_notification_user FOREIGN KEY (user_id) REFERENCES users(id),
  CONSTRAINT fk_service_notification_ticket FOREIGN KEY (ticket_id) REFERENCES service_tickets(id),
  INDEX idx_service_notification_user_read (user_id, read_at)
);

CREATE TABLE service_external_deliveries (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  ticket_id BIGINT NULL,
  channel VARCHAR(12) NOT NULL,
  status VARCHAR(24) NOT NULL DEFAULT 'NOT_CONFIGURED',
  message VARCHAR(1000) NOT NULL,
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  CONSTRAINT fk_external_delivery_user FOREIGN KEY (user_id) REFERENCES users(id),
  CONSTRAINT fk_external_delivery_ticket FOREIGN KEY (ticket_id) REFERENCES service_tickets(id),
  INDEX idx_external_delivery_ticket (ticket_id, created_at)
);

CREATE TABLE service_ratings (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  ticket_id BIGINT NOT NULL,
  customer_id BIGINT NOT NULL,
  attitude INT NOT NULL,
  speed INT NOT NULL,
  result INT NOT NULL,
  comment VARCHAR(2000),
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  CONSTRAINT fk_service_rating_ticket FOREIGN KEY (ticket_id) REFERENCES service_tickets(id),
  CONSTRAINT fk_service_rating_customer FOREIGN KEY (customer_id) REFERENCES users(id),
  CONSTRAINT uk_service_rating_ticket UNIQUE (ticket_id)
);
