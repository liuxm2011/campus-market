-- 萍乡学院演示商品封面图修复（2026-11-17）
-- 背景：原 10/27 批次文件名不同但内容重复（仅 4 种 md5），改为 11 张内容互不相同的图片
SET NAMES utf8mb4;

UPDATE `ct_product` SET `cover_url` = '/mk/upload/2026/11/17/px_meal_20261117.jpg'     WHERE `id` = 88501;
UPDATE `ct_product` SET `cover_url` = '/mk/upload/2026/11/17/px_parcel_20261117.jpg'   WHERE `id` = 88502;
UPDATE `ct_product` SET `cover_url` = '/mk/upload/2026/11/17/px_ppt_20261117.jpg'      WHERE `id` = 88503;
UPDATE `ct_product` SET `cover_url` = '/mk/upload/2026/11/17/px_video_20261117.jpg'    WHERE `id` = 88504;
UPDATE `ct_product` SET `cover_url` = '/mk/upload/2026/11/17/px_run_20261117.jpg'      WHERE `id` = 88505;
UPDATE `ct_product` SET `cover_url` = '/mk/upload/2026/11/17/px_earbuds_20261117.jpg'  WHERE `id` = 88511;
UPDATE `ct_product` SET `cover_url` = '/mk/upload/2026/11/17/px_book_20261117.jpg'     WHERE `id` = 88512;
UPDATE `ct_product` SET `cover_url` = '/mk/upload/2026/11/17/px_lamp_20261117.jpg'     WHERE `id` = 88513;
UPDATE `ct_product` SET `cover_url` = '/mk/upload/2026/11/17/px_lipstick_20261117.jpg' WHERE `id` = 88514;
UPDATE `ct_product` SET `cover_url` = '/mk/upload/2026/11/17/px_keyboard_20261117.jpg' WHERE `id` = 88515;
UPDATE `ct_product` SET `cover_url` = '/mk/upload/2026/11/17/px_watch_20261117.jpg'    WHERE `id` = 88516;

UPDATE `ct_product_image` SET `url` = '/mk/upload/2026/11/17/px_meal_20261117.jpg'     WHERE `product_id` = 88501 AND `sort` = 0;
UPDATE `ct_product_image` SET `url` = '/mk/upload/2026/11/17/px_parcel_20261117.jpg'   WHERE `product_id` = 88502 AND `sort` = 0;
UPDATE `ct_product_image` SET `url` = '/mk/upload/2026/11/17/px_ppt_20261117.jpg'      WHERE `product_id` = 88503 AND `sort` = 0;
UPDATE `ct_product_image` SET `url` = '/mk/upload/2026/11/17/px_video_20261117.jpg'    WHERE `product_id` = 88504 AND `sort` = 0;
UPDATE `ct_product_image` SET `url` = '/mk/upload/2026/11/17/px_run_20261117.jpg'      WHERE `product_id` = 88505 AND `sort` = 0;
UPDATE `ct_product_image` SET `url` = '/mk/upload/2026/11/17/px_earbuds_20261117.jpg'  WHERE `product_id` = 88511 AND `sort` = 0;
UPDATE `ct_product_image` SET `url` = '/mk/upload/2026/11/17/px_book_20261117.jpg'     WHERE `product_id` = 88512 AND `sort` = 0;
UPDATE `ct_product_image` SET `url` = '/mk/upload/2026/11/17/px_lamp_20261117.jpg'     WHERE `product_id` = 88513 AND `sort` = 0;
UPDATE `ct_product_image` SET `url` = '/mk/upload/2026/11/17/px_lipstick_20261117.jpg' WHERE `product_id` = 88514 AND `sort` = 0;
UPDATE `ct_product_image` SET `url` = '/mk/upload/2026/11/17/px_keyboard_20261117.jpg' WHERE `product_id` = 88515 AND `sort` = 0;
UPDATE `ct_product_image` SET `url` = '/mk/upload/2026/11/17/px_watch_20261117.jpg'    WHERE `product_id` = 88516 AND `sort` = 0;

-- 88515/88516 商品标题与描述改为与图片一致
UPDATE `ct_product`
   SET `title` = '宿舍静音无线键盘',
       `description` = '宿舍用静音键盘，白色 87 键，键程手感和笔记本接近，USB-C 充电一次用一个月。毕业出，功能正常无磕碰，可现场试打。',
       `price` = 45.00, `orig_price` = 128.00, `cond_level` = 2
 WHERE `id` = 88515;

UPDATE `ct_product`
   SET `title` = '白色简约手表 全新',
       `description` = '买来没怎么戴，白色表带简约百搭，石英机芯走时准，日常防水。全新带原盒，校内面交可当面验。',
       `price` = 60.00, `orig_price` = 199.00, `cond_level` = 1
 WHERE `id` = 88516;
