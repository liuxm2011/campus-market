package com.campusmarket.app.module.wanted;

import com.campusmarket.app.module.market.product.ProductEnums;
import com.campusmarket.app.module.system.category.Category;
import com.campusmarket.app.module.system.category.CategoryMapper;
import com.campusmarket.app.module.system.config.ConfigService;
import com.campusmarket.app.module.system.user.User;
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
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("纯信息撮合 V1：求购极简发布与用户资料联系方式兜底")
class WantedPublishRelaxedTest {

    private static final Long UID = 12L;
    private static final byte[] PHONE_CIPHER = new byte[]{1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16};

    private WantedMapper wantedMapper;
    private CategoryMapper categoryMapper;
    private UserMapper userMapper;
    private ConfigService configService;
    private ContactCipher contactCipher;
    private WantedService service;

    @BeforeEach
    void setUp() {
        wantedMapper = mock(WantedMapper.class);
        categoryMapper = mock(CategoryMapper.class);
        userMapper = mock(UserMapper.class);
        configService = mock(ConfigService.class);
        contactCipher = mock(ContactCipher.class);

        when(userMapper.selectPhoneHash(UID)).thenReturn("phone_hash");
        when(configService.getInt("mk.wanted.max.active", 5)).thenReturn(5);
        when(configService.getInt("mk.wanted.expire.days", 15)).thenReturn(15);
        when(wantedMapper.countActive(UID)).thenReturn(0);

        Category books = new Category();
        books.setId(1);
        books.setName("教材图书");
        Category other = new Category();
        other.setId(9);
        other.setName("其他");
        when(categoryMapper.selectAllActive()).thenReturn(List.of(books, other));

        service = new WantedService(wantedMapper, categoryMapper, userMapper, configService, contactCipher,
                mock(ContentGuard.class), mock(RateLimiter.class), mock(ContactViewLogMapper.class),
                new CursorCodec("campus-market-unit-test-secret-0123456789abcdef", new ObjectMapper()));
    }

    @Test
    @DisplayName("仅填标题即可发布：默认其他分类、面议预算、面交，且从用户资料自动补齐手机号与微信")
    void minimalPublishUsesDefaultsAndProfileContact() {
        User profile = new User();
        profile.setId(UID);
        profile.setPhoneHash("phone_hash");
        profile.setPhoneCipher(PHONE_CIPHER);
        profile.setWechat("wx_profile");
        profile.setQq("");
        when(userMapper.selectById(UID)).thenReturn(profile);
        when(contactCipher.decrypt(PHONE_CIPHER)).thenReturn("13800138000");
        when(contactCipher.encrypt("13800138000")).thenReturn(PHONE_CIPHER);

        WantedRequest.Publish req = new WantedRequest.Publish(
                "求收一把吉他", null, null, null, null, null, null, null, null, null);

        service.publish(UID, 1, req);

        ArgumentCaptor<Wanted> captor = ArgumentCaptor.forClass(Wanted.class);
        verify(wantedMapper).insert(captor.capture());
        Wanted saved = captor.getValue();

        assertEquals(9, saved.getCategoryId());
        assertNull(saved.getBudgetMin());
        assertNull(saved.getBudgetMax());
        assertEquals(ProductEnums.Delivery.MEET.code(), saved.getDeliveryType());
        assertArrayEquals(PHONE_CIPHER, saved.getContactPhoneCipher());
        assertEquals("8000", saved.getContactPhoneTail());
        assertEquals("wx_profile", saved.getContactWechat());
        assertEquals("", saved.getContactQq());
        verify(userMapper).updateContact(UID, "wx_profile", null);
    }

    @Test
    @DisplayName("仅填 budgetMin 时自动将 budgetMax 置为 budgetMin；max < min 时拒单")
    void budgetMinOnlyMirrorsToMaxAndRejectsInvertedRange() {
        User profile = new User();
        profile.setId(UID);
        profile.setWechat("wx_ok");
        when(userMapper.selectById(UID)).thenReturn(profile);

        WantedRequest.Publish minOnly = new WantedRequest.Publish(
                "求购二手台灯", null, "25", "", null, null, "", null, null, null);
        service.publish(UID, 1, minOnly);

        ArgumentCaptor<Wanted> captor = ArgumentCaptor.forClass(Wanted.class);
        verify(wantedMapper).insert(captor.capture());
        assertEquals(0, new BigDecimal("25.00").compareTo(captor.getValue().getBudgetMin()));
        assertEquals(0, new BigDecimal("25.00").compareTo(captor.getValue().getBudgetMax()));

        WantedRequest.Publish inverted = new WantedRequest.Publish(
                "求购二手台灯", null, "80", "50", null, null, "", null, null, null);
        BizException ex = assertThrows(BizException.class, () -> service.publish(UID, 1, inverted));
        assertSame(ErrorCode.WANTED_BUDGET_INVALID, ex.getErrorCode());
    }

    @Test
    @DisplayName("绑定手机号解密失败时安全降级：无其它方式报 1001，有微信可正常发布")
    void phoneDecryptFailureDegradesCleanly() {
        User profile = new User();
        profile.setId(UID);
        profile.setPhoneHash("phone_hash");
        profile.setPhoneCipher(PHONE_CIPHER);
        when(userMapper.selectById(UID)).thenReturn(profile);
        when(contactCipher.decrypt(PHONE_CIPHER)).thenThrow(new IllegalStateException("decrypt fail"));

        WantedRequest.Publish noContact = new WantedRequest.Publish(
                "求购二手自行车", null, null, null, null, null, null, null, null, null);
        BizException ex = assertThrows(BizException.class, () -> service.publish(UID, 1, noContact));
        assertSame(ErrorCode.PARAM_INVALID, ex.getErrorCode());
        verify(wantedMapper, never()).insert(any());

        profile.setWechat("wx_fallback");
        service.publish(UID, 1, noContact);

        ArgumentCaptor<Wanted> captor = ArgumentCaptor.forClass(Wanted.class);
        verify(wantedMapper).insert(captor.capture());
        assertNull(captor.getValue().getContactPhoneCipher());
        assertEquals("wx_fallback", captor.getValue().getContactWechat());
    }
}
