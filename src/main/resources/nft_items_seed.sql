INSERT INTO nft_items (id, name, description, price_matic, type, active, default_item, created_at) VALUES
(1, 'Classic Blue Back', 'Traditional blue card back design for a classic feel.', 0.001, 'STANDARD', true, false, NOW()),
(2, 'Golden Dragon Back', 'Exquisite golden dragon pattern, symbol of power and luck.', 0.005, 'STANDARD', true, false, NOW()),
(3, 'Cyberpunk Frame', 'Futuristic neon frame to make your profile stand out.', 0.002, 'STANDARD', true, false, NOW())
ON DUPLICATE KEY UPDATE
name = VALUES(name),
description = VALUES(description),
price_matic = VALUES(price_matic),
active = VALUES(active);
