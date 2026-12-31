package com.campusmarket.app.module.ai;

public final class AiVO {

    private AiVO() {
    }

    public static final String DISCLAIMER = "AI 生成，请核对后发布";

    public record SuggestResult(
            String title, String description,
            Integer categoryId, String categoryName,
            String condLevel,
            Integer priceMin, Integer priceMax,
            String riskLevel, String riskReason,
            boolean recognized,
            String source, String fallbackReason, String disclaimer
    ) {
    }

    public record WantedParseResult(
            String title, String description,
            Integer categoryId, String categoryName,
            String budgetMin, String budgetMax,
            String condLevel, String suggestedKind,
            String riskLevel, String riskReason,
            String source, String fallbackReason
    ) {
    }

    /**
     * @param enabled false 时前端隐藏 AI 辅助入口
     */
    public record QuotaResult(boolean enabled, int remainToday, int dailyLimit) {
    }
}
