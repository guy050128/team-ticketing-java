CREATE TABLE ticket_assignments (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  ticket_id BIGINT NOT NULL,
  support_profile_id BIGINT NOT NULL,
  worker_profile_id BIGINT NOT NULL,
  assigned_by BIGINT NOT NULL,
  recommendation_score INT NOT NULL DEFAULT 0,
  workload_units INT NOT NULL DEFAULT 0,
  reason VARCHAR(500),
  assigned_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  CONSTRAINT fk_assignment_ticket FOREIGN KEY (ticket_id) REFERENCES service_tickets(id),
  CONSTRAINT fk_assignment_support FOREIGN KEY (support_profile_id) REFERENCES employee_profiles(id),
  CONSTRAINT fk_assignment_worker FOREIGN KEY (worker_profile_id) REFERENCES employee_profiles(id),
  CONSTRAINT fk_assignment_actor FOREIGN KEY (assigned_by) REFERENCES users(id),
  INDEX idx_assignment_ticket_time (ticket_id, assigned_at)
);

CREATE TABLE ticket_transfer_requests (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  ticket_id BIGINT NOT NULL,
  requester_profile_id BIGINT NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'REQUESTED',
  reviewer_id BIGINT NULL,
  reason VARCHAR(1000) NOT NULL,
  review_note VARCHAR(1000),
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  reviewed_at TIMESTAMP(6) NULL,
  CONSTRAINT fk_transfer_ticket FOREIGN KEY (ticket_id) REFERENCES service_tickets(id),
  CONSTRAINT fk_transfer_requester FOREIGN KEY (requester_profile_id) REFERENCES employee_profiles(id),
  CONSTRAINT fk_transfer_reviewer FOREIGN KEY (reviewer_id) REFERENCES users(id),
  INDEX idx_transfer_status_created (status, created_at)
);
