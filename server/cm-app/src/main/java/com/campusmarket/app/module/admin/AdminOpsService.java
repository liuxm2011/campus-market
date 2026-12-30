package com.campusmarket.app.module.admin;

import com.campusmarket.app.web.admin.AdminContext;
import com.campusmarket.common.api.ErrorCode;
import com.campusmarket.common.exception.BizException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 管理端业务操作：商品审核、求购管理、看板（AD12~AD17、AD29~AD31、AD34~AD35）。
 *
 * <p>纯信息撮合模式：平台不经手资金，订单/退款/结算/对账已整体下线。
 *
 * <p><b>数据范围</b>：{@link AdminContext#dataSchoolId()} 非 null（校级）时传给 Mapper 强制过滤；
 * null（全平台）不过滤。列表类口径只在 Mapper 的 {@code schoolId} 参数一处；
 * 详情等点操作在 Service 入口用 {@code requireInScope} 校验。
 *
 * <p><b>所有状态推进都是 CAS</b>（WHERE 带旧状态）：两个管理员同时操作同一商品/求购时
 * 只有一个生效，另一个影响 0 行按「状态已变化」处理。
 */
@Service
public class AdminOpsService {

    /** {@code ct_product.status}：0在售 1已下架 3已售出 4违规下架 5已删除 */
    private static final int PRODUCT_ON_SALE = 0;
    private static final int PRODUCT_OFF_SHELF = 1;
    private static final int PRODUCT_VIOLATED = 4;

    private final AdminOpsMapper opsMapper;
    private final AdminService adminService;

    public AdminOpsService(AdminOpsMapper opsMapper, AdminService adminService) {
        this.opsMapper = opsMapper;
        this.adminService = adminService;
    }

    // ---------------------------------------------------------------- 商品 AD12~AD17

    public Map<String, Object> products(AdminContext admin, Integer categoryId, Integer status,
                                        String kw, Long sellerId, int page, int pageSize) {
        int p = Math.max(1, page);
        int size = Math.min(Math.max(pageSize, 1), 100);
        int total = opsMapper.countProducts(admin.dataSchoolId(), categoryId, status, kw, sellerId);
        List<Map<String, Object>> rows = opsMapper.selectProducts(admin.dataSchoolId(), categoryId, status,
                kw, sellerId, size, (p - 1) * size);
        List<Map<String, Object>> items = normalizeMaps(rows);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", total);
        result.put("list", items);
        result.put("page", p);
        result.put("pageSize", size);
        return result;
    }

    public Map<String, Object> productDetail(AdminContext admin, Long id) {
        requireProductInScope(admin, id);
        Map<String, Object> detail = opsMapper.selectProductDetail(id);
        if (detail == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }
        detail.put("images", opsMapper.selectProductImages(id));
        return normalize(detail);
    }

    /** AD14 审核通过（抽检场景：已下架 → 在售） */
    public Map<String, Object> approveProduct(AdminContext admin, Long id, String ip, String ua) {
        requireProductInScope(admin, id);
        int affected = opsMapper.casProductStatus(id, PRODUCT_OFF_SHELF, PRODUCT_ON_SALE, "");
        requireAffected(affected);
        adminService.log(admin, "PRODUCT_APPROVE", "PRODUCT", id, null, Map.of("status", PRODUCT_ON_SALE), ip, ua);
        return Map.of("id", String.valueOf(id), "status", PRODUCT_ON_SALE);
    }

    /** AD15 驳回（reason 必填）：非已删除 → 违规下架 */
    public Map<String, Object> rejectProduct(AdminContext admin, Long id, String reason, String ip, String ua) {
        requireProductInScope(admin, id);
        Map<String, Object> detail = opsMapper.selectProductDetail(id);
        if (detail == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }
        int from = ((Number) detail.get("status")).intValue();
        if (from == 5) {
            throw new BizException(ErrorCode.FORBIDDEN, "已删除商品不可操作");
        }
        requireReason(reason);
        int affected = opsMapper.casProductStatus(id, from, PRODUCT_VIOLATED, reason);
        requireAffected(affected);
        adminService.log(admin, "PRODUCT_REJECT", "PRODUCT", id, Map.of("status", from),
                Map.of("status", PRODUCT_VIOLATED, "reason", reason), ip, ua);
        return Map.of("id", String.valueOf(id), "status", PRODUCT_VIOLATED);
    }

    /** AD16 强制下架（在售 → 已下架） */
    public Map<String, Object> offShelfProduct(AdminContext admin, Long id, String reason, String ip, String ua) {
        requireProductInScope(admin, id);
        requireReason(reason);
        int affected = opsMapper.casProductStatus(id, PRODUCT_ON_SALE, PRODUCT_OFF_SHELF, reason);
        requireAffected(affected);
        adminService.log(admin, "PRODUCT_OFF_SHELF", "PRODUCT", id, Map.of("status", PRODUCT_ON_SALE),
                Map.of("status", PRODUCT_OFF_SHELF, "reason", reason), ip, ua);
        return Map.of("id", String.valueOf(id), "status", PRODUCT_OFF_SHELF);
    }

    /** AD17 恢复上架（已下架/违规下架 → 在售） */
    public Map<String, Object> restoreProduct(AdminContext admin, Long id, String ip, String ua) {
        requireProductInScope(admin, id);
        int affected = opsMapper.casProductStatus(id, PRODUCT_OFF_SHELF, PRODUCT_ON_SALE, "");
        if (affected == 0) {
            affected = opsMapper.casProductStatus(id, PRODUCT_VIOLATED, PRODUCT_ON_SALE, "");
        }
        requireAffected(affected);
        adminService.log(admin, "PRODUCT_RESTORE", "PRODUCT", id, null, Map.of("status", PRODUCT_ON_SALE), ip, ua);
        return Map.of("id", String.valueOf(id), "status", PRODUCT_ON_SALE);
    }

    // ---------------------------------------------------------------- 求购 AD29~AD31

    public Map<String, Object> wanted(AdminContext admin, Integer status, String kw, int page, int pageSize) {
        int p = Math.max(1, page);
        int size = Math.min(Math.max(pageSize, 1), 100);
        int total = opsMapper.countWanted(admin.dataSchoolId(), status, kw);
        List<Map<String, Object>> rows = opsMapper.selectWanted(admin.dataSchoolId(), status, kw,
                size, (p - 1) * size);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", total);
        result.put("list", normalizeMaps(rows));
        result.put("page", p);
        result.put("pageSize", size);
        return result;
    }

    public Map<String, Object> wantedDetail(AdminContext admin, Long id) {
        requireWantedInScope(admin, id);
        Map<String, Object> detail = opsMapper.selectWantedDetail(id);
        if (detail == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }
        return normalize(detail);
    }

    public Map<String, Object> offShelfWanted(AdminContext admin, Long id, String reason, String ip, String ua) {
        requireWantedInScope(admin, id);
        requireReason(reason);
        int affected = opsMapper.casOffShelfWanted(id, reason);
        requireAffected(affected);
        adminService.log(admin, "WANTED_OFF_SHELF", "WANTED", id, null,
                Map.of("status", 4, "reason", reason), ip, ua);
        return Map.of("id", String.valueOf(id), "status", 4);
    }

    // ---------------------------------------------------------------- 看板 AD34/AD35

    /** AD34 工作台总览：核心指标 + 待办卡。校级管理员按学校过滤，null=全平台 */
    public Map<String, Object> dashboardOverview(AdminContext admin) {
        Integer schoolId = admin.dataSchoolId();
        LocalDateTime todayStart = LocalDate.now().atStartOfDay();
        LocalDateTime d7 = LocalDate.now().minusDays(6).atStartOfDay();
        LocalDateTime d30 = LocalDate.now().minusDays(29).atStartOfDay();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("today", metricsOf(schoolId, todayStart));
        result.put("d7", metricsOf(schoolId, d7));
        result.put("d30", metricsOf(schoolId, d30));
        result.put("onSaleProducts", opsMapper.countOnSaleProducts(schoolId));
        result.put("todo", Map.of(
                "pendingProducts", opsMapper.countPendingProducts(schoolId)));
        return result;
    }

    private Map<String, Object> metricsOf(Integer schoolId, LocalDateTime since) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("newProducts", opsMapper.countProductsSince(schoolId, since));
        m.put("newUsers", opsMapper.countNewUsersSince(schoolId, since));
        m.put("newWanted", opsMapper.countWantedSince(schoolId, since));
        m.put("messages", opsMapper.countMessagesSince(schoolId, since));
        return m;
    }

    /** AD35 趋势折线：商品/用户/求购按天。校级管理员按学校过滤，null=全平台 */
    public Map<String, Object> dashboardTrend(AdminContext admin, String metric, int rangeDays) {
        Integer schoolId = admin.dataSchoolId();
        int days = Math.min(Math.max(rangeDays, 1), 90);
        LocalDateTime since = LocalDate.now().minusDays(days - 1).atStartOfDay();
        List<Map<String, Object>> rows = switch (metric == null ? "" : metric) {
            case "user" -> opsMapper.userTrendSince(schoolId, since);
            case "wanted" -> opsMapper.wantedTrendSince(schoolId, since);
            // 默认 product
            default -> opsMapper.productTrendSince(schoolId, since);
        };
        List<Map<String, Object>> items = new ArrayList<>(rows.size());
        for (Map<String, Object> r : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("date", String.valueOf(r.get("d")));
            // cnt 是 SQL 聚合返回的 Long，直接 put 会以 JSON 数字下发；
            // 显式转 int 保证前后端契约稳定（避免某些序列化路径把 Long 写成字符串）
            m.put("count", ((Number) r.get("cnt")).intValue());
            items.add(m);
        }
        return Map.of("metric", metric, "days", days, "list", items);
    }

    // ---------------------------------------------------------------- 内部

    // -------- 数据范围校验（点操作；列表类过滤在 Mapper 的 schoolId 参数） --------

    /**
     * 商品点操作的数据范围校验：反查 {@code selectProductDetail} 的 {@code school_id}。
     *
     * <p>「不存在」按 1004、「不在你的范围」按 1008，与求购域 {@link #requireWantedInScope}
     * 的口径一致；超管（{@code dataSchoolId()=null}）全放行。
     * 注意：{@code selectProductDetail} 已经在调用方查过一遍时，这里是第二次查询——
     * 点操作低频，用一次多余的主键查询换「所有入口都强制过 scope」的简单性，值。
     */
    private void requireProductInScope(AdminContext admin, Long productId) {
        if (admin.isAllScope()) {
            return;
        }
        Map<String, Object> detail = opsMapper.selectProductDetail(productId);
        if (detail == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }
        Object schoolId = detail.get("school_id");
        if (schoolId != null && !admin.dataSchoolId().equals(((Number) schoolId).intValue())) {
            throw new BizException(ErrorCode.SCHOOL_MISMATCH, "该商品属于其他学校");
        }
    }

    /**
     * 求购点操作的数据范围校验：同 {@link #requireProductInScope}，反查 {@code selectWantedDetail}。
     *
     * <p>不存在按 1004、不等按 1008，与商品域同口径。
     */
    private void requireWantedInScope(AdminContext admin, Long wantedId) {
        if (admin.isAllScope()) {
            return;
        }
        Map<String, Object> detail = opsMapper.selectWantedDetail(wantedId);
        if (detail == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }
        Object schoolId = detail.get("school_id");
        if (schoolId != null && !admin.dataSchoolId().equals(((Number) schoolId).intValue())) {
            throw new BizException(ErrorCode.SCHOOL_MISMATCH, "该求购属于其他学校");
        }
    }

    private void requireAffected(int affected) {
        if (affected == 0) {
            throw new BizException(ErrorCode.FORBIDDEN, "状态已变化，请刷新后重试");
        }
    }

    private void requireReason(String reason) {
        if (reason == null || reason.isBlank()) {
            throw BizException.paramInvalid("reason 必填");
        }
    }

    private Map<String, Object> normalize(Map<String, Object> row) {
        Map<String, Object> out = new LinkedHashMap<>();
        row.forEach((k, v) -> {
            if (v instanceof BigDecimal || k.endsWith("_amount") || k.equals("budget_min") || k.equals("budget_max")) {
                out.put(k, v == null ? null : String.valueOf(v));
            } else if (v instanceof LocalDateTime dt) {
                out.put(k, dt.toString());
            } else if (k.equals("id") || k.equals("product_id")
                    || k.equals("user_id") || k.equals("seller_id") || k.equals("school_id")
                    || k.equals("category_id")) {
                out.put(k, v == null ? null : String.valueOf(v));
            } else {
                out.put(k, v);
            }
        });
        return out;
    }

    private List<Map<String, Object>> normalizeMaps(List<Map<String, Object>> rows) {
        List<Map<String, Object>> items = new ArrayList<>(rows.size());
        for (Map<String, Object> r : rows) {
            items.add(normalize(r));
        }
        return items;
    }
}
