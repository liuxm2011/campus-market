package com.campusmarket.app.module.market.product;

import com.campusmarket.app.module.market.product.ProductService.ContactRequest;
import com.campusmarket.app.module.market.product.ProductService.ProductRequest;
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
import org.springframework.data.redis.core.StringRedisTemplate;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.Executor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("商品发布：售价允许 0（面议），拒绝负数")
class ProductNegotiablePriceTest {

    private static final Long UID = 15L;
    private static final Integer SCHOOL_ID = 688;

    private ProductMapper productMapper;
    private ProductService service;

    @BeforeEach
    void setUp() {
        productMapper = mock(ProductMapper.class);
        CategoryMapper categoryMapper = mock(CategoryMapper.class);
        UserMapper userMapper = mock(UserMapper.class);
        ConfigService configService = mock(ConfigService.class);

        when(userMapper.selectPhoneHash(UID)).thenReturn("hash");
        User u = new User();
        u.setId(UID);
        u.setWechat("wx_test");
        when(userMapper.selectById(UID)).thenReturn(u);
        when(categoryMapper.countActiveById(3)).thenReturn(1);
        when(configService.getInt(any(String.class), anyInt())).thenReturn(9);

        RateLimiter rateLimiter = mock(RateLimiter.class);
        when(rateLimiter.tryAcquire(anyLong(), anyString(), anyInt())).thenReturn(true);

        service = new ProductService(productMapper, mock(ProductImageMapper.class),
                mock(FavoriteMapper.class), categoryMapper, userMapper, configService,
                rateLimiter, mock(ContentGuard.class), mock(ContactCipher.class),
                new CursorCodec("campus-market-unit-test-secret-0123456789abcdef", new ObjectMapper()),
                mock(StringRedisTemplate.class), mock(Executor.class));
    }

    private static ProductRequest reqWithPrice(String price) {
        return new ProductRequest("宿舍小风扇", "", 3, "LIKE_NEW", price, null,
                List.of("/mk/upload/fan.jpg"), "MEET", "", new ContactRequest(null, "wx_test", null), false);
    }

    @Test
    @DisplayName("price=\"0\" 与 price=null 均可落库为 0.00（面议）")
    void zeroAndNullPriceSucceed() {
        service.create(UID, SCHOOL_ID, reqWithPrice("0"));
        service.create(UID, SCHOOL_ID, reqWithPrice(null));

        ArgumentCaptor<Product> captor = ArgumentCaptor.forClass(Product.class);
        verify(productMapper, times(2)).insert(captor.capture());
        assertEquals(0, BigDecimal.ZERO.compareTo(captor.getAllValues().get(0).getPrice()));
        assertEquals(0, BigDecimal.ZERO.compareTo(captor.getAllValues().get(1).getPrice()));
    }

    @Test
    @DisplayName("price=\"-1\" 抛出 1001 参数错误")
    void negativePriceRejected() {
        BizException ex = assertThrows(BizException.class,
                () -> service.create(UID, SCHOOL_ID, reqWithPrice("-1")));
        assertSame(ErrorCode.PARAM_INVALID, ex.getErrorCode());
    }
}
