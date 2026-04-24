CREATE DATABASE IF NOT EXISTS hs DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

USE hs;

DROP TABLE IF EXISTS sys_user;
CREATE TABLE sys_user (
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    username    VARCHAR(50)     NOT NULL,
    password    VARCHAR(100)    NOT NULL,
    nickname    VARCHAR(50)              DEFAULT NULL,
    role        VARCHAR(20)     NOT NULL DEFAULT 'user',
    status      TINYINT         NOT NULL DEFAULT 1 COMMENT '1 enabled, 0 disabled',
    plan_id     INT             NOT NULL DEFAULT 0 COMMENT '0 free 1-3 paid tier',
    plan_expire_at DATETIME              DEFAULT NULL,
    created_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted     TINYINT         NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_username (username)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

INSERT INTO sys_user (username, password, nickname, role) VALUES
('admin', '$2a$10$DtorVPGQ5//t9l2Yo4vHeeQuTN7NRe8GOSY6hwz8EcLfZQKFvgcGi', 'admin', 'admin'),
('user',  '$2a$10$DtorVPGQ5//t9l2Yo4vHeeQuTN7NRe8GOSY6hwz8EcLfZQKFvgcGi', 'user',  'user');

DROP TABLE IF EXISTS kb_folder;
CREATE TABLE kb_folder (
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    name        VARCHAR(100)    NOT NULL,
    parent_id   BIGINT UNSIGNED NOT NULL DEFAULT 0,
    user_id     BIGINT UNSIGNED NOT NULL,
    sort        INT             NOT NULL DEFAULT 0,
    created_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted     TINYINT         NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_user_parent (user_id, parent_id, deleted)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

DROP TABLE IF EXISTS kb_dataset;
CREATE TABLE kb_dataset (
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    folder_id   BIGINT UNSIGNED NOT NULL,
    name        VARCHAR(100)    NOT NULL,
    description VARCHAR(500)             DEFAULT NULL,
    user_id     BIGINT UNSIGNED NOT NULL,
    created_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted     TINYINT         NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_user_folder (user_id, folder_id, deleted)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

DROP TABLE IF EXISTS kb_file;
CREATE TABLE kb_file (
    id           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    dataset_id   BIGINT UNSIGNED NOT NULL,
    user_id      BIGINT UNSIGNED NOT NULL,
    filename     VARCHAR(255)    NOT NULL,
    object_key   VARCHAR(500)    NOT NULL,
    mime         VARCHAR(100)             DEFAULT NULL,
    size         BIGINT          NOT NULL DEFAULT 0,
    chunk_count  INT             NOT NULL DEFAULT 0,
    status       VARCHAR(20)     NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/PROCESSING/READY/FAILED',
    error_msg    VARCHAR(1000)            DEFAULT NULL,
    created_at   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted      TINYINT         NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_dataset (dataset_id, deleted),
    KEY idx_user (user_id, deleted)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

DROP TABLE IF EXISTS chat_session;
CREATE TABLE chat_session (
    id                BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    user_id           BIGINT UNSIGNED NOT NULL,
    title             VARCHAR(100)             DEFAULT NULL,
    model_key         VARCHAR(50)     NOT NULL,
    dataset_ids_json  VARCHAR(500)             DEFAULT NULL,
    created_at        DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted           TINYINT         NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_user (user_id, deleted, id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

DROP TABLE IF EXISTS pay_order;
CREATE TABLE pay_order (
    id               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    user_id          BIGINT UNSIGNED NOT NULL,
    plan_id          INT             NOT NULL,
    channel          VARCHAR(16)     NOT NULL COMMENT 'ALIPAY/WECHAT',
    amount_fen       INT             NOT NULL,
    status           VARCHAR(20)     NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/PAID/CLOSED',
    out_trade_no     VARCHAR(64)     NOT NULL,
    third_trade_no   VARCHAR(128)             DEFAULT NULL,
    created_at       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    paid_at          DATETIME                 DEFAULT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_out_trade_no (out_trade_no),
    KEY idx_user_created (user_id, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

DROP TABLE IF EXISTS chat_message;
CREATE TABLE chat_message (
    id                BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    session_id        BIGINT UNSIGNED NOT NULL,
    role              VARCHAR(16)     NOT NULL COMMENT 'user/assistant/system',
    content           LONGTEXT        NOT NULL,
    attachments_json  TEXT                     DEFAULT NULL,
    token_count       INT             NOT NULL DEFAULT 0,
    created_at        DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted           TINYINT         NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_session (session_id, deleted, id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
