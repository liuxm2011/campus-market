package com.campusmarket.app.module.message;

import com.campusmarket.app.module.market.product.Product;
import com.campusmarket.app.module.market.product.ProductMapper;
import com.campusmarket.app.module.wanted.Wanted;
import com.campusmarket.app.module.wanted.WantedMapper;
import org.springframework.stereotype.Component;

/**
 * 消息跳转目标解析（{@code bizType} + {@code bizId} → 小程序 {@code targetPath}）。
 *
 * <p>这是全项目唯一决定「消息点哪里」的地方：小程序页面路径定稿后，只改这里，
 * 不要散落在各 Service 手拼路径。
 *
 * <p><b>失效目标返回 null</b>（FR-907）：反查业务对象，查不到（商品已删、求购不存在）
 * 就返回 null，前端只展示文案不跳转。反查走主键索引，代价可忽略。
 *
 * <h3>跳转参数约定</h3>
 * <ul>
 *   <li>{@code PRODUCT}/{@code WANTED}：{@code bizId} 即业务对象主键，直接用 id 拼参数；</li>
 *   <li>{@code PRODUCT_MESSAGE}（v1.5 私密留言）：拼 {@code bizId} 之外还带 {@code msg=消息id}，
 *       小程序商品详情页据此自动打开留言弹层并定位到该条留言（FR-907 同口径：失效目标返回 null）；</li>
 *   <li>{@code ORDER}/{@code REFUND}/{@code SETTLE}：纯信息撮合模式已下线交易域，
 *       历史消息仍要能看到文案，但不再跳转，统一返回 {@code null}。</li>
 * </ul>
 */
@Component
public class MessageTargetResolver {

    /** 小程序路径（与 {@code miniprogram/app.json} 注册路径逐字对齐，见 utils/routes.js）。 */
    private static final String PRODUCT_DETAIL = "/pages/product-detail/index";
    private static final String WANTED_DETAIL = "/pages/wanted-detail/index";

    private final ProductMapper productMapper;
    private final WantedMapper wantedMapper;

    public MessageTargetResolver(ProductMapper productMapper, WantedMapper wantedMapper) {
        this.productMapper = productMapper;
        this.wantedMapper = wantedMapper;
    }

    /**
     * 解析跳转路径；业务对象失效或交易类历史消息返回 null。
     *
     * @param msgId 消息 ID（v1.5：仅 PRODUCT_MESSAGE 拼进路径，用于详情页定位留言；其余类型忽略）
     */
    public String resolve(String bizType, Long bizId, Long msgId) {
        if (bizType == null || bizType.isBlank() || bizId == null || bizId <= 0) {
            return null;
        }
        return switch (bizType) {
            case "ORDER", "REFUND", "SETTLE" -> null;
            case "PRODUCT" -> productPath(bizId);
            case "PRODUCT_MESSAGE" -> productMessagePath(bizId, msgId);
            case "WANTED" -> wantedPath(bizId);
            default -> null;
        };
    }

    private String productPath(Long productId) {
        Product product = productMapper.selectById(productId);
        return product == null ? null : PRODUCT_DETAIL + "?id=" + productId;
    }

    /** 私密留言跳详情页并定位到该条留言（消息中心点击进入时自动打开弹层） */
    private String productMessagePath(Long productId, Long msgId) {
        Product product = productMapper.selectById(productId);
        if (product == null) {
            return null;
        }
        return msgId == null || msgId <= 0
                ? PRODUCT_DETAIL + "?id=" + productId
                : PRODUCT_DETAIL + "?id=" + productId + "&msg=" + msgId;
    }

    private String wantedPath(Long wantedId) {
        Wanted wanted = wantedMapper.selectById(wantedId);
        return wanted == null ? null : WANTED_DETAIL + "?id=" + wantedId;
    }
}
