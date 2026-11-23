-- CampusHub 新模型初始建表脚本。
-- 该脚本用于新建空数据库；已有数据库请通过 Flyway/Liquibase 做版本迁移。

CREATE TABLE IF NOT EXISTS `user` (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(64) NOT NULL,
    phone VARCHAR(20) NOT NULL,
    password VARCHAR(255) NOT NULL,
    credit_score INT NOT NULL DEFAULT 70,
    avatar_url VARCHAR(512) NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    school_id BIGINT NULL,
    student_id VARCHAR(64) NULL,
    rating_avg DECIMAL(3, 2) NOT NULL DEFAULT 0.00,
    status TINYINT NOT NULL DEFAULT 1,
    deleted_at DATETIME(3) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_phone (phone),
    UNIQUE KEY uk_user_student (student_id),
    KEY idx_user_name (name),
    KEY idx_user_school (school_id),
    KEY idx_user_status (status),
    CONSTRAINT chk_user_rating CHECK (
        credit_score >= 0 AND rating_avg >= 0 AND rating_avg <= 5
    )
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS demand (
    id BIGINT NOT NULL AUTO_INCREMENT,
    publisher_id BIGINT NOT NULL,
    status TINYINT NOT NULL DEFAULT 1,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    title VARCHAR(120) NOT NULL,
    content TEXT NOT NULL,
    pictures_url JSON NULL,
    time DATETIME(3) NULL,
    school_id BIGINT NOT NULL,
    category VARCHAR(32) NOT NULL,
    location VARCHAR(255) NULL,
    deadline DATETIME(3) NULL,
    need_person INT NOT NULL DEFAULT 1,
    accepted_person INT NOT NULL DEFAULT 0,
    deleted_at DATETIME(3) NULL,
    PRIMARY KEY (id),
    KEY idx_demand_publisher (publisher_id),
    KEY idx_demand_status (status),
    KEY idx_demand_school (school_id),
    KEY idx_demand_category (category),
    KEY idx_demand_deadline (deadline),
    CONSTRAINT fk_demand_publisher FOREIGN KEY (publisher_id) REFERENCES `user` (id) ON DELETE RESTRICT,
    CONSTRAINT chk_demand_people CHECK (
        need_person >= 1 AND accepted_person >= 0 AND accepted_person <= need_person
    )
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS acceptance (
    id BIGINT NOT NULL AUTO_INCREMENT,
    demand_id BIGINT NOT NULL,
    acceptor_id BIGINT NOT NULL,
    status TINYINT NOT NULL DEFAULT 0,
    accepted_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    confirmed_at DATETIME(3) NULL,
    completed_at DATETIME(3) NULL,
    cancelled_by BIGINT NULL,
    cancelled_at DATETIME(3) NULL,
    cancel_reason VARCHAR(255) NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_acceptance_demand_acceptor (demand_id, acceptor_id),
    KEY idx_acceptance_demand (demand_id),
    KEY idx_acceptance_acceptor (acceptor_id),
    KEY idx_acceptance_status (status),
    CONSTRAINT fk_acceptance_demand FOREIGN KEY (demand_id) REFERENCES demand (id) ON DELETE RESTRICT,
    CONSTRAINT fk_acceptance_acceptor FOREIGN KEY (acceptor_id) REFERENCES `user` (id) ON DELETE RESTRICT,
    CONSTRAINT fk_acceptance_cancelled_by FOREIGN KEY (cancelled_by) REFERENCES `user` (id) ON DELETE RESTRICT
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS conversations (
    id BIGINT NOT NULL AUTO_INCREMENT,
    type TINYINT NOT NULL,
    demand_id BIGINT NOT NULL,
    private_user_low_id BIGINT NULL,
    private_user_high_id BIGINT NULL,
    conversation_key VARCHAR(96)
        GENERATED ALWAYS AS (
            CASE
                WHEN type = 1 THEN CONCAT('G:', demand_id)
                ELSE CONCAT('P:', demand_id, ':', private_user_low_id, ':', private_user_high_id)
            END
        ) STORED,
    last_msg_id BIGINT NULL,
    last_msg_at DATETIME(3) NULL,
    status TINYINT NOT NULL DEFAULT 1,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_conversation_key (conversation_key),
    KEY idx_conversation_demand (demand_id),
    KEY idx_conversation_last_msg_at (last_msg_at),
    KEY idx_conversation_status (status),
    CONSTRAINT fk_conversation_demand FOREIGN KEY (demand_id) REFERENCES demand (id) ON DELETE RESTRICT,
    CONSTRAINT fk_conversation_low_user FOREIGN KEY (private_user_low_id) REFERENCES `user` (id) ON DELETE RESTRICT,
    CONSTRAINT fk_conversation_high_user FOREIGN KEY (private_user_high_id) REFERENCES `user` (id) ON DELETE RESTRICT,
    CONSTRAINT chk_conversation_scope CHECK (
        (type = 1 AND private_user_low_id IS NULL AND private_user_high_id IS NULL)
        OR
        (type = 2 AND private_user_low_id IS NOT NULL
            AND private_user_high_id IS NOT NULL
            AND private_user_low_id < private_user_high_id)
    )
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS message (
    id BIGINT NOT NULL AUTO_INCREMENT,
    conversation_id BIGINT NOT NULL,
    publisher_id BIGINT NOT NULL,
    type TINYINT NOT NULL,
    content TEXT NULL,
    picture_url VARCHAR(512) NULL,
    status TINYINT NOT NULL DEFAULT 1,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_message_conversation_created (conversation_id, created_at, id),
    KEY idx_message_sender (publisher_id),
    CONSTRAINT fk_message_conversation FOREIGN KEY (conversation_id) REFERENCES conversations (id) ON DELETE RESTRICT,
    CONSTRAINT fk_message_sender FOREIGN KEY (publisher_id) REFERENCES `user` (id) ON DELETE RESTRICT,
    CONSTRAINT chk_message_content CHECK (
        (type = 1 AND content IS NOT NULL AND picture_url IS NULL)
        OR
        (type = 2 AND picture_url IS NOT NULL AND content IS NULL)
    )
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

ALTER TABLE conversations
    ADD CONSTRAINT fk_conversation_last_message
    FOREIGN KEY (last_msg_id) REFERENCES message (id) ON DELETE RESTRICT;

CREATE TABLE IF NOT EXISTS conversation_member (
    id BIGINT NOT NULL AUTO_INCREMENT,
    conversation_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    role TINYINT NOT NULL,
    unread_count INT NOT NULL DEFAULT 0,
    status TINYINT NOT NULL DEFAULT 1,
    joined_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_member_conversation_user (conversation_id, user_id),
    KEY idx_member_user_status (user_id, status),
    CONSTRAINT fk_member_conversation FOREIGN KEY (conversation_id) REFERENCES conversations (id) ON DELETE RESTRICT,
    CONSTRAINT fk_member_user FOREIGN KEY (user_id) REFERENCES `user` (id) ON DELETE RESTRICT
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS comment (
    id BIGINT NOT NULL AUTO_INCREMENT,
    publisher_id BIGINT NOT NULL,
    acceptor_id BIGINT NOT NULL,
    content TEXT NOT NULL,
    score TINYINT NOT NULL,
    pictures_url JSON NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    acceptance_id BIGINT NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_comment_acceptance (acceptance_id),
    KEY idx_comment_publisher (publisher_id),
    KEY idx_comment_acceptor_created (acceptor_id, created_at),
    CONSTRAINT fk_comment_publisher FOREIGN KEY (publisher_id) REFERENCES `user` (id) ON DELETE RESTRICT,
    CONSTRAINT fk_comment_acceptor FOREIGN KEY (acceptor_id) REFERENCES `user` (id) ON DELETE RESTRICT,
    CONSTRAINT fk_comment_acceptance FOREIGN KEY (acceptance_id) REFERENCES acceptance (id) ON DELETE RESTRICT,
    CONSTRAINT chk_comment_score CHECK (score >= 1 AND score <= 5)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
