-- 演示表：支付订单，供 DBTool 查询验证
CREATE TABLE IF NOT EXISTS pay_order (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    out_trade_no VARCHAR(64) NOT NULL,
    transaction_id VARCHAR(64),
    total_fee INT,
    openid VARCHAR(64),
    status VARCHAR(16),
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
