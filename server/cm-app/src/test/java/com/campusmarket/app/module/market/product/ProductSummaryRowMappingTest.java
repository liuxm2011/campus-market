package com.campusmarket.app.module.market.product;

import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.reflection.MetaObject;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * B1 回归：{@code f.id AS favorite_id} 能否真的落到 {@code ProductSummaryRow.favoriteId}。
 *
 * <p>本测试<b>不连数据库</b>，分两层验证：
 * <ol>
 *   <li><b>列名 → 属性名的自动映射</b>：直接调用 MyBatis {@code DefaultResultSetHandler}
 *       自动映射时用的同一个 API（{@code MetaObject.findProperty(column, useCamelCaseMapping)}），
 *       而不是自己写一遍下划线转驼峰——自己写就只是在测试里复制实现，学不到任何东西。</li>
 *   <li><b>SQL 文本</b>：从 {@code @Select} 注解里取出真实 SQL，确认 {@code f.id AS favorite_id}
 *       确实在 SELECT 列表里、排序键与游标谓词都作用在 {@code f.id} 上（而不是 {@code p.id}）。</li>
 * </ol>
 *
 * <p><b>为什么还要断言 application.yml</b>：自动映射依赖
 * {@code mybatis.configuration.map-underscore-to-camel-case: true}。这条配置一旦被删，
 * {@code favorite_id} 会被静默丢弃（MyBatis 自动映射找不到属性时只是不映射，不报错），
 * 游标就退回商品 id，翻页又开始重复/丢项。这里把两者绑在一起钉死。
 */
@DisplayName("收藏行 favorite_id → favoriteId 映射")
class ProductSummaryRowMappingTest {

    /**
     * 与 {@code DefaultResultSetHandler#createAutomaticMappings} 同一条判定路径：
     * 列名先经 {@code MetaObject.findProperty(column, useCamelCaseMapping)} 换算成属性名。
     */
    private static String autoMappedProperty(Object row, String column, boolean camelCase) {
        Configuration configuration = new Configuration();
        configuration.setMapUnderscoreToCamelCase(camelCase);
        MetaObject metaObject = configuration.newMetaObject(row);
        return metaObject.findProperty(column, configuration.isMapUnderscoreToCamelCase());
    }

    private static String sqlOf(Class<?> mapper, String methodName, Class<?>... parameterTypes) {
        try {
            Method method = mapper.getMethod(methodName, parameterTypes);
            Select select = method.getAnnotation(Select.class);
            assertNotNull(select, methodName + " 上必须有 @Select");
            return String.join(" ", select.value());
        } catch (NoSuchMethodException e) {
            throw new AssertionError("找不到方法 " + methodName, e);
        }
    }

    private static String readClasspathText(String resource) {
        try (InputStream in = ProductSummaryRowMappingTest.class.getResourceAsStream(resource)) {
            assertNotNull(in, "classpath 上找不到 " + resource);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (java.io.IOException e) {
            throw new AssertionError("读取 " + resource + " 失败", e);
        }
    }

    @Test
    @DisplayName("字段存在、类型为 Long、getter/setter 可用（新类是新增字段，不破坏原有 12 个字段）")
    void favoriteIdFieldIsPresentAndWired() throws Exception {
        Field field = ProductSummaryRow.class.getDeclaredField("favoriteId");
        assertEquals(Long.class, field.getType());

        ProductSummaryRow row = new ProductSummaryRow();
        row.setFavoriteId(902L);
        assertEquals(902L, row.getFavoriteId());

        // 原有字段没被这次改动影响：商品 id 与收藏 id 是两个独立属性
        row.setId(5002L);
        assertEquals(5002L, row.getId());
        assertNotEquals(row.getId(), row.getFavoriteId(), "商品 id 与收藏行 id 绝不能是同一个值");
    }

    @Test
    @DisplayName("开启下划线转驼峰时 favorite_id 映射到 favoriteId")
    void favoriteIdIsAutoMapped() {
        assertEquals("favoriteId", autoMappedProperty(new ProductSummaryRow(), "favorite_id", true));
    }

    @Test
    @DisplayName("关闭下划线转驼峰时 favorite_id 映射不上（说明 yml 那条配置是必需的，不是可选的）")
    void withoutCamelCaseConfigTheColumnIsDropped() {
        assertNull(autoMappedProperty(new ProductSummaryRow(), "favorite_id", false),
                "没有 map-underscore-to-camel-case 时 MyBatis 会静默丢掉这一列，游标就退回商品 id");
    }

    @Test
    @DisplayName("p.id 仍然映射到 id（前端跳转用的商品 id 不受影响）")
    void productIdStillMapsToId() {
        assertEquals("id", autoMappedProperty(new ProductSummaryRow(), "id", true));
    }

    @Test
    @DisplayName("application.yml 里 map-underscore-to-camel-case 必须是 true")
    void ymlEnablesCamelCaseMapping() {
        String yml = readClasspathText("/application.yml");
        assertTrue(yml.contains("map-underscore-to-camel-case: true"),
                "mybatis.configuration.map-underscore-to-camel-case 必须为 true，否则 favorite_id 映射不上");
        assertTrue(yml.contains("mybatis:"), "该配置必须挂在 mybatis: 下才会被 MybatisProperties 绑定");
    }

    @Test
    @DisplayName("全体字段都能从下划线列名映射到（新增字段没破坏原有 13 个字段）")
    void everyFieldMapsFromSnakeCaseColumn() {
        for (Field field : ProductSummaryRow.class.getDeclaredFields()) {
            String column = field.getName().replaceAll("([a-z0-9])([A-Z])", "$1_$2").toLowerCase();
            assertEquals(field.getName(), autoMappedProperty(new ProductSummaryRow(), column, true),
                    "列名 " + column + " 映射不到字段 " + field.getName());
        }
    }

    @Test
    @DisplayName("收藏列表 SQL 真的 SELECT 了 f.id AS favorite_id")
    void selectMyFavoritesSelectsFavoriteId() {
        String sql = sqlOf(FavoriteMapper.class, "selectMyFavorites",
                Long.class, java.time.LocalDateTime.class, Long.class, int.class);

        assertTrue(sql.contains("f.id AS favorite_id"),
                "SELECT 列表必须带 f.id AS favorite_id，否则 favoriteId 恒为 null、游标退回商品 id");
        // 商品 id 仍然以裸 p.id 输出（映射到 id）
        assertTrue(sql.contains("SELECT p.id"), "商品 id 仍必须是裸 p.id，供前端跳转");
    }

    @Test
    @DisplayName("收藏列表的排序键与游标谓词都作用在 f.id 上（与游标存 favoriteId 同域）")
    void cursorPredicateComparesFavoriteRowId() {
        String sql = sqlOf(FavoriteMapper.class, "selectMyFavorites",
                Long.class, java.time.LocalDateTime.class, Long.class, int.class);

        assertTrue(sql.replaceAll("\\s+", " ").contains("ORDER BY f.create_time DESC, f.id DESC"),
                "排序键变了游标就不成立");
        assertTrue(sql.contains("#{cursorId} &gt; f.id"),
                "翻页条件必须比较 f.id；若比较 p.id 就是原来的域错配");
        assertTrue(sql.contains("f.create_time AS favorited_at"), "游标时间必须来自 f.create_time");
    }

    @Test
    @DisplayName("其他列表 SQL 不含 favorite_id 列（新增列只服务收藏列表，不污染信息流）")
    void otherFeedsDoNotSelectFavoriteId() {
        String feed = sqlOf(ProductMapper.class, "selectFeed",
                Integer.class, Integer.class, java.math.BigDecimal.class, java.math.BigDecimal.class,
                java.util.List.class, String.class, boolean.class, boolean.class,
                java.time.LocalDateTime.class, java.math.BigDecimal.class, Long.class, int.class);
        assertTrue(!feed.contains("favorite_id"), "selectFeed 不该出现 favorite_id");
    }
}
