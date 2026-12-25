-- Full schema for all modules. Works on MySQL 8 and on H2 in MySQL mode (tests).
-- All DATETIME(6) columns hold UTC instants.

CREATE TABLE users (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    email         VARCHAR(120) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    name          VARCHAR(80)  NOT NULL,
    role          VARCHAR(20)  NOT NULL,
    created_at    DATETIME(6)  NOT NULL,
    CONSTRAINT uk_users_email UNIQUE (email)
);

CREATE TABLE profiles (
    user_id                 BIGINT      NOT NULL PRIMARY KEY,
    age                     INT         NULL,
    caffeine_sensitivity    VARCHAR(10) NOT NULL,
    pregnant                BOOLEAN     NOT NULL,
    lactose_intolerant      BOOLEAN     NOT NULL,
    limits_sugar            BOOLEAN     NOT NULL,
    daily_caffeine_limit_mg INT         NULL,
    sweetness               INT         NOT NULL,
    bitterness              INT         NOT NULL,
    acidity                 INT         NOT NULL,
    milkiness               INT         NOT NULL,
    CONSTRAINT fk_profiles_user FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE TABLE products (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    name             VARCHAR(80)  NOT NULL,
    description      VARCHAR(300) NOT NULL,
    category         VARCHAR(20)  NOT NULL,
    price_idr        BIGINT       NOT NULL,
    caffeine_mg      INT          NOT NULL,
    sugar_g          INT          NOT NULL,
    contains_lactose BOOLEAN      NOT NULL,
    sweetness        INT          NOT NULL,
    bitterness       INT          NOT NULL,
    acidity          INT          NOT NULL,
    milkiness        INT          NOT NULL,
    available        BOOLEAN      NOT NULL
);
CREATE INDEX idx_products_category ON products (category);

CREATE TABLE orders (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id    BIGINT      NOT NULL,
    status     VARCHAR(20) NOT NULL,
    total_idr  BIGINT      NOT NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_orders_user FOREIGN KEY (user_id) REFERENCES users (id)
);
CREATE INDEX idx_orders_user_created ON orders (user_id, created_at);

CREATE TABLE order_items (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id       BIGINT      NOT NULL,
    product_id     BIGINT      NOT NULL,
    product_name   VARCHAR(80) NOT NULL,
    quantity       INT         NOT NULL,
    unit_price_idr BIGINT      NOT NULL,
    caffeine_mg    INT         NOT NULL,
    CONSTRAINT fk_order_items_order FOREIGN KEY (order_id) REFERENCES orders (id),
    CONSTRAINT fk_order_items_product FOREIGN KEY (product_id) REFERENCES products (id)
);
CREATE INDEX idx_order_items_order ON order_items (order_id);
CREATE INDEX idx_order_items_product ON order_items (product_id);

CREATE TABLE payments (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id   BIGINT       NOT NULL,
    reference  VARCHAR(40)  NOT NULL,
    status     VARCHAR(20)  NOT NULL,
    amount_idr BIGINT       NOT NULL,
    qr_payload VARCHAR(300) NOT NULL,
    created_at DATETIME(6)  NOT NULL,
    expires_at DATETIME(6)  NOT NULL,
    paid_at    DATETIME(6)  NULL,
    CONSTRAINT uk_payments_order UNIQUE (order_id),
    CONSTRAINT uk_payments_reference UNIQUE (reference),
    CONSTRAINT fk_payments_order FOREIGN KEY (order_id) REFERENCES orders (id)
);
CREATE INDEX idx_payments_status_paid ON payments (status, paid_at);

CREATE TABLE payment_events (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    event_id    VARCHAR(64) NOT NULL,
    payment_id  BIGINT      NOT NULL,
    status      VARCHAR(20) NOT NULL,
    received_at DATETIME(6) NOT NULL,
    CONSTRAINT uk_payment_events_event UNIQUE (event_id),
    CONSTRAINT fk_payment_events_payment FOREIGN KEY (payment_id) REFERENCES payments (id)
);

CREATE TABLE recommendation_history (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id    BIGINT       NOT NULL,
    run_at     DATETIME(6)  NOT NULL,
    rank_no    INT          NOT NULL,
    product_id BIGINT       NOT NULL,
    score      DOUBLE       NOT NULL,
    reason     VARCHAR(400) NOT NULL,
    CONSTRAINT fk_rec_history_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_rec_history_product FOREIGN KEY (product_id) REFERENCES products (id)
);
CREATE INDEX idx_rec_history_user_run ON recommendation_history (user_id, run_at);
CREATE INDEX idx_rec_history_product ON recommendation_history (product_id);
