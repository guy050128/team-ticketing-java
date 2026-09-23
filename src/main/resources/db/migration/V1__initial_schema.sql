CREATE TABLE users (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  email VARCHAR(190) NOT NULL UNIQUE,
  password_hash VARCHAR(100) NOT NULL,
  display_name VARCHAR(80) NOT NULL,
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
);
CREATE TABLE teams (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  name VARCHAR(120) NOT NULL,
  created_by BIGINT NOT NULL,
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  CONSTRAINT fk_team_creator FOREIGN KEY (created_by) REFERENCES users(id)
);
CREATE TABLE team_members (
  team_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  role VARCHAR(24) NOT NULL,
  joined_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (team_id, user_id),
  CONSTRAINT fk_tm_team FOREIGN KEY (team_id) REFERENCES teams(id),
  CONSTRAINT fk_tm_user FOREIGN KEY (user_id) REFERENCES users(id)
);
CREATE TABLE projects (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  team_id BIGINT NOT NULL,
  name VARCHAR(140) NOT NULL,
  description VARCHAR(1000),
  created_by BIGINT NOT NULL,
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  CONSTRAINT fk_project_team FOREIGN KEY (team_id) REFERENCES teams(id),
  CONSTRAINT fk_project_creator FOREIGN KEY (created_by) REFERENCES users(id),
  INDEX idx_projects_team (team_id, created_at)
);
CREATE TABLE tickets (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  project_id BIGINT NOT NULL,
  title VARCHAR(200) NOT NULL,
  description TEXT,
  status VARCHAR(24) NOT NULL,
  priority VARCHAR(16) NOT NULL,
  assignee_id BIGINT,
  due_at TIMESTAMP(6) NULL,
  version BIGINT NOT NULL DEFAULT 0,
  created_by BIGINT NOT NULL,
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  CONSTRAINT fk_ticket_project FOREIGN KEY (project_id) REFERENCES projects(id),
  CONSTRAINT fk_ticket_assignee FOREIGN KEY (assignee_id) REFERENCES users(id),
  CONSTRAINT fk_ticket_creator FOREIGN KEY (created_by) REFERENCES users(id),
  INDEX idx_ticket_project_status (project_id, status, updated_at),
  INDEX idx_ticket_assignee_status (assignee_id, status, updated_at)
);
CREATE TABLE ticket_events (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  ticket_id BIGINT NOT NULL,
  actor_id BIGINT NOT NULL,
  event_type VARCHAR(40) NOT NULL,
  old_value VARCHAR(500),
  new_value VARCHAR(500),
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  CONSTRAINT fk_event_ticket FOREIGN KEY (ticket_id) REFERENCES tickets(id),
  CONSTRAINT fk_event_actor FOREIGN KEY (actor_id) REFERENCES users(id),
  INDEX idx_event_ticket_time (ticket_id, created_at)
);
