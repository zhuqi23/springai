-- 演示数据：仅用于本地 H2 内存库，切 MySQL 后请删除或改为幂等写法
INSERT INTO pay_order (out_trade_no, transaction_id, total_fee, openid, status) VALUES
('T202611300001', '4200002000202611300001', 990, 'oUser_001', 'SUCCESS'),
('T202611300002', '4200002000202611300002', 12900, 'oUser_002', 'SUCCESS');

INSERT INTO category (name) VALUES ('餐饮'), ('交通'), ('购物');

-- H2 语法：用 TIMESTAMPADD 造“今天/昨天”的演示数据，便于验证“昨天餐饮花费”类问题
INSERT INTO consume_record (category_id, amount, merchant, consume_time) VALUES
((SELECT id FROM category WHERE name = '餐饮'), 58.50, '沙县小吃', TIMESTAMPADD(DAY, -1, CURRENT_TIMESTAMP)),
((SELECT id FROM category WHERE name = '餐饮'), 128.00, '海底捞', TIMESTAMPADD(DAY, -1, CURRENT_TIMESTAMP)),
((SELECT id FROM category WHERE name = '交通'), 12.00, '地铁', TIMESTAMPADD(DAY, -1, CURRENT_TIMESTAMP)),
((SELECT id FROM category WHERE name = '餐饮'), 45.00, '麦当劳', CURRENT_TIMESTAMP),
((SELECT id FROM category WHERE name = '购物'), 199.00, '超市', TIMESTAMPADD(DAY, -2, CURRENT_TIMESTAMP));
