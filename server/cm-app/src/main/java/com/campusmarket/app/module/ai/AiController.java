package com.campusmarket.app.module.ai;

import com.campusmarket.app.web.auth.AuthPrincipal;
import com.campusmarket.app.web.auth.CurrentUser;
import com.campusmarket.common.api.ErrorCode;
import com.campusmarket.common.api.Result;
import com.campusmarket.common.exception.BizException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "AI 发布助手", description = "图生闲置建议、一句话求购解析、额度")
@RestController
@RequestMapping("/ai")
public class AiController {

    private final AiService aiService;

    public AiController(AiService aiService) {
        this.aiService = aiService;
    }

    public record SuggestBody(@NotBlank String imageUrl, Integer categoryId,
                              String titleDraft, String categoryName,
                              String condLevel, String deliveryType, String meetPlace) {
    }

    public record WantedParseBody(@NotBlank @Size(max = 200) String text, String kind) {
    }

    @Operation(summary = "AI01 图生结构化闲置建议", description = "失败/超时降级规则模板，任何情况不阻断发布")
    @PostMapping("/publish-suggest")
    public Result<AiVO.SuggestResult> suggest(@CurrentUser AuthPrincipal principal,
                                              @Valid @RequestBody SuggestBody body) {
        if (principal.schoolId() == null) {
            throw new BizException(ErrorCode.SCHOOL_NOT_SELECTED);
        }
        return Result.ok(aiService.publishSuggest(principal.uid(), body.imageUrl(),
                body.categoryId(), body.categoryName(), body.titleDraft(),
                body.condLevel(), body.deliveryType(), body.meetPlace()));
    }

    @Operation(summary = "AI02 一句话求购/互助结构化解析", description = "失败/超时降级规则提取，任何情况不阻断发布")
    @PostMapping("/wanted-parse")
    public Result<AiVO.WantedParseResult> parseWanted(@CurrentUser AuthPrincipal principal,
                                                      @Valid @RequestBody WantedParseBody body) {
        if (principal.schoolId() == null) {
            throw new BizException(ErrorCode.SCHOOL_NOT_SELECTED);
        }
        return Result.ok(aiService.parseWanted(principal.uid(), body.text(), body.kind()));
    }

    @Operation(summary = "AI03 额度", description = "enabled=false 时前端隐藏入口")
    @GetMapping("/quota")
    public Result<AiVO.QuotaResult> quota(@CurrentUser AuthPrincipal principal) {
        return Result.ok(aiService.quota(principal.uid()));
    }
}
