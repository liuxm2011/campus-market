# 冷启动假数据生图清单（萍乡学院 · `school_id=688`）

> 用途：直接发送给 Gemini 批量生成图片。图片生成后按「建议文件名」回传到一个目录，后续即可一键映射写入线上 `ct_product`、`ct_product_image`、`ct_user`（并同步补齐 `ct_wanted` 纯文字需求卡），解决冷启动页面单薄的问题。

---

## 一、现状盘点（基于 2026-12-31 线上真实数据）

| 分类 ID | 分类名 | 现有在售 | 本次补齐 | 补齐后在售 |
| --- | --- | --- | --- | --- |
| `1` | 数码 | 1 | **7 张** | 8 |
| `4` | 图书 | 1 | **6 张** | 7 |
| `27` | 宿舍好物 | 3 | **5 张** | 8 |
| `9` | 美妆 | 1 | **5 张** | 6 |
| `5` | 生活 | 5 | **4 张** | 9 |
| `10` | 其他 | 3 | **4 张** | 7 |
| `25` | 服务 | 5 | **3 张** | 8 |
| `26` | 跑腿 | 2 | **2 张** | 4 |
| — | **闲置/服务合计** | **21** | **36 张** | **57** |
| — | **发布者头像** | — | **10 张** | 10 位活跃种子同学 |
| — | **找同学（`ct_wanted`）** | 0（6 条已过期） | 0 张（纯文字便签卡） | 后续同步灌入 **14 条** |

---

## 二、发给 Gemini 的全局风格规范（建议放在首条提示词里）

请严格按以下规范生成图片：

1. **商品/服务封面图（36 张）**
   - **比例**：统一 **`4:3` 横版**（适配首页 `328×236rpx`、搜索页 `328×240rpx`、详情页画廊 `678×510rpx`，不会裁坏主体）。
   - **风格**：**中国高校学生用手机随手拍的真实闲置实拍图**（**绝对不要**电商白底棚拍、不要精修广告图）。
   - **场景与光线**：自然日光或暖色宿舍台灯，放在木纹宿舍书桌、床单、瓷砖地面、阳台窗台、图书馆桌面或操场长椅上，背景略微自然虚化，可有一点点真实生活感（如水杯、书角、窗帘一角）。
   - **禁忌**：禁止出现水印、价格标签、App 界面截图、二维码、手机边框、可读的大段文字或乱码汉字（尤其是书本、电脑屏幕、海报和瓶身）。
2. **发布者头像（10 张）**
   - **比例**：统一 **`1:1` 正方形**（页面展示为圆形头像 `72×72rpx`）。
   - **风格**：真实、自然、年轻的中国大学生日常头像风格（风景、宠物、胶片感、背影、咖啡、校园一角、可爱插画等混合，不要千篇一律网红脸）。
3. **文件命名**：每张图请按表格中的「建议文件名」保存（`.png` 或 `.jpg` 均可）。

> **可直接复制给 Gemini 的开场指令**：
> 你是一名负责中国高校二手闲置小程序「小短弓」冷启动素材的摄影助手。请按下面清单逐批生成图片。所有商品图必须是 `4:3` 横版、真实手机随手拍质感（宿舍木桌/床单/阳台/校园实景，自然光，微虚化日常背景），严禁白底电商棚拍、严禁水印和价格标签、严禁乱码汉字；所有头像为 `1:1` 正方形，自然多元的大学生风格。

---

## 三、商品与服务封面图清单（共 36 张，`4:3` 横版）

### 1. 数码（`category_id=1`，7 张）

| 文件名 | 拟配标题（参考售价 / 成色） | 给 Gemini 的生图提示词 |
| --- | --- | --- |
| `digital-01.jpg` | 罗技 G304 无线鼠标 白色（¥95 / 几乎全新） | Candid smartphone photo, 4:3 landscape, a clean matte white wireless gaming mouse resting next to its tiny USB receiver on a light oak Chinese college dorm desk beside a dark mouse pad edge, soft natural window daylight, realistic slight shadows, no text, no watermark. |
| `digital-02.jpg` | 小米 20000mAh 充电宝 快充版（¥55 / 轻微使用） | Candid smartphone photo, 4:3 landscape, a minimalist matte dark-gray rectangular portable power bank with a coiled white USB-C cable lying on a beige cotton bedsheet in a university dorm room, natural daylight, authentic secondhand listing feel, no legible logos or text. |
| `digital-03.jpg` | iPad 触控笔 磁吸款 几乎全新（¥75 / 几乎全新） | Candid smartphone photo, 4:3 landscape, a sleek white stylus pen placed diagonally on a light wooden study table next to the edge of a tablet in a sage-green magnetic case, warm afternoon window light, casual overhead-angle phone shot, no text, no watermark. |
| `digital-04.jpg` | Type-C 七合一扩展坞 铝合金（¥48 / 轻微使用） | Candid smartphone photo, 4:3 landscape, a compact space-gray aluminum USB-C multiport hub adapter with short braided cable sitting beside a closed silver laptop corner on a wooden desk, soft diffused daylight, realistic phone photography, no text or watermarks. |
| `digital-05.jpg` | 笔记本铝合金散热支架 可折叠（¥38 / 几乎全新） | Candid smartphone photo, 4:3 landscape, a silver foldable aluminum laptop stand fully opened on a student dorm desk with a subtle grid mat underneath, natural side lighting, authentic casual shot, clean uncluttered background, no text. |
| `digital-06.jpg` | 漫步者桌面小音箱 一对 音质正常（¥65 / 轻微使用） | Candid smartphone photo, 4:3 landscape, a pair of compact matte black and warm wood-grain desktop bookshelf speakers sitting neatly on a dorm shelf beside a small ceramic mug, cozy indoor daylight, candid college student photo, no readable text. |
| `digital-07.jpg` | 65W 氮化镓充电头+编织数据线（¥50 / 全新） | Candid smartphone photo, 4:3 landscape, a compact cream-white GaN wall charger block and a neatly coiled braided charging cable placed inside an opened plain kraft cardboard box on a wooden table, bright natural daylight, authentic phone shot, no text. |

### 2. 图书（`category_id=4`，6 张）

> 注：为避免 AI 生成乱码汉字，书本封面采用**侧拍叠放、牛皮纸/简约色块封面或打开内页局部虚化**构图，画面干净真实。

| 文件名 | 拟配标题（参考售价 / 成色） | 给 Gemini 的生图提示词 |
| --- | --- | --- |
| `book-01.jpg` | 高等数学上下册 同济版（¥20 / 轻微使用） | Candid smartphone photo, 4:3 landscape, a stack of two thick college math textbooks seen from an angled side-top view showing neat white page edges, colorful sticky index tabs sticking out, resting on a wooden dorm desk beside a gel pen, natural daylight, blurred minimalist covers with no legible text. |
| `book-02.jpg` | 考研英语词汇红宝书+笔记（¥18 / 轻微使用） | Candid smartphone photo, 4:3 landscape, a thick paperback vocabulary study book slightly opened beside pastel yellow and pink highlighters and a blank lined notebook on a university library wooden table, soft daylight, natural depth of field, no legible text. |
| `book-03.jpg` | Java 核心技术+算法图解 打包出（¥45 / 几乎全新） | Candid smartphone photo, 4:3 landscape, three thick hardcover computer science reference books stacked neatly at a slight angle with geometric navy and coral spine designs on a dorm bookshelf, soft window light, authentic student photo, no readable words. |
| `book-04.jpg` | 计算机二级 Office 题库 干净无写（¥12 / 几乎全新） | Candid smartphone photo, 4:3 landscape, two clean paperback exam prep workbooks lying flat side by side on a pale wood desk with a blue mechanical pencil across the corner, bright morning daylight, minimalist cover designs with no legible text. |
| `book-05.jpg` | 课外小说三本 东野圭吾/余华（¥28 / 几乎全新） | Candid smartphone photo, 4:3 landscape, three slim fiction paperbacks fanned neatly on a cream linen tablecloth next to a clear glass of water, cozy afternoon sunlight casting soft leaf shadows, tasteful minimal cover art, no legible text. |
| `book-06.jpg` | 大学物理+线性代数 辅导书（¥16 / 明显使用） | Candid smartphone photo, 4:3 landscape, a neat pile of three well-loved university study workbooks wrapped slightly with a thin rubber band and pastel bookmark flags peeking out, sitting on a metal dorm bunk desk, candid natural light, no readable text. |

### 3. 宿舍好物（`category_id=27`，5 张）

| 文件名 | 拟配标题（参考售价 / 成色） | 给 Gemini 的生图提示词 |
| --- | --- | --- |
| `dorm-01.jpg` | 床上小书桌 可折叠带杯托（¥22 / 几乎全新） | Candid smartphone photo, 4:3 landscape, a pastel cream foldable wooden lap desk with dark metal legs, cup slot, and tablet groove standing open on a light gray plaid college dorm bedsheet, natural daylight, authentic phone shot, no text. |
| `dorm-02.jpg` | 宿舍床帘 遮光蓝灰色 1.9m（¥30 / 轻微使用） | Candid smartphone photo, 4:3 landscape, a soft slate-blue blackout bunk bed curtain neatly folded into a square bundle tied with a white ribbon on a dorm bed edge, showing thick woven fabric texture, soft indoor light, no text. |
| `dorm-03.jpg` | 透明桌面收纳盒 三层抽屉式（¥15 / 几乎全新） | Candid smartphone photo, 4:3 landscape, a clear acrylic three-drawer desktop organizer holding small neat skincare items, cotton swabs, and hair clips on a wooden dorm desk, bright natural window light, candid real-life shot, no logos or text. |
| `dorm-04.jpg` | 宿舍小电风扇 USB 夹式静音（¥18 / 轻微使用） | Candid smartphone photo, 4:3 landscape, a compact matte sage-green clip-on mini USB desk fan clipped onto the white metal rail of a college bunk desk, soft daylight, authentic student listing photo, no text. |
| `dorm-05.jpg` | 全身穿衣镜 简约白框 离校出（¥35 / 轻微使用） | Candid smartphone photo, 4:3 landscape, a tall slim white-framed full-length standing mirror leaning gently against a light beige wall in a tidy college dorm corner, reflecting a blurred window curtain and plant, natural daylight, no people, no text. |

### 4. 美妆（`category_id=9`，5 张）

> 注：所有瓶身/管身采用无品牌字样或虚化质感，符合校园二手/闲置真实感，避免侵权 logo 与 AI 乱码。

| 文件名 | 拟配标题（参考售价 / 成色） | 给 Gemini 的生图提示词 |
| --- | --- | --- |
| `beauty-01.jpg` | 氨基酸洗面奶 全新未拆封（¥28 / 全新） | Candid smartphone photo, 4:3 landscape, a minimalist matte white and soft blue squeeze tube of facial cleanser lying neatly beside its sealed plain white outer box on a light stone dorm vanity shelf, clean daylight, unbranded blank packaging, no legible text. |
| `beauty-02.jpg` | 哑光九色眼影盘 仅试色一次（¥32 / 几乎全新） | Candid smartphone photo, 4:3 landscape, an open square nine-pan matte eyeshadow palette in warm milk-tea, terracotta, and cocoa shades sitting on a cream cotton mat next to a small wooden makeup brush, soft daylight, realistic tiny swatch mark in one pan, no text. |
| `beauty-03.jpg` | 淡香木质调香水 剩八成多（¥65 / 轻微使用） | Candid smartphone photo, 4:3 landscape, a minimalist clear square glass perfume bottle filled about 80% with pale amber liquid and topped with a matte black cap, standing near a sunlit dorm window ledge, soft shadows, blank cream label with no text. |
| `beauty-04.jpg` | 卷发棒 32mm 负离子恒温（¥48 / 几乎全新） | Candid smartphone photo, 4:3 landscape, a pastel pink-and-cream ceramic hair curling iron with its neatly looped cord lying flat on a light wooden vanity table beside two claw clips, natural window light, candid phone photo, no text. |
| `beauty-05.jpg` | 补水保湿面膜 盒装未开封 10片（¥30 / 全新） | Candid smartphone photo, 4:3 landscape, a neat stack of five sleek minimalist white and soft botanical-green sheet mask pouches leaning against a clean white ceramic tray on a dorm desk, bright natural light, unbranded packaging, no legible text. |

### 5. 生活（`category_id=5`，4 张）

| 文件名 | 拟配标题（参考售价 / 成色） | 给 Gemini 的生图提示词 |
| --- | --- | --- |
| `life-01.jpg` | 膳魔师风格保温杯 480ml 奶白（¥35 / 几乎全新） | Candid smartphone photo, 4:3 landscape, a sleek matte cream-white stainless steel insulated thermos flask standing beside its detached lid on a sunlit wooden dorm desk, subtle daylight reflections, realistic casual phone shot, no logos or text. |
| `life-02.jpg` | 折叠晴雨伞 奶油色 黑胶防晒（¥18 / 轻微使用） | Candid smartphone photo, 4:3 landscape, a compact folded cream-colored UV umbrella neatly slipped halfway out of its matching fabric sleeve resting on a clean dorm windowsill or wooden bench, soft natural daylight, no text. |
| `life-03.jpg` | 大容量双肩电脑包 浅灰 15.6寸（¥42 / 几乎全新） | Candid smartphone photo, 4:3 landscape, a minimalist light-gray canvas laptop backpack standing upright on a wooden college dorm chair against a pale wall, natural side light showing fabric weave and clean zippers, candid secondhand photo, no logos or text. |
| `life-04.jpg` | 瑜伽垫 加厚防滑 莫兰迪绿（¥25 / 轻微使用） | Candid smartphone photo, 4:3 landscape, a neatly rolled dusty sage-green foam yoga mat secured with a simple black elastic carry strap resting on a light tile dorm balcony floor with soft daylight streaming in, authentic casual shot, no text. |

### 6. 其他（`category_id=10`，4 张）

| 文件名 | 拟配标题（参考售价 / 成色） | 给 Gemini 的生图提示词 |
| --- | --- | --- |
| `other-01.jpg` | 羽毛球拍一对 送拍包和半桶球（¥60 / 轻微使用） | Candid smartphone photo, 4:3 landscape, two badminton rackets in matte navy and terracotta accents crossed neatly beside an unzipped dark racket bag and a white plastic tube of feathered shuttlecocks on outdoor campus concrete bench, bright daylight, no legible text. |
| `other-02.jpg` | 尤克里里 23寸 初学者款带琴包（¥95 / 几乎全新） | Candid smartphone photo, 4:3 landscape, a warm honey-toned wooden 23-inch ukulele leaning casually against a padded beige gig bag in the corner of a sunlit dorm room floor, natural daylight showing wood grain, authentic listing photo, no text. |
| `other-03.jpg` | 20寸万向轮行李箱 奶白色（¥85 / 轻微使用） | Candid smartphone photo, 4:3 landscape, a clean ribbed matte cream-white 20-inch hardshell carry-on suitcase with rose-gold handle standing on neutral light gray tiled hallway floor near a sunlit doorway, candid smartphone shot, no stickers or text. |
| `other-04.jpg` | 拍立得风格相框+夹子串灯（¥15 / 全新） | Candid smartphone photo, 4:3 landscape, a coiled warm-white fairy string light with tiny clear photo clips and a small bundle of blank cream mini photo frames resting on a wooden desk, cozy soft evening lamp glow, no legible text. |

### 7. 服务（`category_id=25`，3 张）

> 注：用真实校园学习/创作场景图作为封面，比纯文字海报更真实、无 AI 乱码。

| 文件名 | 拟配标题（参考售价 / 成色） | 给 Gemini 的生图提示词 |
| --- | --- | --- |
| `service-01.jpg` | 校园约拍 毕业照/写真/活动跟拍（¥60 / 全新） | Candid smartphone photo, 4:3 landscape, a sleek black mirrorless camera with a 35mm lens resting on a sunlit green campus lawn beside a woven canvas camera strap, soft golden hour campus trees blurred in background, authentic college photographer photo, no text. |
| `service-02.jpg` | 海报/修图/证件照精修 当天出（¥15 / 全新） | Candid smartphone photo, 4:3 landscape, a minimalist wooden study desk featuring a thin laptop showing abstract pastel color-block layout grids (no readable text), a compact black drawing tablet with stylus, and a warm ceramic coffee cup, soft natural light. |
| `service-03.jpg` | 四六级/考研英语作文批改辅导（¥20 / 全新） | Candid smartphone photo, 4:3 landscape, a neat college desk setup with an open blank-ruled notebook, fountain pen, pastel sticky notes, and a small pair of reading glasses beside a cup of warm tea near a library window, serene daylight, no readable text. |

### 8. 跑腿（`category_id=26`，2 张）

| 文件名 | 拟配标题（参考售价 / 成色） | 给 Gemini 的生图提示词 |
| --- | --- | --- |
| `errand-01.jpg` | 代打印资料 彩色/黑白送到寝室楼下（¥5 / 全新） | Candid smartphone photo, 4:3 landscape, a neatly clipped stack of crisp white printed study papers bound with a matte black binder clip next to a simple blue highlighter sitting on a wooden desk, soft daylight, blurred surface with no legible text. |
| `errand-02.jpg` | 校园代寄大件/行李箱搬运帮手（¥15 / 全新） | Candid smartphone photo, 4:3 landscape, a small collapsible black hand trolley cart holding two tidy sealed plain brown cardboard moving boxes standing on a clean sunny university walkway beside green trees, candid realistic smartphone photo, no logos or text. |

---

## 四、发布者头像清单（共 10 张，`1:1` 正方形）

> 用途：给新增的 10 个种子学生账号配头像，让逛校园列表的「卖家」看起来多元且真实。

| 文件名 | 建议昵称 | 给 Gemini 的生图提示词 |
| --- | --- | --- |
| `avatar-01.jpg` | 阿橘在赶 ddl | Square 1:1 natural film-style photo, a fluffy ginger tabby cat napping peacefully on a sunlit wooden window sill, warm soft grain, cozy student avatar vibe, no text. |
| `avatar-02.jpg` | 南风吹过操场 | Square 1:1 candid phone photo, pastel pink and blue dusk sunset clouds glowing above university campus trees and a blurred track field horizon, peaceful mood, no text. |
| `avatar-03.jpg` | 小林不想早八 | Square 1:1 cozy illustration avatar, minimal cute flat hand-drawn doodle of a sleepy Shiba Inu puppy wearing round glasses with a tiny coffee cup on warm cream background, no text. |
| `avatar-04.jpg` | 冰美式加两份 | Square 1:1 lifestyle phone photo, a clear glass cup of iced americano coffee with sunlit water ripples on a pale wooden cafe table, bright airy morning light, no text. |
| `avatar-05.jpg` | 羽毛球小分队 | Square 1:1 candid daylight photo, a single crisp white feathered shuttlecock resting on a green outdoor sports court line, shallow depth of field, vibrant fresh tone, no text. |
| `avatar-06.jpg` | 晚安月亮岛 | Square 1:1 dreamy minimalist photograph, a tiny bright crescent moon glowing in a soft deep indigo twilight sky above pine tree silhouettes, calm aesthetic, no text. |
| `avatar-07.jpg` | 软糖与旧书店 | Square 1:1 aesthetic close-up photo, a small ceramic vase with three fresh white chamomile daisies beside a linen-bound book edge in gentle sunlight, warm tones, no text. |
| `avatar-08.jpg` | 骑车去一食堂 | Square 1:1 candid campus photo, the front basket of a pastel blue vintage bicycle carrying a plain canvas tote bag parked under leafy sycamore shade, sunny afternoon, no text. |
| `avatar-09.jpg` | 熬夜调色中 | Square 1:1 cozy flat digital illustration, a cute minimal retro camera icon held by a tiny cartoon bear paw on soft sage-green background, clean rounded lines, no text. |
| `avatar-10.jpg` | 橘子汽水 | Square 1:1 bright summer photo, a sunlit glass bottle of fizzy orange soda with fresh water droplets resting on a clean white ledge against pale blue sky, fresh vibe, no text. |

---

## 五、附：无需生图的「找同学（`ct_wanted`）」灌库规划（14 条）

> 「找同学」页目前有效需求为 **0 条**，且卡片为纯文字便签（不依赖商品封面图），图片回传后我会同步写入这 14 条：

- **找物品（8 条）**：收二手高等数学下册、求购 20 寸行李箱离校用、收一台宿舍夹式小风扇、想收一把入门尤克里里、求购二手无线静音鼠标、求收拍立得相纸/空白相框、收一张寝室遮光床帘、急收一对羽毛球拍。
- **找人帮忙 / 找技能（6 条）**：找同学帮忙美化答辩 PPT（约 15 页）、社团招新 1 分钟短视频剪辑、期末复习求助高数/线代答疑、周五下午帮忙搬两个快递大箱子到 6 栋、找校园摄影拍一组个人写真、帮忙精修几张简历证件照。

---

## 六、图片生成后如何交给我

1. 请把生成的图片统一放进一个本地目录（例如 `design/cold-start-seed/`，**不建议直接提交原图进仓库以免仓库过大**；导入时我会先压缩到适合小程序加载的尺寸再上传至服务器 `/mk/upload/`）。
2. 尽量保持上表中的**文件名**（如 `digital-01.jpg`、`avatar-01.jpg`）；即使部分图没生成或想换主题也没关系，我会按实际存在的图片一一匹配。
3. 收到后我会完成：
   - 图片尺寸压缩（封面图控宽 `~960px` / 约 `80–150 KB`，头像 `~320px`）并上传到线上 `/mk/upload/`；
   - 生成**幂等增量 SQL / 导入脚本**（明确标记种子账号，方便日后真实用户起量后一键清理或下架）；
   - 同步写入 36 件商品 + 10 位种子同学 + 14 条「找同学」需求（发布时间自然错开分布在最近 7 天内，避免全部显示「刚刚」）；
   - 上线后逐页核验首页、搜索各分类、详情画廊、卖家头像与「找同学」列表。
