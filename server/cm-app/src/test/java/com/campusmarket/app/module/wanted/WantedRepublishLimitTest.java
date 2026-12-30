package com.campusmarket.app.module.wanted;

import com.campusmarket.app.module.system.category.CategoryMapper;
import com.campusmarket.app.module.system.config.ConfigService;
import com.campusmarket.app.module.system.user.UserMapper;
import com.campusmarket.app.support.content.ContentGuard;
import com.campusmarket.app.support.crypto.ContactCipher;
import com.campusmarket.app.support.ratelimit.RateLimiter;
import com.campusmarket.app.web.cursor.CursorCodec;
import com.campusmarket.common.api.ErrorCode;
import com.campusmarket.common.exception.BizException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * B3 回归：{@code republish()} 必须和 {@code publish()} 一样卡「同时有效上限」。
 *
 * <p>缺陷形态：{@code republish} 复制原单<b>新插一条 ACTIVE</b>，却漏了
 * {@code mk.wanted.max.active} 校验。原单是已解决/已关闭/已过期（{@code status != 0}），
 * 不计入 {@code countActive}，所以用户只要反复「解决 → 重发」就能突破上限刷屏。
 *
 * <p>本测试同时钉住三件事：
 * <ol>
 *   <li>校验在 {@code insert} <b>之前</b>（超限时一条都不写库）；</li>
 *   <li>配置键、默认值、{@code Math.max} 保护与 {@code publish()} <b>完全一致</b>
 *       ——直接断言两处抛出的 code 与文案逐字相同，避免将来改一边忘另一边；</li>
 *   <li>「重发自己的那条」不会被误伤：{@code republish} 不更新原单（verify 没有 UPDATE），
 *       原单保持非 ACTIVE，因此不会被 {@code countActive} 数进去。</li>
 * </ol>
 */
@DisplayName("求购重新发布的同时有效上限")
class WantedRepublishLimitTest {

    private static final Long UID = 9L;
    private static final Long WANTED_ID = 7L;
    private static final int MAX_ACTIVE = 5;

    private WantedMapper wantedMapper;
    private CategoryMapper categoryMapper;
    private UserMapper userMapper;
    private ConfigService configService;
    private ContactCipher contactCipher;
    private ContentGuard contentGuard;
    private RateLimiter rateLimiter;
    private ContactViewLogMapper contactViewLogMapper;
    private WantedService service;

    @BeforeEach
    void setUp() {
        wantedMapper = mock(WantedMapper.class);
        categoryMapper = mock(CategoryMapper.class);
        userMapper = mock(UserMapper.class);
        configService = mock(ConfigService.class);
        contactCipher = mock(ContactCipher.class);
        contentGuard = mock(ContentGuard.class);
        rateLimiter = mock(RateLimiter.class);
        contactViewLogMapper = mock(ContactViewLogMapper.class);
        service = new WantedService(wantedMapper, categoryMapper, userMapper, configService, contactCipher,
                contentGuard, rateLimiter, contactViewLogMapper,
                new CursorCodec("campus-market-unit-test-secret-0123456789abcdef", new ObjectMapper()));
    }

    private static Wanted wanted(int status) {
        Wanted wanted = new Wanted();
        wanted.setId(WANTED_ID);
        wanted.setUserId(UID);
        wanted.setSchoolId(1);
        wanted.setCategoryId(3);
        wanted.setTitle("求一本高数教材");
        wanted.setBudgetMin(new BigDecimal("20"));
        wanted.setBudgetMax(new BigDecimal("50"));
        wanted.setCondLevel(2);
        wanted.setDeliveryType(1);
        wanted.setDescription("有笔记也行");
        wanted.setContactPhoneCipher(new byte[]{1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13});
        wanted.setContactWechat("wx_me");
        wanted.setContactQq("");
        wanted.setStatus(status);
        wanted.setExpireTime(LocalDateTime.now().minusDays(1));
        return wanted;
    }

    private static WantedRequest.Publish validPublishRequest() {
        return new WantedRequest.Publish("求一本高数教材", "3", "20", "50", "LIKE_NEW", "PICKUP",
                "有笔记也行", "13800138000", "wx_me", "");
    }

    /** 把 publish() 走完前置校验所需的桩全部打上 */
    private void stubPublishHappyPath() {
        when(userMapper.selectPhoneHash(UID)).thenReturn("hash");
        when(categoryMapper.countActiveById(3)).thenReturn(1);
        when(configService.getInt("mk.wanted.max.active", MAX_ACTIVE)).thenReturn(MAX_ACTIVE);
    }

    @Test
    @DisplayName("已达上限时 republish 抛 1005，且一条都不写库（校验在 insert 之前）")
    void republishIsBlockedAtLimit() {
        when(wantedMapper.selectById(WANTED_ID)).thenReturn(wanted(WantedEnums.Status.RESOLVED.code()));
        when(configService.getInt("mk.wanted.max.active", MAX_ACTIVE)).thenReturn(MAX_ACTIVE);
        when(wantedMapper.countActive(UID)).thenReturn(MAX_ACTIVE);

        BizException e = assertThrows(BizException.class, () -> service.republish(WANTED_ID, UID));

        assertSame(ErrorCode.RATE_LIMITED, e.getErrorCode());
        assertEquals("同时有效的求购已达 " + MAX_ACTIVE + " 条上限", e.getMessage());
        verify(wantedMapper, never()).insert(any(Wanted.class));
    }

    @Test
    @DisplayName("republish 与 publish 的上限校验：同 ErrorCode、同文案、同配置键与默认值")
    void republishUsesIdenticalLimitCheckAsPublish() {
        stubPublishHappyPath();
        when(wantedMapper.countActive(UID)).thenReturn(MAX_ACTIVE);

        BizException fromPublish = assertThrows(BizException.class,
                () -> service.publish(UID, 1, validPublishRequest()));

        when(wantedMapper.selectById(WANTED_ID)).thenReturn(wanted(WantedEnums.Status.CLOSED.code()));
        BizException fromRepublish = assertThrows(BizException.class, () -> service.republish(WANTED_ID, UID));

        assertSame(fromPublish.getErrorCode(), fromRepublish.getErrorCode());
        assertEquals(fromPublish.getMessage(), fromRepublish.getMessage());
        // 两处都必须读同一个配置键、同一个默认值 5
        verify(configService, org.mockito.Mockito.atLeast(2)).getInt("mk.wanted.max.active", 5);
    }

    @Test
    @DisplayName("未达上限时 republish 新建一条 ACTIVE，原单不动（不会被 countActive 重复计入）")
    void republishInsertsNewActiveRowAndLeavesOriginalUntouched() {
        Wanted original = wanted(WantedEnums.Status.RESOLVED.code());
        when(wantedMapper.selectById(WANTED_ID)).thenReturn(original);
        when(configService.getInt("mk.wanted.max.active", MAX_ACTIVE)).thenReturn(MAX_ACTIVE);
        when(wantedMapper.countActive(UID)).thenReturn(MAX_ACTIVE - 1);
        when(configService.getInt("mk.wanted.expire.days", 15)).thenReturn(15);

        service.republish(WANTED_ID, UID);

        ArgumentCaptor<Wanted> inserted = ArgumentCaptor.forClass(Wanted.class);
        verify(wantedMapper).insert(inserted.capture());
        Wanted copy = inserted.getValue();

        assertEquals(WantedEnums.Status.ACTIVE.code(), copy.getStatus(), "重发出来必须是 ACTIVE(0)");
        assertEquals(UID, copy.getUserId());
        assertEquals(original.getTitle(), copy.getTitle());
        assertEquals(original.getCategoryId(), copy.getCategoryId());
        assertNotNull(copy.getContactPhoneCipher(), "联系方式密文应原样复制，不重新加密");

        // 原单状态不变 ⇒ 不会被 countActive(status=0 AND expire_time>NOW()) 数进去
        assertEquals(WantedEnums.Status.RESOLVED.code(), original.getStatus());
        verify(wantedMapper, never()).casResolve(any(), any(), any());
        verify(wantedMapper, never()).casClose(any(), any(), any());
    }

    @Test
    @DisplayName("重发后有效期按 mk.wanted.expire.days 重新计算（默认 15 天）")
    void republishResetsExpireTime() {
        when(wantedMapper.selectById(WANTED_ID)).thenReturn(wanted(WantedEnums.Status.EXPIRED.code()));
        when(configService.getInt("mk.wanted.max.active", MAX_ACTIVE)).thenReturn(MAX_ACTIVE);
        when(wantedMapper.countActive(UID)).thenReturn(0);
        when(configService.getInt("mk.wanted.expire.days", 15)).thenReturn(15);

        LocalDateTime before = LocalDateTime.now();
        service.republish(WANTED_ID, UID);

        ArgumentCaptor<Wanted> inserted = ArgumentCaptor.forClass(Wanted.class);
        verify(wantedMapper).insert(inserted.capture());
        LocalDateTime expireAt = inserted.getValue().getExpireTime();

        assertTrue(Duration.between(before, expireAt).toMinutes() >= 15 * 24 * 60 - 1,
                "有效期必须重新给满 15 天，而不是继承原单的过期时间");
    }

    @Test
    @DisplayName("上限配置被误配成 0/负数时按 1 兜底（与 publish 的 Math.max(1, ...) 一致）")
    void maxActiveFallsBackToOne() {
        when(wantedMapper.selectById(WANTED_ID)).thenReturn(wanted(WantedEnums.Status.CLOSED.code()));
        when(configService.getInt("mk.wanted.max.active", MAX_ACTIVE)).thenReturn(0);
        when(wantedMapper.countActive(UID)).thenReturn(1);

        BizException e = assertThrows(BizException.class, () -> service.republish(WANTED_ID, UID));

        assertEquals("同时有效的求购已达 1 条上限", e.getMessage());
    }

    @Test
    @DisplayName("ACTIVE 的原单不允许「重发」（避免绕过上限的一条捷径）")
    void activeOriginalCannotBeRepublished() {
        when(wantedMapper.selectById(WANTED_ID)).thenReturn(wanted(WantedEnums.Status.ACTIVE.code()));

        BizException e = assertThrows(BizException.class, () -> service.republish(WANTED_ID, UID));

        assertSame(ErrorCode.WANTED_STATUS_ILLEGAL, e.getErrorCode());
        verify(wantedMapper, never()).insert(any(Wanted.class));
        verify(wantedMapper, never()).countActive(any());
    }

    @Test
    @DisplayName("别人的求购不能重发（权限在计数之前就拦掉，不泄露上限状态）")
    void othersWantedCannotBeRepublished() {
        Wanted others = wanted(WantedEnums.Status.RESOLVED.code());
        others.setUserId(UID + 1);
        when(wantedMapper.selectById(WANTED_ID)).thenReturn(others);

        BizException e = assertThrows(BizException.class, () -> service.republish(WANTED_ID, UID));

        assertSame(ErrorCode.FORBIDDEN, e.getErrorCode());
        verify(wantedMapper, never()).countActive(any());
    }

    @Test
    @DisplayName("countActive 的 SQL 口径：status=0 AND expire_time > NOW()（过期的不占额度）")
    void countActiveSqlExcludesExpiredRows() throws Exception {
        org.apache.ibatis.annotations.Select select = WantedMapper.class
                .getMethod("countActive", Long.class)
                .getAnnotation(org.apache.ibatis.annotations.Select.class);

        assertNotNull(select);
        String sql = String.join(" ", select.value()).replaceAll("\\s+", " ");
        assertTrue(sql.contains("status = 0"), "只数 ACTIVE");
        assertTrue(sql.contains("expire_time > NOW()"), "过期的不占额度，否则额度会被永久占死");
        assertTrue(sql.contains("user_id = #{uid}"), "按发布人维度计数");
    }
}
