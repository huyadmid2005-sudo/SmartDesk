SET NAMES utf8mb4 COLLATE utf8mb4_0900_ai_ci;
-- SmartDesk MVP, MySQL 8.0.16+. Run on a new database.
CREATE DATABASE IF NOT EXISTS smartdesk_db CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE smartdesk_db;
SET time_zone = '+00:00';
CREATE TABLE departments (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, code VARCHAR(30) NOT NULL UNIQUE, name VARCHAR(100) NOT NULL UNIQUE,
 description VARCHAR(500), active BOOLEAN NOT NULL DEFAULT TRUE, is_support BOOLEAN NOT NULL DEFAULT FALSE,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
);
CREATE TABLE users (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, employee_code VARCHAR(30) NOT NULL UNIQUE, full_name VARCHAR(100) NOT NULL,
 email VARCHAR(254) NOT NULL UNIQUE, password_hash VARCHAR(255), phone VARCHAR(30), job_title VARCHAR(100),
 department_id BIGINT NOT NULL, status ENUM('PENDING','ACTIVE','DISABLED') NOT NULL DEFAULT 'PENDING',
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 FOREIGN KEY(department_id) REFERENCES departments(id)
);
CREATE TABLE roles (id BIGINT PRIMARY KEY AUTO_INCREMENT, code VARCHAR(50) NOT NULL UNIQUE, name VARCHAR(100) NOT NULL, description VARCHAR(500));
CREATE TABLE permissions (id BIGINT PRIMARY KEY AUTO_INCREMENT, code VARCHAR(80) NOT NULL UNIQUE, name VARCHAR(150) NOT NULL);
CREATE TABLE user_roles (user_id BIGINT NOT NULL, role_id BIGINT NOT NULL, PRIMARY KEY(user_id,role_id), FOREIGN KEY(user_id) REFERENCES users(id), FOREIGN KEY(role_id) REFERENCES roles(id));
CREATE TABLE role_permissions (role_id BIGINT NOT NULL, permission_id BIGINT NOT NULL, PRIMARY KEY(role_id,permission_id), FOREIGN KEY(role_id) REFERENCES roles(id), FOREIGN KEY(permission_id) REFERENCES permissions(id));
CREATE TABLE refresh_tokens (id BIGINT PRIMARY KEY AUTO_INCREMENT, user_id BIGINT NOT NULL, token_hash CHAR(64) NOT NULL UNIQUE, expires_at DATETIME(6) NOT NULL, revoked_at DATETIME(6), created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), FOREIGN KEY(user_id) REFERENCES users(id));
CREATE TABLE password_reset_tokens (id BIGINT PRIMARY KEY AUTO_INCREMENT, user_id BIGINT NOT NULL, token_hash CHAR(64) NOT NULL UNIQUE, purpose ENUM('RESET','ACTIVATION') NOT NULL DEFAULT 'RESET', expires_at DATETIME(6) NOT NULL, used_at DATETIME(6), created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), FOREIGN KEY(user_id) REFERENCES users(id));
CREATE TABLE support_groups (id BIGINT PRIMARY KEY AUTO_INCREMENT, department_id BIGINT NOT NULL, name VARCHAR(100) NOT NULL, active BOOLEAN NOT NULL DEFAULT TRUE, UNIQUE(department_id,name), FOREIGN KEY(department_id) REFERENCES departments(id));
CREATE TABLE support_group_members (group_id BIGINT NOT NULL, user_id BIGINT NOT NULL, member_type ENUM('AGENT','MANAGER') NOT NULL DEFAULT 'AGENT', PRIMARY KEY(group_id,user_id), FOREIGN KEY(group_id) REFERENCES support_groups(id), FOREIGN KEY(user_id) REFERENCES users(id));
CREATE TABLE categories (id BIGINT PRIMARY KEY AUTO_INCREMENT, department_id BIGINT NOT NULL, name VARCHAR(100) NOT NULL, active BOOLEAN NOT NULL DEFAULT TRUE, UNIQUE(department_id,name), FOREIGN KEY(department_id) REFERENCES departments(id));
CREATE TABLE request_types (id BIGINT PRIMARY KEY AUTO_INCREMENT, category_id BIGINT NOT NULL, name VARCHAR(100) NOT NULL, active BOOLEAN NOT NULL DEFAULT TRUE, UNIQUE(category_id,name), FOREIGN KEY(category_id) REFERENCES categories(id));
CREATE TABLE priorities (id BIGINT PRIMARY KEY AUTO_INCREMENT, code VARCHAR(30) NOT NULL UNIQUE, name VARCHAR(100) NOT NULL, sort_order INT NOT NULL UNIQUE, active BOOLEAN NOT NULL DEFAULT TRUE);
-- department_id/category_id are derived from request_type_id via joins, not duplicated.
-- ticket_code is exposed by the API as CONCAT('TK-', LPAD(id, GREATEST(6, CHAR_LENGTH(id)), '0')).
CREATE TABLE tickets (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, requester_id BIGINT NOT NULL, assignee_id BIGINT NULL,
 request_type_id BIGINT NOT NULL, requested_priority_id BIGINT NOT NULL, priority_id BIGINT NOT NULL,
 title VARCHAR(255) NOT NULL, description TEXT NOT NULL,
 status ENUM('NEW','ASSIGNED','IN_PROGRESS','WAITING_FOR_INFO','RESOLVED','CLOSED','CANCELLED') NOT NULL DEFAULT 'NEW',
 first_accepted_at DATETIME(6), resolved_at DATETIME(6), closed_at DATETIME(6), cancelled_at DATETIME(6),
 version BIGINT NOT NULL DEFAULT 0, created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 FOREIGN KEY(requester_id) REFERENCES users(id), FOREIGN KEY(assignee_id) REFERENCES users(id), FOREIGN KEY(request_type_id) REFERENCES request_types(id), FOREIGN KEY(requested_priority_id) REFERENCES priorities(id), FOREIGN KEY(priority_id) REFERENCES priorities(id),
 CHECK (CHAR_LENGTH(TRIM(title)) BETWEEN 1 AND 255), CHECK (CHAR_LENGTH(TRIM(description)) BETWEEN 1 AND 5000),
 CHECK ((status IN ('NEW','CANCELLED') AND assignee_id IS NULL) OR (status NOT IN ('NEW','CANCELLED') AND assignee_id IS NOT NULL)),
 INDEX idx_ticket_requester(requester_id,created_at), INDEX idx_ticket_assignee(assignee_id,status), INDEX idx_ticket_status(status,created_at), INDEX idx_ticket_type(request_type_id,status)
);
CREATE TABLE ticket_comments (id BIGINT PRIMARY KEY AUTO_INCREMENT, ticket_id BIGINT NOT NULL, author_id BIGINT NOT NULL, kind ENUM('PUBLIC','INTERNAL','INFO_REQUEST','INFO_RESPONSE') NOT NULL DEFAULT 'PUBLIC', content TEXT NOT NULL, created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), FOREIGN KEY(ticket_id) REFERENCES tickets(id), FOREIGN KEY(author_id) REFERENCES users(id), UNIQUE(ticket_id,id), CHECK(CHAR_LENGTH(TRIM(content)) BETWEEN 1 AND 5000), INDEX(ticket_id,created_at));
CREATE TABLE ticket_resolutions (id BIGINT PRIMARY KEY AUTO_INCREMENT, ticket_id BIGINT NOT NULL, agent_id BIGINT NOT NULL, resolution TEXT NOT NULL, created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), FOREIGN KEY(ticket_id) REFERENCES tickets(id), FOREIGN KEY(agent_id) REFERENCES users(id), UNIQUE(ticket_id,id), CHECK(CHAR_LENGTH(TRIM(resolution)) BETWEEN 1 AND 5000));
CREATE TABLE ticket_attachments (id BIGINT PRIMARY KEY AUTO_INCREMENT, ticket_id BIGINT NOT NULL, comment_id BIGINT, resolution_id BIGINT, uploader_id BIGINT NOT NULL, original_name VARCHAR(255) NOT NULL, storage_key VARCHAR(255) NOT NULL UNIQUE, mime_type VARCHAR(150) NOT NULL, size_bytes BIGINT NOT NULL, scan_status ENUM('PENDING','CLEAN','REJECTED') NOT NULL DEFAULT 'PENDING', created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), FOREIGN KEY(ticket_id) REFERENCES tickets(id), FOREIGN KEY(ticket_id,comment_id) REFERENCES ticket_comments(ticket_id,id), FOREIGN KEY(ticket_id,resolution_id) REFERENCES ticket_resolutions(ticket_id,id), FOREIGN KEY(uploader_id) REFERENCES users(id), CHECK(size_bytes BETWEEN 1 AND 10485760), CHECK(comment_id IS NULL OR resolution_id IS NULL));
CREATE TABLE ticket_histories (id BIGINT PRIMARY KEY AUTO_INCREMENT, ticket_id BIGINT NOT NULL, actor_id BIGINT NOT NULL, action VARCHAR(60) NOT NULL, old_status VARCHAR(30), new_status VARCHAR(30), old_values JSON, new_values JSON, reason VARCHAR(2000), visibility ENUM('PUBLIC','INTERNAL') NOT NULL DEFAULT 'INTERNAL', created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), FOREIGN KEY(ticket_id) REFERENCES tickets(id), FOREIGN KEY(actor_id) REFERENCES users(id), INDEX(ticket_id,created_at));
CREATE TABLE ticket_assignments (id BIGINT PRIMARY KEY AUTO_INCREMENT, ticket_id BIGINT NOT NULL, assigned_by BIGINT NOT NULL, assignee_id BIGINT NOT NULL, note VARCHAR(1000), assigned_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), ended_at DATETIME(6), FOREIGN KEY(ticket_id) REFERENCES tickets(id), FOREIGN KEY(assigned_by) REFERENCES users(id), FOREIGN KEY(assignee_id) REFERENCES users(id), INDEX(ticket_id,assigned_at));
CREATE TABLE ticket_ratings (id BIGINT PRIMARY KEY AUTO_INCREMENT, ticket_id BIGINT NOT NULL UNIQUE, score TINYINT NOT NULL, comment VARCHAR(1000), created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), FOREIGN KEY(ticket_id) REFERENCES tickets(id), CHECK(score BETWEEN 1 AND 5));
CREATE TABLE idempotency_keys (id BIGINT PRIMARY KEY AUTO_INCREMENT, user_id BIGINT NOT NULL, request_key VARCHAR(128) NOT NULL, request_hash CHAR(64) NOT NULL, ticket_id BIGINT, created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), expires_at DATETIME(6) NOT NULL, UNIQUE(user_id,request_key), FOREIGN KEY(user_id) REFERENCES users(id), FOREIGN KEY(ticket_id) REFERENCES tickets(id));
CREATE TABLE notifications (id BIGINT PRIMARY KEY AUTO_INCREMENT, user_id BIGINT NOT NULL, ticket_id BIGINT, event_type VARCHAR(60) NOT NULL, title VARCHAR(255) NOT NULL, message VARCHAR(1000) NOT NULL, read_at DATETIME(6), created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), FOREIGN KEY(user_id) REFERENCES users(id), FOREIGN KEY(ticket_id) REFERENCES tickets(id), INDEX(user_id,read_at,created_at));
CREATE TABLE audit_logs (id BIGINT PRIMARY KEY AUTO_INCREMENT, actor_id BIGINT, action VARCHAR(80) NOT NULL, entity_type VARCHAR(80) NOT NULL, entity_id BIGINT, details JSON, created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), FOREIGN KEY(actor_id) REFERENCES users(id), INDEX(entity_type,entity_id), INDEX(created_at));
CREATE VIEW v_ticket_overview AS SELECT t.*, CONCAT('TK-',LPAD(t.id,GREATEST(6,CHAR_LENGTH(t.id)),'0')) AS ticket_code, rt.category_id, c.department_id, d.name AS department_name, c.name AS category_name, rt.name AS request_type_name, p.code AS priority_code FROM tickets t JOIN request_types rt ON rt.id=t.request_type_id JOIN categories c ON c.id=rt.category_id JOIN departments d ON d.id=c.department_id JOIN priorities p ON p.id=t.priority_id;
