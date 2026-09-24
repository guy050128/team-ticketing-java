ALTER TABLE users
  ADD COLUMN account_role VARCHAR(24) NOT NULL DEFAULT 'CUSTOMER',
  ADD COLUMN phone VARCHAR(32) NULL;

CREATE TABLE employee_profiles (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL UNIQUE,
  employee_no VARCHAR(24) NOT NULL UNIQUE,
  employee_type VARCHAR(16) NOT NULL,
  work_status VARCHAR(16) NOT NULL DEFAULT 'ON_DUTY',
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  CONSTRAINT fk_employee_user FOREIGN KEY (user_id) REFERENCES users(id)
);

CREATE TABLE service_categories (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  code VARCHAR(40) NOT NULL UNIQUE,
  name VARCHAR(80) NOT NULL,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
);

CREATE TABLE employee_skills (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  employee_id BIGINT NOT NULL,
  category_id BIGINT NOT NULL,
  skill_level TINYINT NOT NULL,
  UNIQUE KEY uk_employee_category_skill (employee_id, category_id),
  CONSTRAINT fk_skill_employee FOREIGN KEY (employee_id) REFERENCES employee_profiles(id),
  CONSTRAINT fk_skill_category FOREIGN KEY (category_id) REFERENCES service_categories(id)
);

INSERT INTO service_categories (code, name) VALUES
  ('REPAIR', '故障报修'),
  ('COMPLAINT', '投诉建议'),
  ('CONSULTATION', '业务咨询'),
  ('OTHER', '其他问题');
