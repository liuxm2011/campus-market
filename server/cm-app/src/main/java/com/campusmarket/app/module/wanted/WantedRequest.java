package com.campusmarket.app.module.wanted;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 求购请求体。
 *
 * <p>{@code budgetMin}/{@code budgetMax} 用 {@code String} 收、Service 转 {@code BigDecimal}：
 * 两者均为空表示面议；填写时校验 ≥0.10 且 max ≥ min。
 */
public final class WantedRequest {

    private WantedRequest() {
    }

    /**
     * W03 发布求购。
     *
     * <p>除标题外其余字段均有合理默认值或从用户资料自动补齐。
     */
    public record Publish(@NotBlank(message = "请填写标题") @Size(min = 2, max = 40, message = "标题需 2-40 字")
                          String title,
                          String categoryId,
                          String budgetMin,
                          String budgetMax,
                          String condLevel,
                          String deliveryType,
                          @Size(max = 200, message = "补充说明不能超过 200 字") String description,
                          String phone,
                          String wechat,
                          String qq) {
    }

    /** W06 关闭求购 */
    public record Close(@Size(max = 100, message = "原因不能超过 100 字") String reason) {
    }
}
