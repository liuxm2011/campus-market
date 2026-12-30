package com.campusmarket.app.module.message;

import com.campusmarket.app.module.market.product.Product;
import com.campusmarket.app.module.market.product.ProductEnums;
import com.campusmarket.app.module.market.product.ProductMapper;
import com.campusmarket.app.module.system.user.User;
import com.campusmarket.app.module.system.user.UserMapper;
import com.campusmarket.app.support.content.ContentGuard;
import com.campusmarket.app.support.ratelimit.RateLimiter;
import com.campusmarket.common.api.ErrorCode;
import com.campusmarket.common.exception.BizException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 私密留言（v1.5，v1.6 按买家分组会话）：买家在商品详情页给卖家留言，仅双方可见。
 *
 * <p><b>形态</b>：不建会话表、不建会话页。复用 {@code ct_message} 表，
 * 新增 {@code from_user_id} 支持用户对用户；同一商品下的往来用
 * {@code biz_type=PRODUCT_MESSAGE + biz_id=商品ID} 聚合（见
 * {@link MessageMapper#selectSessions} / {@link MessageMapper#selectProductThread}）。
 * v1.6 起按「对端」拆会话：卖家看到多个买家各一会话，买家看到与卖家的单会话。
 *
 * <p><b>数据边界</b>：线程查询强制「只含我与对端」的行，第三方永远看不到别人的留言；
 * 发送方只能是买家（卖家本人发自己商品回 {@code 2003}）。
 *
 * <p><b>限流</b>：按「商品 × 用户」日限 {@value #DAILY_LIMIT} 条，scene 拼商品 ID，
 * 防同一用户对同一商品刷屏；Redis 故障时 {@link RateLimiter} 放行（降级不阻断主流程）。
 *
 * <p><b>机审</b>：留言内容过 {@link ContentGuard}，命中回 {@code 1009}，
 * 违规留言不落库。
 */
@Service
public class ProductMessageService {

    private static final Logger log = LoggerFactory.getLogger(ProductMessageService.class);

    /** 单个商品每日留言上限（限流场景 {@code product-message:{productId}}） */
    public static final int DAILY_LIMIT = 5;

    /** 留言内容长度约束（trim 后） */
    private static final int CONTENT_MIN = 2;
    private static final int CONTENT_MAX = 200;

    private final MessageMapper messageMapper;
    private final ProductMapper productMapper;
    private final ContentGuard contentGuard;
    private final RateLimiter rateLimiter;
    private final UserMapper userMapper;

    public ProductMessageService(MessageMapper messageMapper,
                                 ProductMapper productMapper,
                                 ContentGuard contentGuard,
                                 RateLimiter rateLimiter,
                                 UserMapper userMapper) {
        this.messageMapper = messageMapper;
        this.productMapper = productMapper;
        this.contentGuard = contentGuard;
        this.rateLimiter = rateLimiter;
        this.userMapper = userMapper;
    }

    // ---------------------------------------------------------------- 会话列表（v1.6，打开弹层时加载）

    /**
     * 某商品下按对端分组的会话列表（时间倒序）。商品不存在或已删除回 {@code 2001}。
     *
     * @param focusMsgId 消息中心跳入定位：反查该消息所属会话的对端；null 或非本人消息时 focusPeerId=null
     */
    public MessageVO.SessionList sessions(Long uid, Long productId, String focusMsgId) {
        Product product = requireExists(productId);
        if (product.statusEnum() == ProductEnums.Status.DELETED) {
            throw new BizException(ErrorCode.PRODUCT_NOT_FOUND);
        }
        List<SessionRow> rows = messageMapper.selectSessions(MessageMapper.BIZ_PRODUCT_MESSAGE, productId, uid);
        // 批量取对端昵称/头像（会话数少，一次 IN 查询足够）
        Map<Long, User> userMap = rows.isEmpty() ? Map.of()
                : userMapper.selectBriefByIds(rows.stream().map(SessionRow::getPeerId).toList())
                        .stream().collect(Collectors.toMap(User::getId, u -> u));
        List<MessageVO.Session> list = rows.stream()
                .map(r -> {
                    User u = userMap.get(r.getPeerId());
                    return new MessageVO.Session(
                            r.getPeerId(),
                            u != null && u.getNickname() != null ? u.getNickname() : "",
                            u != null && u.getAvatar() != null ? u.getAvatar() : "",
                            r.getLastContent() == null ? "" : r.getLastContent(),
                            r.getLastTime(),
                            r.getUnread());
                })
                .toList();
        return new MessageVO.SessionList(list, resolveFocusPeer(uid, productId, focusMsgId));
    }

    // ---------------------------------------------------------------- 线程（进入会话时加载）

    /**
     * 与「会话对端」的双方留言线程（时间正序）。商品不存在或已删除回 {@code 2001}。
     *
     * @param peerId  对端用户 ID（买家=卖家；卖家=选中买家）
     * @param afterId 增量拉取：只返回 id 大于它的新消息（v1.9 实时轮询用）；null=全量
     * @param unread  该会话内我对端未读条数（我发出的不计；增量时为增量区间内的未读）
     */
    public MessageVO.ProductThread thread(Long uid, Long productId, Long peerId, Long afterId) {
        Product product = requireExists(productId);
        if (product.statusEnum() == ProductEnums.Status.DELETED) {
            throw new BizException(ErrorCode.PRODUCT_NOT_FOUND);
        }
        if (peerId == null || peerId.equals(uid)) {
            // 防自会话；无对端时返回空线程
            return new MessageVO.ProductThread(List.of(), 0);
        }
        List<MessageRow> rows = messageMapper.selectProductThread(MessageMapper.BIZ_PRODUCT_MESSAGE, productId, uid, peerId, afterId);
        List<MessageVO.ProductItem> items = new ArrayList<>(rows.size());
        int unread = 0;
        for (MessageRow row : rows) {
            boolean mine = uid.equals(row.getFromUserId());
            boolean isRead = row.getIsRead() != null && row.getIsRead() == 1;
            if (!mine && !isRead) {
                unread++;
            }
            items.add(new MessageVO.ProductItem(
                    String.valueOf(row.getId()),
                    row.getFromUserId(),
                    row.getContent() == null ? "" : row.getContent(),
                    mine,
                    isRead,
                    row.getCreateTime()));
        }
        return new MessageVO.ProductThread(items, unread);
    }

    // ---------------------------------------------------------------- 发送（买家 → 卖家）

    /**
     * 买家给卖家发留言。入库方向：{@code user_id=卖家}（收件人）、{@code from_user_id=买家}（发件人）。
     */
    public MessageVO.ProductItem send(Long uid, Long productId, String content) {
        Product product = requireOnSale(productId);
        if (product.getSellerId().equals(uid)) {
            throw new BizException(ErrorCode.PRODUCT_OWN);
        }
        String text = validateContent(content);
        acquireQuota(uid, productId);
        int ok = messageMapper.insertFromUser(
                product.getSellerId(), MessageMapper.TYPE_TRADE, "你的商品收到新留言", text,
                MessageMapper.BIZ_PRODUCT_MESSAGE, productId, uid);
        if (ok != 1) {
            // 插入失败属于异常场景，走通用兜底
            throw new RuntimeException("insertFromUser failed, sellerId=" + product.getSellerId());
        }
        return new MessageVO.ProductItem(null, uid, text, true, true, null);
    }

    // ---------------------------------------------------------------- 回复（卖家 → 买家）

    /**
     * 卖家回复买家留言。只允许「接收方」回复：消息的 {@code user_id=卖家} 且 {@code from_user_id=买家}。
     */
    public MessageVO.ProductItem reply(Long uid, Long messageId, String content) {
        // 双向确认参与方：我是接收方，且发起方不是平台
        if (messageMapper.selectOwnedId(messageId, uid) == null) {
            throw new BizException(ErrorCode.MESSAGE_NOT_FOUND);
        }
        MessageRow row = messageMapper.selectRowById(messageId);
        if (row == null || row.getFromUserId() == null || row.getFromUserId() <= 0) {
            throw new BizException(ErrorCode.MESSAGE_NOT_FOUND, "系统消息不可回复");
        }
        String text = validateContent(content);
        acquireQuota(uid, row.getBizId());
        int ok = messageMapper.insertFromUser(
                row.getFromUserId(), MessageMapper.TYPE_TRADE, "对方回复了你的留言", text,
                MessageMapper.BIZ_PRODUCT_MESSAGE, row.getBizId(), uid);
        if (ok != 1) {
            throw new RuntimeException("insertFromUser failed, replyTo=" + messageId);
        }
        return new MessageVO.ProductItem(null, uid, text, true, true, null);
    }

    // ---------------------------------------------------------------- 内部

    /**
     * focusMsg 反查会话对端：消息须属于本商品且涉及我，才返回对端；否则 null。
     * 我发出 → 对端是收件人；我收到 → 对端是发件人（系统消息 from_user_id=0 除外）。
     */
    private Long resolveFocusPeer(Long uid, Long productId, String focusMsgId) {
        if (focusMsgId == null || focusMsgId.isBlank()) {
            return null;
        }
        long msgId;
        try {
            msgId = Long.parseLong(focusMsgId);
        } catch (NumberFormatException e) {
            return null;
        }
        PeerRefRow row = messageMapper.selectPeerRef(msgId);
        if (row == null
                || !MessageMapper.BIZ_PRODUCT_MESSAGE.equals(row.getBizType())
                || !productId.equals(row.getBizId())) {
            return null;
        }
        if (uid.equals(row.getFromUserId())) {
            return row.getUserId();
        }
        if (uid.equals(row.getUserId())) {
            return row.getFromUserId() != null && row.getFromUserId() > 0 ? row.getFromUserId() : null;
        }
        return null;
    }

    private Product requireExists(Long productId) {
        Product product = productMapper.selectById(productId);
        if (product == null) {
            throw new BizException(ErrorCode.PRODUCT_NOT_FOUND);
        }
        return product;
    }

    /** 留言只对「在售」商品开放：已下架/已售出/违规/已删除一律拒绝 */
    private Product requireOnSale(Long productId) {
        Product product = requireExists(productId);
        if (product.statusEnum() != ProductEnums.Status.ON_SALE) {
            throw new BizException(ErrorCode.PRODUCT_NOT_FOUND, "商品已下架，无法留言");
        }
        return product;
    }

    private String validateContent(String content) {
        if (content == null || content.isBlank()) {
            throw BizException.paramInvalid("留言内容不能为空");
        }
        String text = content.trim();
        if (text.length() < CONTENT_MIN || text.length() > CONTENT_MAX) {
            throw BizException.paramInvalid("留言内容 2-200 字");
        }
        contentGuard.assertClean(text);
        return text;
    }

    /** 按「商品 × 用户」限流；超限回 {@code 1005}，Redis 故障自动放行 */
    private void acquireQuota(Long uid, Long productId) {
        if (!rateLimiter.tryAcquire(uid, RateLimiter.SCENE_PRODUCT_MESSAGE + ":" + productId, DAILY_LIMIT)) {
            throw new BizException(ErrorCode.RATE_LIMITED, "今日留言已满 " + DAILY_LIMIT + " 条");
        }
    }
}
