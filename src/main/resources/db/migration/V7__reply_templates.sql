CREATE TABLE service_reply_templates (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  name VARCHAR(100) NOT NULL,
  content VARCHAR(4000) NOT NULL,
  category_id BIGINT NULL,
  created_by BIGINT NOT NULL,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  CONSTRAINT fk_reply_template_category FOREIGN KEY (category_id) REFERENCES service_categories(id),
  CONSTRAINT fk_reply_template_creator FOREIGN KEY (created_by) REFERENCES users(id),
  INDEX idx_reply_template_active_name (active, name)
);
