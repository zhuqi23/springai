-- 演示数据：仅用于本地 H2 内存库，切 MySQL 后请删除或改为幂等写法
INSERT INTO pay_order (out_trade_no, transaction_id, total_fee, openid, status) VALUES
('T202611300001', '4200002000202611300001', 990, 'oUser_001', 'SUCCESS'),
('T202611300002', '4200002000202611300002', 12900, 'oUser_002', 'SUCCESS');
