package com.campusmarket.app.module.market.product;

import com.campusmarket.app.module.system.config.ConfigService;
import com.campusmarket.app.web.cursor.CursorCodec;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * B1 回归：收藏列表游标的「域」必须是 {@code ct_favorite.id}，不能是 {@code ct_product.id}。
 *
 * <p>原来的缺陷：游标写 {@code last.getId()}（商品 id），SQL 却拿它和 {@code f.id} 比较。
 * 两个 id 空间完全不同 ⇒ 同一秒收藏多件时翻页会重复或整页丢项。
 *
 * <p>这里用 mock 的 {@link FavoriteMapper} 构造「{@code favoritedAt} 完全相同、{@code f.id}
 * 与 {@code p.id} 不同」的三行，跑通
 * <b>encode（下一面游标）→ decode（客户端回传）→ 传给 SQL 的 cursorId</b> 整条链路，
 * 断言进出都是收藏行 id。不连数据库。
 */
@DisplayName("收藏列表游标的 id 域")
class FavoriteCursorDomainTest {

    private static final String SECRET = "campus-market-unit-test-secret-0123456789abcdef";
    private static final Long UID = 9L;
    private static final int PAGE_SIZE = 2;
    private static final LocalDateTime SAME_SECOND = LocalDateTime.of(2026, 11, 20, 10, 0, 0);

    private final CursorCodec codec = new CursorCodec(SECRET, new ObjectMapper());

    private FavoriteMapper favoriteMapper;
    private FavoriteService service;

    @BeforeEach
    void setUp() {
        favoriteMapper = mock(FavoriteMapper.class);
        service = new FavoriteService(favoriteMapper, mock(ProductMapper.class),
                mock(ProductShareMapper.class), mock(ConfigService.class), codec);
    }

    /** 三行收藏：同一秒收藏，favoriteId 与商品 id 完全不同的两套 id 空间 */
    private static List<ProductSummaryRow> threeFavoritesInSameSecond() {
        return List.of(
                row(901L, 5001L), row(902L, 5002L), row(903L, 5003L));
    }

    private static ProductSummaryRow row(Long favoriteId, Long productId) {
        ProductSummaryRow row = new ProductSummaryRow();
        row.setFavoriteId(favoriteId);
        row.setId(productId);
        row.setFavoritedAt(SAME_SECOND);
        row.setTitle("二手自行车 " + productId);
        row.setPrice(new BigDecimal("120.00"));
        row.setPriceOnFavorite(new BigDecimal("150.00"));
        row.setCoverUrl("/mk/upload/x.jpg");
        row.setCondLevel(2);
        row.setStatus(0);
        return row;
    }

    @Test
    @DisplayName("下一面游标里的 i 是最后一条的收藏行 id（f.id），不是商品 id")
    void nextCursorCarriesFavoriteRowId() {
        when(favoriteMapper.selectMyFavorites(eq(UID), any(), any(), anyInt()))
                .thenReturn(threeFavoritesInSameSecond());

        ProductVO.FavoriteListResult result = service.myFavorites(UID, null, PAGE_SIZE);

        assertTrue(result.hasMore());
        Map<String, String> payload = codec.decode(result.nextCursor());
        assertEquals("902", payload.get("i"), "游标必须存第二行的 favoriteId=902，而不是它的商品 id 5002");
        assertEquals("2026-11-20 10:00:00", payload.get("t"));
    }

    @Test
    @DisplayName("前端回传游标后，SQL 拿到的 cursorId 就是 favoriteId（编码/解码两侧同域）")
    void decodedCursorIdIsFavoriteRowId() {
        when(favoriteMapper.selectMyFavorites(eq(UID), any(), any(), anyInt()))
                .thenReturn(threeFavoritesInSameSecond());

        String firstPageCursor = service.myFavorites(UID, null, PAGE_SIZE).nextCursor();
        service.myFavorites(UID, firstPageCursor, PAGE_SIZE);

        ArgumentCaptor<LocalDateTime> cursorTime = ArgumentCaptor.forClass(LocalDateTime.class);
        ArgumentCaptor<Long> cursorId = ArgumentCaptor.forClass(Long.class);
        verify(favoriteMapper, org.mockito.Mockito.times(2))
                .selectMyFavorites(eq(UID), cursorTime.capture(), cursorId.capture(), anyInt());

        List<Long> ids = cursorId.getAllValues();
        assertEquals(SAME_SECOND, cursorTime.getAllValues().get(1));
        assertEquals(902L, ids.get(1),
                "第二页的 WHERE 条件必须用收藏行 id 902 去比 f.id；用 5002 会跳到别的行");
    }

    @Test
    @DisplayName("返回给前端的 productId 仍是商品 id（不是 favoriteId），前端跳转不会跳错商品")
    void itemProductIdStaysProductId() {
        when(favoriteMapper.selectMyFavorites(eq(UID), any(), any(), anyInt()))
                .thenReturn(threeFavoritesInSameSecond());

        ProductVO.FavoriteListResult result = service.myFavorites(UID, null, PAGE_SIZE);

        assertEquals(2, result.list().size());
        assertEquals("5001", result.list().get(0).productId());
        assertEquals("5002", result.list().get(1).productId());
    }

    @Test
    @DisplayName("每页取 size+1 条判断 hasMore（与游标逻辑配合，不额外 COUNT）")
    void fetchOneExtraRowToDetectHasMore() {
        when(favoriteMapper.selectMyFavorites(eq(UID), any(), any(), anyInt()))
                .thenReturn(threeFavoritesInSameSecond());

        service.myFavorites(UID, null, PAGE_SIZE);

        ArgumentCaptor<Integer> fetch = ArgumentCaptor.forClass(Integer.class);
        verify(favoriteMapper).selectMyFavorites(eq(UID), any(), any(), fetch.capture());
        assertEquals(PAGE_SIZE + 1, fetch.getValue());
    }

    @Test
    @DisplayName("最后一页不返回游标")
    void lastPageHasNoCursor() {
        when(favoriteMapper.selectMyFavorites(eq(UID), any(), any(), anyInt()))
                .thenReturn(List.of(row(901L, 5001L), row(902L, 5002L)));

        ProductVO.FavoriteListResult result = service.myFavorites(UID, null, PAGE_SIZE);

        assertFalse(result.hasMore());
        assertEquals(null, result.nextCursor());
    }

    @Test
    @DisplayName("favoriteId 为 null 时静默回退到商品 id —— 已知残留风险（见测试报告）")
    void nullFavoriteIdSilentlyFallsBackToProductId() {
        ProductSummaryRow noFavoriteId = row(null, 5002L);
        when(favoriteMapper.selectMyFavorites(eq(UID), any(), any(), anyInt()))
                .thenReturn(List.of(row(901L, 5001L), noFavoriteId, row(903L, 5003L)));

        ProductVO.FavoriteListResult result = service.myFavorites(UID, null, PAGE_SIZE);

        // 这条断言不是在「验收正确行为」，而是把降级路径钉住：一旦 favorite_id 列丢了，
        // 症状就是游标里重新出现商品 id（5002），线上表现为翻页重复，且不会报错。
        assertEquals("5002", codec.decode(result.nextCursor()).get("i"));
    }

    @Test
    @DisplayName("收藏时间也参与游标比较：同一秒靠 id 兜底，跨秒靠时间")
    void cursorKeepsBothTimeAndId() {
        when(favoriteMapper.selectMyFavorites(anyLong(), any(), any(), anyInt()))
                .thenReturn(threeFavoritesInSameSecond());

        String cursor = service.myFavorites(UID, null, PAGE_SIZE).nextCursor();
        Map<String, String> payload = codec.decode(cursor);

        assertEquals(2, payload.size(), "游标只允许 t 与 i 两个键");
        assertTrue(payload.containsKey("t") && payload.containsKey("i"));
    }
}
