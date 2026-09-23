CREATE TABLE notifications (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  recipient_id BIGINT NOT NULL,
  ticket_id BIGINT NOT NULL,
  actor_id BIGINT NOT NULL,
  event_type VARCHAR(40) NOT NULL,
  read_at TIMESTAMP(6) NULL,
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  CONSTRAINT fk_notification_recipient FOREIGN KEY (recipient_id) REFERENCES users(id),
  CONSTRAINT fk_notification_ticket FOREIGN KEY (ticket_id) REFERENCES tickets(id),
  CONSTRAINT fk_notification_actor FOREIGN KEY (actor_id) REFERENCES users(id),
  INDEX idx_notification_inbox (recipient_id, id),
  INDEX idx_notification_unread (recipient_id, read_at)
);
ALTER TABLE tickets ADD INDEX idx_ticket_project_due (project_id, due_at, status);
