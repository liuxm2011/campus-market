package com.campusmarket.app.module.ai;

/**
 * AI 域响应体（AI01、AI03）。
 */
public final class AiVO {

    private AiVO() {
    }

    public static final String DISCLAIMER = "AI 生成，请核对后发布";

    /**
     * @param source        AI / RULE（RULE=规则模板兜底）
     * @param fallbackReason 降级原因，仅 source=RULE 时非空
     */
    public record SuggestResult(String title, String description, Integer categoryId,
                                String categoryName, String source, String fallbackReason,
                                String disclaimer) {
    }

    /**
     * @param enabled false 时前端隐藏「AI 帮我写」入口
     */
    public record QuotaResult(boolean enabled, int remainToday, int dailyLimit) {
    }
}
