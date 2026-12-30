package com.campusmarket.app.module.market.product;

import com.campusmarket.app.module.system.category.CategoryMapper;
import com.campusmarket.app.module.system.config.ConfigService;
import com.campusmarket.app.module.system.user.UserMapper;
import com.campusmarket.app.support.content.ContentGuard;
import com.campusmarket.app.support.crypto.ContactCipher;
import com.campusmarket.app.support.ratelimit.RateLimiter;
import com.campusmarket.app.web.cursor.CursorCodec;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * B2 回归：{@code countSearch} 的筛选条件与参数绑定必须和 {@code selectFeed} 逐条一致。
 *
 * <p>两个层次：
 * <ol>
 *   <li><b>静态比对 SQL 文本</b>：把注解里的真实 SQL 取出来，把「价格区间 / 成色 / 分类 / 关键词」
 *       五条条件片段逐条在两条 SQL 里找。少一条就 FAIL——这是「total 虚高」的唯一根因。</li>
 *   <li><b>#{占位符} 与 @Param 名字对齐</b>：多参数注解 SQL 最典型的错是���位符名与 @Param 名
 *       对不上（编译期不报错，运行时才抛 BindingException 或悄悄绑错）。这里做静态校验。</li>
 *   <li><b>Service 传参不错位</b>：{@code priceMin}/{@code priceMax} 都是 {@code BigDecimal}，
 *       写反了照样编译通过、SQL 也不报错，只会「查不到东西」。用两个不同的值做 ArgumentCaptor 比对。</li>
 * </ol>
 *
 * <p>不做的事：不连库。真正执行 SQL 需要 MySQL + Flyway，本仓库单测纪律是纯内存。
 */
@DisplayName("搜索结果 total 的筛选条件一致性")
class ProductSearchCountSqlTest {

    private static final Pattern PLACEHOLDER = Pattern.compile("#\\{\\s*(\\w+)[^}]*}");

    private static final Class<?>[] SELECT_FEED_PARAMS = {
            Integer.class, Integer.class, BigDecimal.class, BigDecimal.class, List.class, String.class,
            boolean.class, boolean.class, LocalDateTime.class, BigDecimal.class, Long.class, int.class};

    private static final Class<?>[] COUNT_SEARCH_PARAMS = {
            Integer.class, Integer.class, BigDecimal.class, BigDecimal.class, List.class, String.class};

    private static String rawSql(Class<?> mapper, String methodName, Class<?>... types) {
        try {
            Method method = mapper.getMethod(methodName, types);
            Select select = method.getAnnotation(Select.class);
            assertNotNull(select, methodName + " 上必须有 @Select");
            return String.join(" ", select.value());
        } catch (NoSuchMethodException e) {
            throw new AssertionError("找不到方法 " + methodName, e);
        }
    }

    /** 把换行/缩进折叠成单空格，才能做片段包含判断 */
    private static String normalize(String sql) {
        return sql.replaceAll("\\s+", " ").trim();
    }

    private static Set<String> paramNames(Class<?> mapper, String methodName, Class<?>... types) {
        try {
            Method method = mapper.getMethod(methodName, types);
            Set<String> names = new LinkedHashSet<>();
            for (Parameter p : method.getParameters()) {
                Param param = p.getAnnotation(Param.class);
                assertNotNull(param, methodName + " 的参数 " + p.getName() + " 必须带 @Param");
                names.add(param.value());
            }
            return names;
        } catch (NoSuchMethodException e) {
            throw new AssertionError("找不到方法 " + methodName, e);
        }
    }

    private static Set<String> placeholders(String sql) {
        Set<String> names = new HashSet<>();
        Matcher m = PLACEHOLDER.matcher(sql);
        while (m.find()) {
            names.add(m.group(1));
        }
        return names;
    }

    /** selectFeed 与 countSearch 都必须有的筛选条件片段（折叠空白后比对） */
    private static List<String> expectedWhereFragments() {
        return List.of(
                "AND p.status = 0",
                "AND p.category_id = #{categoryId}",
                "AND p.price &gt;= #{priceMin}",
                "AND p.price &lt;= #{priceMax}",
                "AND p.cond_level IN <foreach collection=\"condLevels\" item=\"lv\" open=\"(\" separator=\",\" "
                        + "close=\")\">#{lv}</foreach>",
                "AND (p.title LIKE #{kwPattern} OR c.name LIKE #{kwPattern})");
    }

    @Test
    @DisplayName("countSearch 逐条包含 selectFeed 的全部筛选条件（缺一条 total 就会虚高）")
    void countSearchHasEveryFilterOfSelectFeed() {
        String feed = normalize(rawSql(ProductMapper.class, "selectFeed", SELECT_FEED_PARAMS));
        String count = normalize(rawSql(ProductMapper.class, "countSearch", COUNT_SEARCH_PARAMS));

        for (String fragment : expectedWhereFragments()) {
            assertTrue(feed.contains(fragment), "selectFeed 缺少条件片段：" + fragment);
            assertTrue(count.contains(fragment), "countSearch 缺少条件片段（total 会虚高）：" + fragment);
        }
    }

    @Test
    @DisplayName("关键词条件两边写法完全相同（都是 %kw% 两侧通配，没有一侧写成 kw%）")
    void keywordConditionIsIdentical() {
        String feed = normalize(rawSql(ProductMapper.class, "selectFeed", SELECT_FEED_PARAMS));
        String count = normalize(rawSql(ProductMapper.class, "countSearch", COUNT_SEARCH_PARAMS));

        String fragment = "AND (p.title LIKE #{kwPattern} OR c.name LIKE #{kwPattern})";
        assertTrue(feed.contains(fragment));
        assertTrue(count.contains(fragment), "LIKE 条件必须与列表查询逐字相同");
        // 单侧通配会在 SQL 里写成 #{kwPattern} 之外的东西（如 CONCAT(#{kw}, '%')），等于换了语义
        assertFalse(count.contains("CONCAT"), "关键词不要改成 CONCAT 拼接，否则与 selectFeed 语义分叉");
    }

    @Test
    @DisplayName("比较符必须转义成 &gt; / &lt;（裸符号会让 <script> 解析失败）")
    void comparisonOperatorsAreEscaped() {
        String count = rawSql(ProductMapper.class, "countSearch", COUNT_SEARCH_PARAMS);

        assertTrue(count.contains("&gt;="), "价格下限必须写成 &gt;=");
        assertTrue(count.contains("&lt;="), "价格上限必须写成 &lt;=");
        assertFalse(count.contains(">="), "SQL 里不能出现裸 >=，XML 解析会失败");
        assertFalse(count.contains("<="), "SQL 里不能出现裸 <=");
    }

    @Test
    @DisplayName("countSearch 的占位符名都在 @Param 里，且每个 @Param 都被 SQL 真正用到")
    void placeholdersMatchParamAnnotations() {
        Set<String> params = paramNames(ProductMapper.class, "countSearch", COUNT_SEARCH_PARAMS);
        assertEquals(Set.of("schoolId", "categoryId", "priceMin", "priceMax", "condLevels", "kwPattern"), params,
                "参数名集合必须与 Service 调用时的筛选条件一一对应");

        String sql = rawSql(ProductMapper.class, "countSearch", COUNT_SEARCH_PARAMS);

        Set<String> used = placeholders(sql);
        Set<String> unknown = new HashSet<>(used);
        unknown.remove("lv"); // <foreach item="lv"> 是局部变量，不是 @Param
        assertTrue(params.containsAll(unknown),
                "SQL 引用了不存在的 @Param：" + unknown + "，@Param 集合=" + params);

        // 反过来：声明了却完全没引用，通常是漏了一个 <if>——正是本缺陷的形态
        for (String name : params) {
            boolean referenced = used.contains(name) || sql.contains("collection=\"" + name + "\"");
            assertTrue(referenced, "@Param(\"" + name + "\") 在 SQL 里没有被任何条件引用，对应的 <if> 可能漏了");
        }
    }

    @Test
    @DisplayName("Service 传给 countSearch 的价格区间/成色与传给 selectFeed 完全一致（防参数错位）")
    void servicePassesSameFiltersToBothQueries() {
        ProductMapper productMapper = mock(ProductMapper.class);
        ProductService service = newService(productMapper);

        when(productMapper.selectFeed(any(), any(), any(), any(), any(), any(),
                anyBoolean(), anyBoolean(), any(), any(), any(), anyInt())).thenReturn(List.of());
        when(productMapper.countSearch(any(), any(), any(), any(), any(), any())).thenReturn(0L);

        service.search(1, null, "自行车", 3, null, "10", "100", "LIKE_NEW,LIGHT_USED", null, 20);

        ArgumentCaptor<BigDecimal> feedMin = ArgumentCaptor.forClass(BigDecimal.class);
        ArgumentCaptor<BigDecimal> feedMax = ArgumentCaptor.forClass(BigDecimal.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Integer>> feedCond = ArgumentCaptor.forClass(List.class);
        ArgumentCaptor<String> feedKw = ArgumentCaptor.forClass(String.class);
        verify(productMapper).selectFeed(eq(1), eq(3), feedMin.capture(), feedMax.capture(), feedCond.capture(),
                feedKw.capture(), anyBoolean(), anyBoolean(), any(), any(), any(), anyInt());

        ArgumentCaptor<BigDecimal> countMin = ArgumentCaptor.forClass(BigDecimal.class);
        ArgumentCaptor<BigDecimal> countMax = ArgumentCaptor.forClass(BigDecimal.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Integer>> countCond = ArgumentCaptor.forClass(List.class);
        ArgumentCaptor<String> countKw = ArgumentCaptor.forClass(String.class);
        verify(productMapper).countSearch(eq(1), eq(3), countMin.capture(), countMax.capture(),
                countCond.capture(), countKw.capture());

        assertEquals(feedMin.getValue(), countMin.getValue());
        assertEquals(feedMax.getValue(), countMax.getValue());
        assertEquals(feedCond.getValue(), countCond.getValue());
        assertEquals(feedKw.getValue(), countKw.getValue());

        // 再做一次「方向」断言：min/max 都是 BigDecimal，写反了也能编译通过
        assertEquals(0, new BigDecimal("10").compareTo(countMin.getValue()), "countSearch 第 3 个参数必须是 priceMin");
        assertEquals(0, new BigDecimal("100").compareTo(countMax.getValue()), "countSearch 第 4 个参数必须是 priceMax");
        assertEquals(List.of(2, 3), countCond.getValue(), "成色码值必须是 LIKE_NEW(2)/LIGHT_USED(3)");
        assertEquals("%自行车%", countKw.getValue(), "关键词必须两侧通配");
    }

    @Test
    @DisplayName("不传价格/成色时两边都收到 null（countSearch 的 <if> 才不会把条件拼成恒假）")
    void nullFiltersStayNullOnBothSides() {
        ProductMapper productMapper = mock(ProductMapper.class);
        ProductService service = newService(productMapper);

        when(productMapper.selectFeed(any(), any(), any(), any(), any(), any(),
                anyBoolean(), anyBoolean(), any(), any(), any(), anyInt())).thenReturn(List.of());
        when(productMapper.countSearch(any(), any(), any(), any(), any(), any())).thenReturn(0L);

        service.search(1, null, "自行车", null, null, null, null, null, null, 20);

        ArgumentCaptor<BigDecimal> countMin = ArgumentCaptor.forClass(BigDecimal.class);
        ArgumentCaptor<BigDecimal> countMax = ArgumentCaptor.forClass(BigDecimal.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Integer>> countCond = ArgumentCaptor.forClass(List.class);
        verify(productMapper).countSearch(eq(1), eq(null), countMin.capture(), countMax.capture(),
                countCond.capture(), any());

        assertEquals(null, countMin.getValue());
        assertEquals(null, countMax.getValue());
        assertEquals(null, countCond.getValue(), "condLevels 为空必须是 null，否则 <if test=\"condLevels.size() > 0\"> 不成立但仍会传空列表");
    }

    private static ProductService newService(ProductMapper productMapper) {
        return new ProductService(productMapper,
                mock(ProductImageMapper.class),
                mock(FavoriteMapper.class),
                mock(CategoryMapper.class),
                mock(UserMapper.class),
                mock(ConfigService.class),
                mock(RateLimiter.class),
                mock(ContentGuard.class),
                mock(ContactCipher.class),
                new CursorCodec("campus-market-unit-test-secret-0123456789abcdef", new ObjectMapper()),
                mock(StringRedisTemplate.class),
                mock(Executor.class));
    }
}
