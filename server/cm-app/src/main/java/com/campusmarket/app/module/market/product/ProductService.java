package com.campusmarket.app.module.market.product;

import com.campusmarket.app.config.AsyncConfig;
import com.campusmarket.app.module.system.category.Category;
import com.campusmarket.app.module.system.category.CategoryMapper;
import com.campusmarket.app.module.system.config.ConfigService;
import com.campusmarket.app.support.content.ContentGuard;
import com.campusmarket.app.support.crypto.ContactCipher;
import com.campusmarket.app.support.ratelimit.RateLimiter;
import com.campusmarket.app.web.cursor.CursorCodec;
import com.campusmarket.common.api.ErrorCode;
import com.campusmarket.common.exception.BizException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.regex.Pattern;

/**
 * 商品域：发布、编辑、上下架、标记已售出、删除、列表、搜索、详情、联系方式。
 *
 * <p>这个类承载了接口说明书 §4.3 的 P02–P05、P09–P14。放在一个类里是有意的：
 * 「商品能不能被编辑」「能不能重新上架」这类规则彼此纠缠，拆到多个 Service 后
 * 每条规则都要跨文件确认，反而更容易漏。收藏与分享在 {@code FavoriteService}（它们的表是另一组）。
 *
 * <p>纯信息撮合模式下平台不经手资金：详情页只提供「联系卖家」，成交与否由买卖双方线下自行完成。
 *
 * <p>三条贯穿全类的纪律：
 * <ol>
 *   <li><b>{@code schoolId} 只从 token 取</b>，请求体里传了也忽略——这是数据边界（BR-07）。</li>
 *   <li><b>价格允许为 0（面议），不能小于 0</b>：平台不抽成，也不再设置最低可售价。</li>
 *   <li><b>状态变更一律 CAS</b>（{@code WHERE status = ?}），影响 0 行就回 {@code 2009}。
 *       「先查状态再 UPDATE」在并发下会双写成功。</li>
 * </ol>
 */
@Service
public class ProductService {

    private static final Logger log = LoggerFactory.getLogger(ProductService.class);

    /** 图片必须是本系统上传的（防外链与 javascript: 伪协议） */
    private static final String UPLOAD_PREFIX = "/mk/upload/";

    private static final int DEFAULT_LIMIT = 20;
    private static final int MAX_LIMIT = 50;
    private static final int MAX_TITLE = 40;
    private static final int MAX_DESCRIPTION = 1000;
    private static final int MAX_MEET_PLACE = 50;
    private static final Pattern SKILL_CATEGORY_PATTERN =
            Pattern.compile("技能|互助|PPT|排版|剪辑|摄影|修图|设计", Pattern.CASE_INSENSITIVE);

    /** 游标时间格式，与 {@code CursorCodec} 的 payload 保持一致 */
    private static final DateTimeFormatter CURSOR_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 手机号：大陆 11 位。宽松到座机会让「1234」这种无效联系方式入库，买家白跑一趟 */
    private static final Pattern PHONE = Pattern.compile("^1[3-9]\\d{9}$");

    /** 浏览数去重键的存活时间；30 分钟内同一用户重复进入详情只算一次 */
    private static final Duration VIEW_DEDUP_TTL = Duration.ofMinutes(30);

    private final ProductMapper productMapper;
    private final ProductImageMapper productImageMapper;
    private final FavoriteMapper favoriteMapper;
    private final CategoryMapper categoryMapper;
    private final com.campusmarket.app.module.system.user.UserMapper userMapper;
    private final ConfigService configService;
    private final RateLimiter rateLimiter;
    private final ContentGuard contentGuard;
    private final ContactCipher contactCipher;
    private final CursorCodec cursorCodec;
    private final StringRedisTemplate redis;
    private final Executor bizExecutor;

    public ProductService(ProductMapper productMapper,
                          ProductImageMapper productImageMapper,
                          FavoriteMapper favoriteMapper,
                          CategoryMapper categoryMapper,
                          com.campusmarket.app.module.system.user.UserMapper userMapper,
                          ConfigService configService,
                          RateLimiter rateLimiter,
                          ContentGuard contentGuard,
                          ContactCipher contactCipher,
                          CursorCodec cursorCodec,
                          StringRedisTemplate redis,
                          @Qualifier(AsyncConfig.BIZ_EXECUTOR) Executor bizExecutor) {
        this.productMapper = productMapper;
        this.productImageMapper = productImageMapper;
        this.favoriteMapper = favoriteMapper;
        this.categoryMapper = categoryMapper;
        this.userMapper = userMapper;
        this.configService = configService;
        this.rateLimiter = rateLimiter;
        this.contentGuard = contentGuard;
        this.contactCipher = contactCipher;
        this.cursorCodec = cursorCodec;
        this.redis = redis;
        this.bizExecutor = bizExecutor;
    }

    // ================================================================== 发布

    /**
     * 发布商品（API-P09）。
     *
     * <p>执行顺序：校验 → 机审 → 每日配额 → 落库。配额放在机审之后，
     * 是为了让「被违禁词拦下」的请求不消耗当天 10 条额度——用户改完再发不该被卡。
     */
    @Transactional
    public ProductVO.CreateResult create(Long sellerId, Integer tokenSchoolId, ProductRequest request) {
        int schoolId = requireSchoolId(tokenSchoolId);
        requirePhone(sellerId);

        Validated v = validate(request, true, sellerId);

        contentGuard.assertClean(v.title, v.description, v.meetPlace, v.wechat, v.qq);

        int dailyLimit = configService.getInt("mk.product.daily.limit", 10);
        if (!rateLimiter.tryAcquire(sellerId, RateLimiter.SCENE_PRODUCT_PUBLISH, dailyLimit)) {
            throw new BizException(ErrorCode.RATE_LIMITED,
                    "今天已发布 " + dailyLimit + " 件，明天再来");
        }

        LocalDateTime now = LocalDateTime.now();
        Product product = new Product();
        product.setSchoolId(schoolId);
        product.setSellerId(sellerId);
        applyValidated(product, v);
        product.setCoverUrl(v.imageUrls.get(0));
        product.setImageCount(v.imageUrls.size());
        product.setStatus(ProductEnums.Status.ON_SALE.code());
        product.setRankTime(now);
        product.setOnsaleTime(now);
        product.setViewCount(0);
        product.setFavoriteCount(0);

        productMapper.insert(product);
        insertImages(product.getId(), v.imageUrls);

        log.info("商品发布 uid={} pid={} school={} price={}", sellerId, product.getId(), schoolId, v.price);
        return new ProductVO.CreateResult(String.valueOf(product.getId()),
                ProductEnums.Status.ON_SALE.name(), now);
    }

    /**
     * 编辑商品（API-P10）。仅 {@code ON_SALE} / {@code OFF_SHELF} 可编辑。
     *
     * <p>{@code images == null} 视为「不改图片」（契约：缺省视为不变）；
     * 传了数组则**全量覆盖**，包含顺序。
     */
    @Transactional
    public void update(Long sellerId, Long productId, ProductRequest request) {
        Product existing = requireOwnProduct(sellerId, productId);

        ProductEnums.Status status = existing.statusEnum();
        if (status != ProductEnums.Status.ON_SALE && status != ProductEnums.Status.OFF_SHELF) {
            throw new BizException(ErrorCode.PRODUCT_EDIT_FORBIDDEN);
        }

        // 编辑同样过机审：改标题塞违禁词是最常见的绕过方式
        Validated v = validate(request, false, sellerId);
        contentGuard.assertClean(v.title, v.description, v.meetPlace, v.wechat, v.qq);

        Product update = new Product();
        update.setId(existing.getId());
        update.setSellerId(sellerId);
        applyValidated(update, v);

        if (v.contactDecryptFailed()) {
            // 资料里的绑定手机号解不开 → validate 里 phone 为 null → applyValidated 会算出 null 密文，
            // 而 updateContent 对 contact_phone_cipher / contact_phone_tail 是**无条件**覆盖，
            // 直接写就会把库里已有密文抹成 NULL（用户什么都没改却丢了数据）。
            // 这里补读一次完整行，把原密文/原尾号原样回写，语义上等于「这两列不改」。
            // selectHeader 不含密文列，所以必须走 selectById；只在解密失败这条罕见路径上多一次主键查询。
            Product original = productMapper.selectById(productId);
            if (original == null) {
                // 同一个事务里刚被 requireOwnProduct 读到，理论上不可能；真出现说明行已被并发删除，
                // 此时宁可报「商品不存在」也不能把密文写成 NULL
                throw new BizException(ErrorCode.PRODUCT_NOT_FOUND);
            }
            update.setContactPhoneCipher(original.getContactPhoneCipher());
            update.setContactPhoneTail(original.getContactPhoneTail());
        }

        if (v.imageUrls.isEmpty()) {
            // 没传图片：保留原封面与数量，避免 updateContent 把 cover_url 清空
            update.setCoverUrl(existing.getCoverUrl());
            update.setImageCount(existing.getImageCount());
        } else {
            update.setCoverUrl(v.imageUrls.get(0));
            update.setImageCount(v.imageUrls.size());
        }

        productMapper.updateContent(update);

        if (!v.imageUrls.isEmpty()) {
            productImageMapper.deleteByProductId(productId);
            insertImages(productId, v.imageUrls);
        }
        log.info("商品编辑 uid={} pid={} price={}", sellerId, productId, v.price);
    }

    // ============================================================ 上下架/删除

    /**
     * 上架（API-P11）。{@code 已下架/已售出 → 在售}。
     *
     * <p>平台不再校验最低可售价：纯信息撮合模式下价格由买卖双方线下商定，平台不做门槛。
     */
    public ProductVO.StatusResult onShelf(Long sellerId, Long productId) {
        Product existing = requireOwnProduct(sellerId, productId);
        ProductEnums.Status status = existing.statusEnum();
        if (status != ProductEnums.Status.OFF_SHELF && status != ProductEnums.Status.SOLD) {
            throw new BizException(ErrorCode.PRODUCT_STATUS_ILLEGAL, "只有已下架或已售出的商品可以重新上架");
        }

        if (productMapper.casOnShelf(productId, sellerId) == 0) {
            // 走到这里说明并发下已被别的请求改过（例如同时删除）
            throw new BizException(ErrorCode.PRODUCT_STATUS_ILLEGAL, "商品状态已变化，请刷新");
        }
        return new ProductVO.StatusResult(ProductEnums.Status.ON_SALE.name(),
                ProductEnums.Status.ON_SALE.label());
    }

    public ProductVO.StatusResult offShelf(Long sellerId, Long productId) {
        Product existing = requireOwnProduct(sellerId, productId);
        if (existing.statusEnum() != ProductEnums.Status.ON_SALE) {
            throw new BizException(ErrorCode.PRODUCT_STATUS_ILLEGAL, "只有在售的商品可以下架");
        }
        if (productMapper.casOffShelf(productId, sellerId) == 0) {
            throw new BizException(ErrorCode.PRODUCT_STATUS_ILLEGAL, "商品状态已变化，请刷新");
        }
        return new ProductVO.StatusResult(ProductEnums.Status.OFF_SHELF.name(),
                ProductEnums.Status.OFF_SHELF.label());
    }

    /**
     * 标记已售出（API-P14）。{@code 在售/已下架 → 已售出}。
     *
     * <p>平台不感知真实成交，由卖家自行声明；标记后可随时重新上架。
     */
    public ProductVO.StatusResult markSold(Long sellerId, Long productId) {
        Product existing = requireOwnProduct(sellerId, productId);
        ProductEnums.Status status = existing.statusEnum();
        if (status != ProductEnums.Status.ON_SALE && status != ProductEnums.Status.OFF_SHELF) {
            throw new BizException(ErrorCode.PRODUCT_STATUS_ILLEGAL, "当前状态不能标记为已售出");
        }
        if (productMapper.casMarkSold(productId, sellerId) == 0) {
            throw new BizException(ErrorCode.PRODUCT_STATUS_ILLEGAL, "商品状态已变化，请刷新");
        }
        log.info("商品标记售出 uid={} pid={}", sellerId, productId);
        return new ProductVO.StatusResult(ProductEnums.Status.SOLD.name(),
                ProductEnums.Status.SOLD.label());
    }

    /** 删除（API-P12）：逻辑删除。除已删除外均可删除，卖家可随时收回自己的信息 */
    public void delete(Long sellerId, Long productId) {
        Product existing = requireOwnProduct(sellerId, productId);
        if (existing.statusEnum() == ProductEnums.Status.DELETED) {
            throw new BizException(ErrorCode.PRODUCT_DELETE_FORBIDDEN, "商品已删除");
        }
        if (productMapper.softDelete(productId, sellerId) == 0) {
            throw new BizException(ErrorCode.PRODUCT_STATUS_ILLEGAL, "商品状态已变化，请刷新");
        }
        log.info("商品删除 uid={} pid={}", sellerId, productId);
    }

    // ============================================================== 我的发布

    /**
     * 我的发布（API-P13）。
     *
     * <p>{@code actions} 由服务端算，前端不再判断状态机：
     * 在售「编辑/下架/标记售出/分享」、已下架「编辑/上架/删除」、
     * 已售出「重新上架/删除」、违规「删除」。
     */
    public ProductVO.MineResult mine(Long sellerId, String statusParam, String cursor, Integer limit) {
        int size = normalizeLimit(limit);
        Integer status = parseMineStatus(statusParam);

        Map<String, String> payload = cursorCodec.decode(cursor);
        LocalDateTime cursorTime = null;
        Long cursorId = null;
        if (!payload.isEmpty()) {
            cursorTime = parseCursorTime(payload.get("t"));
            cursorId = parseCursorLong(payload.get("i"));
        }

        List<ProductSummaryRow> rows = productMapper.selectMine(sellerId, status, cursorTime, cursorId, size + 1);

        boolean hasMore = rows.size() > size;
        List<ProductSummaryRow> page = hasMore ? rows.subList(0, size) : rows;

        List<ProductVO.MineItem> items = new ArrayList<>(page.size());
        for (ProductSummaryRow row : page) {
            ProductEnums.Status st = ProductEnums.Status.of(row.getStatus());
            items.add(new ProductVO.MineItem(
                    String.valueOf(row.getId()),
                    row.getTitle(),
                    row.getPrice(),
                    row.getCoverUrl(),
                    st.name(),
                    st.label(),
                    intOf(row.getViewCount()),
                    intOf(row.getFavoriteCount()),
                    actionsOf(st)));
        }

        String nextCursor = hasMore && !page.isEmpty() ? encodeMineCursor(page.get(page.size() - 1)) : null;

        return new ProductVO.MineResult(items, countsOf(sellerId), nextCursor, hasMore);
    }

    // ============================================================ 列表与搜索

    /**
     * 商品列表（API-P02 首页 / 分类页）。
     *
     * <p>未选校直接 {@code 1007}——首页的内容范围必须由学校决定，
     * 返回全库商品会让用户看到外地的东西。
     */
    public ProductVO.FeedResult feed(Integer tokenSchoolId, Long uid, Integer categoryId,
                                     String sortParam, String priceMin, String priceMax,
                                     String condLevels, String cursor, Integer limit) {
        int schoolId = requireSchoolId(tokenSchoolId);
        int size = normalizeLimit(limit);
        ProductEnums.Sort sort = ProductEnums.Sort.parse(sortParam);

        Query q = buildQuery(sort, priceMin, priceMax, condLevels, cursor, size);
        List<ProductSummaryRow> rows = productMapper.selectFeed(schoolId, categoryId,
                q.priceMin, q.priceMax, q.condLevels, null,
                sort == ProductEnums.Sort.PRICE_ASC, sort == ProductEnums.Sort.PRICE_DESC,
                q.cursorTime, q.cursorPrice, q.cursorId, size + 1);

        boolean hasMore = rows.size() > size;
        List<ProductSummaryRow> page = hasMore ? rows.subList(0, size) : rows;

        Set<Long> favorites = loadFavoritedIds(uid, page);
        List<ProductVO.ListItem> items = page.stream().map(r -> toListItem(r, favorites)).toList();

        String nextCursor = hasMore && !page.isEmpty()
                ? encodeFeedCursor(page.get(page.size() - 1), sort)
                : null;
        return new ProductVO.FeedResult(items, nextCursor, hasMore);
    }

    /**
     * 搜索（API-P03）。
     *
     * <p>{@code suggestWanted}：无结果时为 true，前端据此展示「发布求购」入口（FR-303）。
     * 「无结果」按**整个关键词**判定，即第一页就是空——翻到最后一页空不代表搜索无结果。
     */
    public ProductVO.SearchResult search(Integer tokenSchoolId, Long uid, String kw, Integer categoryId,
                                         String sortParam, String priceMin, String priceMax,
                                         String condLevels, String cursor, Integer limit) {
        int schoolId = requireSchoolId(tokenSchoolId);
        String keyword = normalizeKeyword(kw);
        int size = normalizeLimit(limit);
        ProductEnums.Sort sort = ProductEnums.Sort.parse(sortParam);

        Query q = buildQuery(sort, priceMin, priceMax, condLevels, cursor, size);
        String pattern = likePattern(keyword);

        List<ProductSummaryRow> rows = productMapper.selectFeed(schoolId, categoryId,
                q.priceMin, q.priceMax, q.condLevels, pattern,
                sort == ProductEnums.Sort.PRICE_ASC, sort == ProductEnums.Sort.PRICE_DESC,
                q.cursorTime, q.cursorPrice, q.cursorId, size + 1);

        boolean hasMore = rows.size() > size;
        List<ProductSummaryRow> page = hasMore ? rows.subList(0, size) : rows;

        Set<Long> favorites = loadFavoritedIds(uid, page);
        List<ProductVO.ListItem> items = page.stream().map(r -> toListItem(r, favorites)).toList();

        // total 必须和 selectFeed 用同一套筛选条件（价格区间/成色），否则「找到 N 件」虚高
        long totalCount = productMapper.countSearch(schoolId, categoryId,
                q.priceMin, q.priceMax, q.condLevels, pattern);
        // 转 int：全局把 Long.TYPE 序列化成字符串，total 必须是数字
        int total = totalCount > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) totalCount;
        String nextCursor = hasMore && !page.isEmpty()
                ? encodeFeedCursor(page.get(page.size() - 1), sort)
                : null;

        return new ProductVO.SearchResult(items, nextCursor, hasMore, keyword, total,
                items.isEmpty() && !hasMore);
    }

    // ================================================================ 详情

    /**
     * 商品详情（API-P04）。**免鉴权但可个性化**：带 token 才有 {@code isFavorite} 与
     * {@code crossSchool} 的意义。
     *
     * <p>浏览数是旁路异步：Redis 30 分钟内去重，命中才 +1，且**不阻塞响应**。
     * 未登录不计——匿名访问无法去重，直接计数会被爬虫刷到数字失真（已记入偏差表）。
     */
    public ProductVO.Detail detail(Long uid, Integer tokenSchoolId, Long productId) {
        ProductDetailRow row = productMapper.selectDetail(productId);
        if (row == null) {
            throw new BizException(ErrorCode.PRODUCT_NOT_FOUND);
        }
        ProductEnums.Status status = ProductEnums.Status.of(row.getStatus());
        if (status == ProductEnums.Status.DELETED || status == ProductEnums.Status.VIOLATED) {
            throw new BizException(ErrorCode.PRODUCT_NOT_FOUND);
        }

        boolean isOwner = uid != null && uid.equals(row.getSellerId());
        boolean isFavorite = uid != null && favoriteMapper.exists(uid, productId) > 0;

        List<ProductVO.ImageItem> images = productImageMapper.selectByProductId(productId).stream()
                .map(img -> new ProductVO.ImageItem(img.getUrl(), img.getThumbUrl(), img.getWidth(), img.getHeight()))
                .toList();

        ProductEnums.Cond cond = ProductEnums.Cond.of(row.getCondLevel());
        ProductEnums.Delivery delivery = ProductEnums.Delivery.of(row.getDeliveryType());

        recordView(productId, uid);

        return new ProductVO.Detail(
                String.valueOf(row.getId()),
                row.getTitle(),
                row.getDescription(),
                row.getPrice(),
                displayOrigPrice(row.getOrigPrice(), row.getPrice()),
                cond.name(),
                cond.label(),
                row.getCategoryId(),
                row.getCategoryName(),
                images,
                delivery.name(),
                delivery.label(),
                blankToNull(row.getMeetPlace()),
                status.name(),
                status.label(),
                intOf(row.getViewCount()),
                intOf(row.getFavoriteCount()),
                isFavorite,
                isOwner,
                new ProductVO.SchoolBrief(row.getSchoolId(), row.getSchoolName(), row.getSchoolShortName()),
                tokenSchoolId != null && !tokenSchoolId.equals(row.getSchoolId()),
                new ProductVO.SellerBrief(
                        String.valueOf(row.getSellerId()),
                        blankToNull(row.getSellerNickname()),
                        blankToNull(row.getSellerAvatar()),
                        row.getSellerSchoolName(),
                        row.getSellerJoinedAt() == null ? null : row.getSellerJoinedAt().toLocalDate(),
                        intOf(row.getSoldCount())),
                row.getCreateTime(),
                status.contactBlockedReason());
    }

    /**
     * 查看卖家联系方式（API-P05）。**唯一能拿到商品联系方式的接口**。
     *
     * <p>频控双维度（v1.9，2026-11-13）：全局每日总额 {@code mk.product.contact.daily.limit}（200）
     * + 单卖家每日 {@code mk.product.contact.per.seller.daily.limit}（100）——原来只按用户全局计数，
     * 看不同卖家共用同一个额度，看 N 个卖家第 N+1 次就被拦；按联系人拆开后正常互不干扰。
     * 计数在解密之前做——失败的请求也该计入配额，否则可以靠异常绕过额度。
     */
    public ProductVO.Contact contact(Long uid, Long productId) {
        Product header = productMapper.selectHeader(productId);
        if (header == null) {
            throw new BizException(ErrorCode.PRODUCT_NOT_FOUND);
        }
        if (header.getSellerId() != null && header.getSellerId().equals(uid)) {
            // 自己的商品不该消耗额度，也不该返回「不能查看自己」
            throw new BizException(ErrorCode.PRODUCT_OWN, "这是你自己发布的商品");
        }
        if (header.statusEnum() != ProductEnums.Status.ON_SALE) {
            throw new BizException(ErrorCode.PRODUCT_NOT_FOUND);
        }

        int dailyLimit = configService.getInt("mk.product.contact.daily.limit", 200);
        int perSellerLimit = configService.getInt("mk.product.contact.per.seller.daily.limit", 100);
        // 单卖家维度先查（超限直接拦，不消耗全局配额）：同一卖家每天最多 perSellerLimit 次
        if (!rateLimiter.tryAcquire(uid,
                RateLimiter.SCENE_PRODUCT_CONTACT + ":seller:" + header.getSellerId(), perSellerLimit)) {
            throw new BizException(ErrorCode.RATE_LIMITED,
                    "今日联系该卖家次数已用完（每天 " + perSellerLimit + " 次）");
        }
        // 全局维度：每日总额 dailyLimit 次
        if (!rateLimiter.tryAcquire(uid, RateLimiter.SCENE_PRODUCT_CONTACT, dailyLimit)) {
            throw new BizException(ErrorCode.RATE_LIMITED,
                    "今日查看联系方式次数已用完（每天 " + dailyLimit + " 次）");
        }

        Product full = productMapper.selectById(productId);
        String phone = null;
        if (full.getContactPhoneCipher() != null) {
            try {
                phone = contactCipher.decrypt(full.getContactPhoneCipher());
            } catch (IllegalStateException e) {
                // 密钥轮换导致解不开：不能把异常冒给用户，也不能返回空串当「没填」
                log.error("商品联系方式解密失败 pid={}", productId, e);
            }
        }
        return new ProductVO.Contact(phone,
                blankToNull(full.getContactWechat()),
                blankToNull(full.getContactQq()));
    }

    // ============================================================== 内部：校验

    /**
     * 校验并归一化请求。
     *
     * @param isCreate 发布时图片必填；编辑时 {@code images == null} 合法（表示不改）
     */
    private Validated validate(ProductRequest request, boolean isCreate, Long uid) {
        if (request == null) {
            throw BizException.paramInvalid("请求内容为空");
        }

        String title = trimToNull(request.title());
        if (title == null) {
            throw BizException.paramInvalid("请填写标题");
        }
        if (charCount(title) < 2 || charCount(title) > MAX_TITLE) {
            throw BizException.paramInvalid("标题需 2-" + MAX_TITLE + " 个字");
        }

        String description = trimToNull(request.description());
        if (description == null) {
            description = "";
        } else if (charCount(description) > MAX_DESCRIPTION) {
            throw BizException.paramInvalid("描述最多 " + MAX_DESCRIPTION + " 个字");
        }

        Integer categoryId = request.categoryId();
        if (categoryId == null) {
            categoryId = resolveDefaultItemCategoryId();
        } else if (categoryMapper.countActiveById(categoryId) == 0) {
            throw new BizException(ErrorCode.CATEGORY_NOT_FOUND);
        }

        ProductEnums.Cond cond = ProductEnums.Cond.parse(request.condLevel());
        if (cond == null) {
            cond = ProductEnums.Cond.LIKE_NEW;
        }

        BigDecimal price = parseMoney(request.price(), "售价");
        if (price == null) {
            price = BigDecimal.ZERO.setScale(2, RoundingMode.UNNECESSARY);
        }
        assertPriceValid(price);

        BigDecimal origPrice = parseMoney(request.origPrice(), "购入价");
        if (origPrice != null && origPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw BizException.paramInvalid("购入价需大于 0");
        }

        ProductEnums.Delivery delivery = ProductEnums.Delivery.parse(request.deliveryType());
        if (delivery == null) {
            delivery = ProductEnums.Delivery.MEET;
        }

        String meetPlace = trimToNull(request.meetPlace());
        if (meetPlace != null && charCount(meetPlace) > MAX_MEET_PLACE) {
            throw BizException.paramInvalid("约见地点最多 " + MAX_MEET_PLACE + " 个字");
        }

        List<String> imageUrls = normalizeImages(request.images(), isCreate);

        ContactRequest contact = request.contact() != null
                ? request.contact()
                : new ContactRequest(null, null, null);
        String phone = trimToNull(contact.phone());
        String wechat = trimToNull(contact.wechat());
        String qq = trimToNull(contact.qq());
        // v1.7 资料中心兜底：未填的项自动从用户资料补齐——
        // 手机号取已绑定号（密文解密，用户无需再填）；微信/QQ 取 ct_user 资料值；
        // 补齐后的微信/QQ 同步写回资料（下次发布自动带入）
        boolean contactDecryptFailed = false;
        if (uid != null) {
            com.campusmarket.app.module.system.user.User u = userMapper.selectById(uid);
            if (u != null) {
                if (phone == null && u.hasPhone() && u.getPhoneCipher() != null) {
                    // 与 contact() 同款兜底：密钥轮换/密文损坏时 decrypt 抛 IllegalStateException
                    // （不是 BizException），不捕获会被全局兜成 1006，让整个发布/编辑 500。
                    // 解不开就当「资料里没有手机号」，继续走后面「至少填一种联系方式」的分支。
                    try {
                        phone = contactCipher.decrypt(u.getPhoneCipher());
                    } catch (IllegalStateException e) {
                        // 标记「本次是解密失败而非用户没填手机号」：编辑时据此保留库里原密文，
                        // 否则会把已有密文覆盖成 NULL（改前是 500 数据不动，改后变成白丢数据）
                        contactDecryptFailed = true;
                        // 只记 uid，不打印密文原文或明文手机号
                        log.error("用户绑定手机号解密失败 uid={}", uid, e);
                    }
                }
                if (wechat == null) {
                    wechat = trimToNull(u.getWechat());
                }
                if (qq == null) {
                    qq = trimToNull(u.getQq());
                }
            }
        }
        if (phone == null && wechat == null && qq == null) {
            throw BizException.paramInvalid("请至少填写一种联系方式");
        }
        if (phone != null && !PHONE.matcher(phone).matches()) {
            throw BizException.paramInvalid("请填写正确的 11 位手机号");
        }
        if (wechat != null && charCount(wechat) > 64) {
            throw BizException.paramInvalid("微信号过长");
        }
        if (qq != null && !qq.matches("^\\d{5,12}$")) {
            throw BizException.paramInvalid("请填写正确的 QQ 号");
        }
        // 写回资料中心（null 项保持资料原值；有值项沉淀，跨商品复用）
        // 两项都为 null 时不能调用：updateContact 的动态 SQL 两个 <if> 全不成立，
        // MyBatis 的 <set> 不输出 SET，最终生成「UPDATE ct_user WHERE id=?」这种缺 SET
        // 的非法语句，MySQL 直接语法报错 → 接口 500（编辑时联系方式不回显、资料又只绑
        // 了手机号时必然命中）。与 UserService.updateProfile 判空口径保持一致。
        if (uid != null && (wechat != null || qq != null)) {
            userMapper.updateContact(uid, wechat, qq);
        }

        return new Validated(title, description, categoryId, cond, price, origPrice,
                delivery, meetPlace, imageUrls, phone, wechat, qq, contactDecryptFailed);
    }

    private Integer resolveDefaultItemCategoryId() {
        List<Category> active = categoryMapper.selectAllActive();
        if (active == null || active.isEmpty()) {
            throw new BizException(ErrorCode.CATEGORY_NOT_FOUND);
        }
        for (Category c : active) {
            if ("其他".equals(c.getName()) && !isSkillCategory(c.getName())) {
                return c.getId();
            }
        }
        for (Category c : active) {
            if (!isSkillCategory(c.getName())) {
                return c.getId();
            }
        }
        return active.get(0).getId();
    }

    private static boolean isSkillCategory(String name) {
        return name != null && SKILL_CATEGORY_PATTERN.matcher(name).find();
    }

    /** 图片 URL 归一化：去重、校验前缀、数量上下限；编辑时允许空数组表示「不改」 */
    private List<String> normalizeImages(List<String> raw, boolean isCreate) {
        if (raw == null) {
            if (isCreate) {
                throw new BizException(ErrorCode.PRODUCT_IMAGE_INVALID, "请上传 1-9 张图片");
            }
            return List.of();
        }
        if (raw.isEmpty()) {
            if (isCreate) {
                throw new BizException(ErrorCode.PRODUCT_IMAGE_INVALID, "请上传 1-9 张图片");
            }
            return List.of();
        }

        int maxImages = configService.getInt("mk.product.max.images", 9);
        List<String> cleaned = new ArrayList<>(raw.size());
        Set<String> seen = new HashSet<>();
        for (String url : raw) {
            String trimmed = trimToNull(url);
            if (trimmed == null) {
                continue;
            }
            if (!isUploadUrl(trimmed)) {
                throw BizException.paramInvalid("图片地址不合法，请重新上传");
            }
            if (seen.add(trimmed)) {
                cleaned.add(trimmed);
            }
        }
        if (cleaned.isEmpty()) {
            throw new BizException(ErrorCode.PRODUCT_IMAGE_INVALID, "请上传 1-" + maxImages + " 张图片");
        }
        if (cleaned.size() > maxImages) {
            throw new BizException(ErrorCode.PRODUCT_IMAGE_INVALID, "最多上传 " + maxImages + " 张图片");
        }
        return cleaned;
    }

    /** 必须来自本系统上传目录，且不含路径穿越 */
    private boolean isUploadUrl(String url) {
        return url.startsWith(UPLOAD_PREFIX) && !url.contains("..") && url.length() <= 255;
    }

    private static final BigDecimal NEGOTIABLE_PRICE = BigDecimal.ZERO;

    private static boolean isNegotiablePrice(BigDecimal price) {
        return price != null && price.compareTo(NEGOTIABLE_PRICE) == 0;
    }

    private void assertPriceValid(BigDecimal price) {
        if (price == null || (!isNegotiablePrice(price) && price.compareTo(NEGOTIABLE_PRICE) < 0)) {
            throw BizException.paramInvalid("售价不能小于 0");
        }
    }

    private void applyValidated(Product product, Validated v) {
        product.setTitle(v.title);
        product.setDescription(v.description);
        product.setCategoryId(v.categoryId);
        product.setCondLevel(v.cond.code());
        product.setPrice(v.price);
        product.setOrigPrice(v.origPrice);
        product.setDeliveryType(v.delivery.code());
        product.setMeetPlace(v.meetPlace == null ? "" : v.meetPlace);
        product.setContactPhoneCipher(contactCipher.encrypt(v.phone));
        product.setContactPhoneTail(ContactCipher.tailOf(v.phone));
        product.setContactWechat(v.wechat == null ? "" : v.wechat);
        product.setContactQq(v.qq == null ? "" : v.qq);
        // cover_url / image_count 不在这里设：编辑时 images 可能为空（表示不改），
        // 在这里设会把封面清空。由调用方在 create 与 update 里分别显式赋值。
    }

    private void insertImages(Long productId, List<String> urls) {
        if (urls.isEmpty()) {
            return;
        }
        List<ProductImage> images = new ArrayList<>(urls.size());
        for (int i = 0; i < urls.size(); i++) {
            ProductImage image = new ProductImage();
            image.setProductId(productId);
            image.setUrl(urls.get(i));
            image.setThumbUrl(thumbUrlOf(urls.get(i)));
            image.setSort(i);
            images.add(image);
        }
        productImageMapper.insertBatch(images);
    }

    /**
     * 由主图 URL 推缩略图 URL（{@code a1b2.jpg → a1b2_s.jpg}）。
     *
     * <p>依赖上传接口的命名约定。之所以不要求前端把 thumbUrl 也传上来：
     * 契约（§4.3 P09）里 {@code images} 就是 {@code string[]}，多传一个对象数组
     * 会打破已经对齐的 openapi 契约。约定写在 {@code UploadService} 里，两边同步改。
     */
    private static String thumbUrlOf(String url) {
        int dot = url.lastIndexOf('.');
        return dot < 0 ? url : url.substring(0, dot) + "_s" + url.substring(dot);
    }

    // ============================================================ 内部：查询辅助

    private int requireSchoolId(Integer tokenSchoolId) {
        if (tokenSchoolId == null || tokenSchoolId <= 0) {
            throw new BizException(ErrorCode.SCHOOL_NOT_SELECTED);
        }
        return tokenSchoolId;
    }

    /** v1.3 真用户门槛：发布商品必须已绑手机号（1108），与下单口径一致 */
    private void requirePhone(Long uid) {
        String phoneHash = userMapper.selectPhoneHash(uid);
        if (phoneHash == null || phoneHash.isBlank()) {
            throw new BizException(ErrorCode.PHONE_REQUIRED);
        }
    }

    private Product requireOwnProduct(Long sellerId, Long productId) {
        Product product = productMapper.selectHeader(productId);
        if (product == null) {
            throw new BizException(ErrorCode.PRODUCT_NOT_FOUND);
        }
        if (!Objects.equals(product.getSellerId(), sellerId)) {
            // 不区分「不存在」与「不是你的」会让接口变成枚举他人商品 id 的工具，
            // 但编辑/删除这类操作必须给出明确原因，否则用户以为按钮坏了
            throw new BizException(ErrorCode.FORBIDDEN, "只能管理自己发布的商品");
        }
        return product;
    }

    private Set<Long> loadFavoritedIds(Long uid, List<ProductSummaryRow> rows) {
        if (uid == null || rows.isEmpty()) {
            return Set.of();
        }
        List<Long> ids = rows.stream().map(ProductSummaryRow::getId).toList();
        return new HashSet<>(favoriteMapper.selectFavoritedIds(uid, ids));
    }

    /** 「我的发布」的 action 集合，前端只按字符串渲染按钮，不判断状态机 */
    private static List<String> actionsOf(ProductEnums.Status status) {
        return switch (status) {
            case ON_SALE -> List.of("EDIT", "OFF_SHELF", "MARK_SOLD", "SHARE");
            case OFF_SHELF -> List.of("EDIT", "ON_SHELF", "DELETE");
            case SOLD -> List.of("RELIST", "DELETE");
            case VIOLATED -> List.of("DELETE");
            case DELETED -> List.of();
        };
    }

    private ProductVO.ListItem toListItem(ProductSummaryRow row, Set<Long> favorites) {
        ProductEnums.Cond cond = ProductEnums.Cond.of(row.getCondLevel());
        return new ProductVO.ListItem(
                String.valueOf(row.getId()),
                row.getTitle(),
                row.getPrice(),
                displayOrigPrice(row.getOrigPrice(), row.getPrice()),
                row.getCoverUrl(),
                cond.name(),
                cond.label(),
                row.getSchoolId(),
                favorites.contains(row.getId()),
                row.getRankTime(),
                row.getCreateTime());
    }

    private static BigDecimal displayOrigPrice(BigDecimal orig, BigDecimal price) {
        if (orig == null || price == null || isNegotiablePrice(price)
                || price.compareTo(NEGOTIABLE_PRICE) < 0 || orig.compareTo(price) <= 0) {
            return null;
        }
        return orig;
    }

    private Map<String, Integer> countsOf(Long sellerId) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        // 三个键恒定存在：前端 tab 角标直接读，不用判空
        for (ProductEnums.Status s : List.of(ProductEnums.Status.ON_SALE, ProductEnums.Status.OFF_SHELF,
                ProductEnums.Status.SOLD)) {
            counts.put(s.name(), 0);
        }
        for (ProductMapper.ProductStatusCount row : productMapper.countMineByStatus(sellerId)) {
            ProductEnums.Status s = ProductEnums.Status.of(row.getStatus());
            if (counts.containsKey(s.name())) {
                counts.put(s.name(), intOf(row.getTotal() == null ? 0L : row.getTotal()));
            }
        }
        return counts;
    }

    private Integer parseMineStatus(String statusParam) {
        if (statusParam == null || statusParam.isBlank()) {
            return null;
        }
        try {
            ProductEnums.Status status = ProductEnums.Status.valueOf(statusParam.trim().toUpperCase());
            if (status == ProductEnums.Status.DELETED) {
                // 已删除在「我的发布」里永远不可见，按 DELETED 查只会返回空列表让前端困惑
                throw BizException.paramInvalid("该状态不支持查询");
            }
            return status.code();
        } catch (IllegalArgumentException e) {
            throw BizException.paramInvalid("状态取值不合法");
        }
    }

    private void recordView(Long productId, Long uid) {
        if (uid == null) {
            return;
        }
        try {
            Boolean first = redis.opsForValue()
                    .setIfAbsent("mk:pv:" + productId + ":" + uid, "1", VIEW_DEDUP_TTL);
            if (Boolean.TRUE.equals(first)) {
                bizExecutor.execute(() -> {
                    try {
                        productMapper.incrementView(productId);
                    } catch (RuntimeException e) {
                        log.warn("浏览数累加失败 pid={}", productId, e);
                    }
                });
            }
        } catch (RuntimeException e) {
            // Redis 不可用就放弃这次的 UV 统计：浏览数不重要，不能让它影响详情页打开
            log.warn("浏览数去重失败，跳过计数 pid={}", productId, e);
        }
    }

    // ============================================================ 内部：分页

    private int normalizeLimit(Integer limit) {
        if (limit == null || limit <= 0) {
            return DEFAULT_LIMIT;
        }
        return Math.min(limit, MAX_LIMIT);
    }

    private Query buildQuery(ProductEnums.Sort sort, String priceMin, String priceMax,
                             String condLevels, String cursor, int size) {
        BigDecimal min = parseMoney(priceMin, "最低价");
        BigDecimal max = parseMoney(priceMax, "最高价");
        if (min != null && max != null && min.compareTo(max) > 0) {
            throw BizException.paramInvalid("价格区间填写有误");
        }

        Map<String, String> payload = cursorCodec.decode(cursor);
        LocalDateTime cursorTime = null;
        BigDecimal cursorPrice = null;
        Long cursorId = null;
        if (!payload.isEmpty()) {
            cursorId = parseCursorLong(payload.get("i"));
            if (sort == ProductEnums.Sort.NEW) {
                cursorTime = parseCursorTime(payload.get("t"));
            } else {
                cursorPrice = parseCursorPrice(payload.get("t"));
            }
        }
        return new Query(min, max, parseCondLevels(condLevels), cursorTime, cursorPrice, cursorId);
    }

    private String encodeFeedCursor(ProductSummaryRow last, ProductEnums.Sort sort) {
        Map<String, String> payload = new LinkedHashMap<>();
        if (sort == ProductEnums.Sort.NEW) {
            payload.put("t", last.getRankTime() == null ? "" : last.getRankTime().format(CURSOR_TIME));
        } else {
            payload.put("t", last.getPrice() == null ? "0" : last.getPrice().toPlainString());
        }
        payload.put("i", String.valueOf(last.getId()));
        return cursorCodec.encode(payload);
    }

    private String encodeMineCursor(ProductSummaryRow last) {
        Map<String, String> payload = new LinkedHashMap<>();
        payload.put("t", last.getCreateTime() == null ? "" : last.getCreateTime().format(CURSOR_TIME));
        payload.put("i", String.valueOf(last.getId()));
        return cursorCodec.encode(payload);
    }

    private LocalDateTime parseCursorTime(String raw) {
        if (raw == null || raw.isBlank()) {
            throw BizException.paramInvalid("分页游标已失效，请刷新列表");
        }
        try {
            return LocalDateTime.parse(raw, CURSOR_TIME);
        } catch (RuntimeException e) {
            throw BizException.paramInvalid("分页游标已失效，请刷新列表");
        }
    }

    private Long parseCursorLong(String raw) {
        if (raw == null || raw.isBlank()) {
            throw BizException.paramInvalid("分页游标已失效，请刷新列表");
        }
        try {
            return Long.parseLong(raw);
        } catch (NumberFormatException e) {
            throw BizException.paramInvalid("分页游标已失效，请刷新列表");
        }
    }

    private BigDecimal parseCursorPrice(String raw) {
        if (raw == null || raw.isBlank()) {
            throw BizException.paramInvalid("分页游标已失效，请刷新列表");
        }
        try {
            return new BigDecimal(raw);
        } catch (NumberFormatException e) {
            throw BizException.paramInvalid("分页游标已失效，请刷新列表");
        }
    }

    private List<Integer> parseCondLevels(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        List<Integer> codes = new ArrayList<>();
        for (String part : raw.split(",")) {
            String trimmed = part.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            ProductEnums.Cond cond = ProductEnums.Cond.parse(trimmed);
            if (cond != null && !codes.contains(cond.code())) {
                codes.add(cond.code());
            }
        }
        return codes.isEmpty() ? null : codes;
    }

    private BigDecimal parseMoney(String raw, String field) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            BigDecimal value = new BigDecimal(raw.trim());
            if (value.scale() > 2) {
                throw BizException.paramInvalid(field + "最多两位小数");
            }
            return value.setScale(2, RoundingMode.UNNECESSARY);
        } catch (NumberFormatException | ArithmeticException e) {
            throw BizException.paramInvalid(field + "格式有误");
        }
    }

    /**
     * 搜索词归一化：去首尾空白、限长、过滤纯符号。
     *
     * <p>纯符号（{@code "..."}、{@code "***"}）当关键词会让 SQL 走全表扫描且必然无结果，
     * 与其返回空列表让前端展示「发布求购」，不如直接提示重新输入。
     */
    private String normalizeKeyword(String kw) {
        String trimmed = kw == null ? "" : kw.trim();
        if (trimmed.isEmpty()) {
            throw BizException.paramInvalid("请输入搜索关键词");
        }
        if (charCount(trimmed) > 50) {
            throw BizException.paramInvalid("搜索词最多 50 个字");
        }
        if (trimmed.replaceAll("[\\p{P}\\p{S}\\s]", "").isEmpty()) {
            throw BizException.paramInvalid("请输入有效的搜索词");
        }
        return trimmed;
    }

    /** LIKE 通配符转义：不转义的话用户搜 {@code %} 就是全表返回，搜 {@code _} 会命中一切单词 */
    private static String likePattern(String keyword) {
        String escaped = keyword
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }

    private static String trimToNull(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String blankToNull(String raw) {
        return raw == null || raw.isBlank() ? null : raw;
    }

    private static int intOf(Integer value) {
        return value == null ? 0 : value;
    }

    private static int intOf(Long value) {
        if (value == null) {
            return 0;
        }
        return value > Integer.MAX_VALUE ? Integer.MAX_VALUE : value.intValue();
    }

    /** 按码点计字，避免一个 emoji 被算成 2 个字导致「标题超长」 */
    private static int charCount(String text) {
        return text.codePointCount(0, text.length());
    }

    // ============================================================ 内部：数据结构

    /** 校验后的归一化结果，避免把 {@code ProductRequest} 的原始字符串一路传下去
     *
     *  @param contactDecryptFailed 资料里的绑定手机号解密失败（不是用户没填手机号）。
     *         编辑时必须据此保留库里原密文，否则会把已存密文覆盖成 NULL —— 见 {@link #update}
     */
    private record Validated(String title, String description, Integer categoryId,
                             ProductEnums.Cond cond, BigDecimal price, BigDecimal origPrice,
                             ProductEnums.Delivery delivery, String meetPlace, List<String> imageUrls,
                             String phone, String wechat, String qq, boolean contactDecryptFailed) {
    }

    private record Query(BigDecimal priceMin, BigDecimal priceMax, List<Integer> condLevels,
                         LocalDateTime cursorTime, BigDecimal cursorPrice, Long cursorId) {

        boolean isFirstPage() {
            return cursorId == null;
        }
    }

    // ============================================================ 请求体

    /**
     * 发布 / 编辑的请求体（API-P09 / P10 共用）。
     *
     * <p>注解只做「有没有传、长度上限」这类基础校验，业务规则（价格下限、分类是否启用）
     * 一律在 Service 里做——注解来自 Bean Validation，拿不到 {@code ConfigService}。
     * 两处都校验而不是只留一处：注解失败能给出字段级 {@code data.errors}，体验更好。
     */
    public record ProductRequest(
            @NotBlank(message = "请填写标题") @Size(max = MAX_TITLE, message = "标题过长") String title,
            @Size(max = MAX_DESCRIPTION, message = "描述过长") String description,
            Integer categoryId,
            String condLevel,
            String price,
            String origPrice,
            List<String> images,
            String deliveryType,
            String meetPlace,
            @Valid ContactRequest contact,
            Boolean aiGenerated) {
    }

    /** 联系方式。三项都为空会被拒；手机号填了就必须是 11 位 */
    public record ContactRequest(
            @Size(max = 20, message = "手机号过长") String phone,
            @Size(max = 64, message = "微信号过长") String wechat,
            @Size(max = 24, message = "QQ 号过长") String qq) {
    }
}
