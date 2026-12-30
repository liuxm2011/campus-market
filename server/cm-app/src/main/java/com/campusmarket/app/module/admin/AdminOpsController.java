package com.campusmarket.app.module.admin;

import com.campusmarket.app.web.admin.AdminContext;
import com.campusmarket.app.web.admin.AdminContextResolver;
import com.campusmarket.app.web.admin.AdminOnly;
import com.campusmarket.app.web.admin.RequirePerm;
import com.campusmarket.common.api.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 管理端业务操作：商品审核、求购、看板（AD12~AD17、AD29~AD31、AD34~AD35）。
 */
@Tag(name = "管理端-业务", description = "商品审核、求购管理、看板")
@RestController
@RequestMapping("/admin")
public class AdminOpsController {

    private final AdminOpsService opsService;

    public AdminOpsController(AdminOpsService opsService) {
        this.opsService = opsService;
    }

    // ---------------------------------------------------------------- 商品 AD12~AD17

    @AdminOnly
    @RequirePerm("product:*")
    @Operation(summary = "AD12 商品列表", description = "schoolId/categoryId/status/kw/sellerId 筛选")
    @GetMapping("/products")
    public Result<Map<String, Object>> products(@AdminContextResolver AdminContext admin,
                                                @RequestParam(value = "categoryId", required = false) Integer categoryId,
                                                @RequestParam(value = "status", required = false) Integer status,
                                                @RequestParam(value = "kw", required = false) String kw,
                                                @RequestParam(value = "sellerId", required = false) Long sellerId,
                                                @RequestParam(value = "page", defaultValue = "1") int page,
                                                @RequestParam(value = "pageSize", defaultValue = "20") int pageSize) {
        return Result.ok(opsService.products(admin, categoryId, status, kw, sellerId, page, pageSize));
    }

    @AdminOnly
    @RequirePerm("product:view")
    @Operation(summary = "AD13 商品详情")
    @GetMapping("/products/{id}")
    public Result<Map<String, Object>> productDetail(@AdminContextResolver AdminContext admin,
                                                     @PathVariable Long id) {
        return Result.ok(opsService.productDetail(admin, id));
    }

    public record ReasonBody(String reason) {
    }

    @AdminOnly
    @RequirePerm("product:approve")
    @Operation(summary = "AD14 审核通过", description = "抽检场景：已下架 → 在售")
    @PostMapping("/products/{id}/approve")
    public Result<Map<String, Object>> approve(@AdminContextResolver AdminContext admin,
                                               @PathVariable Long id, HttpServletRequest request) {
        return Result.ok(opsService.approveProduct(admin, id, ip(request), ua(request)));
    }

    @AdminOnly
    @RequirePerm("product:approve")
    @Operation(summary = "AD15 驳回", description = "reason 必填 → 违规下架")
    @PostMapping("/products/{id}/reject")
    public Result<Map<String, Object>> reject(@AdminContextResolver AdminContext admin,
                                              @PathVariable Long id,
                                              @jakarta.validation.Valid @RequestBody ReasonBody body,
                                              HttpServletRequest request) {
        return Result.ok(opsService.rejectProduct(admin, id, body.reason(), ip(request), ua(request)));
    }

    @AdminOnly
    @RequirePerm("product:approve")
    @Operation(summary = "AD16 强制下架", description = "在售 → 已下架，reason 必填")
    @PostMapping("/products/{id}/off-shelf")
    public Result<Map<String, Object>> offShelf(@AdminContextResolver AdminContext admin,
                                                @PathVariable Long id,
                                                @jakarta.validation.Valid @RequestBody ReasonBody body,
                                                HttpServletRequest request) {
        return Result.ok(opsService.offShelfProduct(admin, id, body.reason(), ip(request), ua(request)));
    }

    @AdminOnly
    @RequirePerm("product:approve")
    @Operation(summary = "AD17 恢复上架")
    @PostMapping("/products/{id}/restore")
    public Result<Map<String, Object>> restore(@AdminContextResolver AdminContext admin,
                                               @PathVariable Long id, HttpServletRequest request) {
        return Result.ok(opsService.restoreProduct(admin, id, ip(request), ua(request)));
    }

    // ---------------------------------------------------------------- 求购 AD29~AD31

    @AdminOnly
    @RequirePerm("wanted:*")
    @Operation(summary = "AD29 求购列表")
    @GetMapping("/wanted")
    public Result<Map<String, Object>> wanted(@AdminContextResolver AdminContext admin,
                                              @RequestParam(value = "status", required = false) Integer status,
                                              @RequestParam(value = "kw", required = false) String kw,
                                              @RequestParam(value = "page", defaultValue = "1") int page,
                                              @RequestParam(value = "pageSize", defaultValue = "20") int pageSize) {
        return Result.ok(opsService.wanted(admin, status, kw, page, pageSize));
    }

    @AdminOnly
    @RequirePerm("wanted:*")
    @Operation(summary = "AD30 求购详情")
    @GetMapping("/wanted/{id}")
    public Result<Map<String, Object>> wantedDetail(@AdminContextResolver AdminContext admin,
                                                    @PathVariable Long id) {
        return Result.ok(opsService.wantedDetail(admin, id));
    }

    @AdminOnly
    @RequirePerm("wanted:*")
    @Operation(summary = "AD31 求购强制下架", description = "reason 必填 → 违规下架")
    @PostMapping("/wanted/{id}/off-shelf")
    public Result<Map<String, Object>> offShelfWanted(@AdminContextResolver AdminContext admin,
                                                      @PathVariable Long id,
                                                      @jakarta.validation.Valid @RequestBody ReasonBody body,
                                                      HttpServletRequest request) {
        return Result.ok(opsService.offShelfWanted(admin, id, body.reason(), ip(request), ua(request)));
    }

    // ---------------------------------------------------------------- 看板 AD34/AD35

    @AdminOnly
    @RequirePerm("dashboard:view")
    @Operation(summary = "AD34 工作台总览", description = "今日/7日/30日核心指标 + 待办卡")
    @GetMapping("/dashboard/overview")
    public Result<Map<String, Object>> overview(@AdminContextResolver AdminContext admin) {
        return Result.ok(opsService.dashboardOverview(admin));
    }

    @AdminOnly
    @RequirePerm("dashboard:view")
    @Operation(summary = "AD35 趋势折线", description = "metric=product/user/wanted，range=天数（≤90）")
    @GetMapping("/dashboard/trend")
    public Result<Map<String, Object>> trend(@AdminContextResolver AdminContext admin,
                                             @RequestParam(value = "metric", defaultValue = "product") String metric,
                                             @RequestParam(value = "range", defaultValue = "7") int range) {
        return Result.ok(opsService.dashboardTrend(admin, metric, range));
    }

    private static String ip(HttpServletRequest request) {
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return realIp.trim();
        }
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            int comma = xff.indexOf(',');
            return comma > 0 ? xff.substring(0, comma).trim() : xff.trim();
        }
        return request.getRemoteAddr();
    }

    private static String ua(HttpServletRequest request) {
        String ua = request.getHeader("User-Agent");
        return ua == null ? "" : (ua.length() > 255 ? ua.substring(0, 255) : ua);
    }
}
