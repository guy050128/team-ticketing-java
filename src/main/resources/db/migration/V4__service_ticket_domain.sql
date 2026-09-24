CREATE TABLE ticket_daily_sequences (
  sequence_date DATE PRIMARY KEY,
  current_value INT NOT NULL
);

CREATE TABLE service_tickets (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  ticket_number VARCHAR(24) NOT NULL UNIQUE,
  customer_id BIGINT NOT NULL,
  category_id BIGINT NOT NULL,
  support_profile_id BIGINT NULL,
  worker_profile_id BIGINT NULL,
  title VARCHAR(200) NOT NULL,
  description TEXT,
  difficulty VARCHAR(16) NOT NULL,
  urgency VARCHAR(16) NOT NULL,
  status VARCHAR(32) NOT NULL,
  resolution TEXT,
  work_started_at TIMESTAMP(6) NULL,
  resolution_submitted_at TIMESTAMP(6) NULL,
  version BIGINT NOT NULL DEFAULT 0,
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  CONSTRAINT fk_service_ticket_customer FOREIGN KEY (customer_id) REFERENCES users(id),
  CONSTRAINT fk_service_ticket_category FOREIGN KEY (category_id) REFERENCES service_categories(id),
  CONSTRAINT fk_service_ticket_support FOREIGN KEY (support_profile_id) REFERENCES employee_profiles(id),
  CONSTRAINT fk_service_ticket_worker FOREIGN KEY (worker_profile_id) REFERENCES employee_profiles(id),
  INDEX idx_service_customer_created (customer_id, created_at),
  INDEX idx_service_worker_status (worker_profile_id, status),
  INDEX idx_service_status_created (status, created_at)
);

CREATE TABLE service_ticket_events (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  ticket_id BIGINT NOT NULL,
  actor_id BIGINT NOT NULL,
  event_type VARCHAR(40) NOT NULL,
  old_value VARCHAR(300),
  new_value VARCHAR(1000),
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  CONSTRAINT fk_service_event_ticket FOREIGN KEY (ticket_id) REFERENCES service_tickets(id),
  CONSTRAINT fk_service_event_actor FOREIGN KEY (actor_id) REFERENCES users(id),
  INDEX idx_service_event_time (ticket_id, created_at)
);
