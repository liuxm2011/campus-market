package com.campusmarket.app.module.message;

import com.campusmarket.app.module.market.product.Product;
import com.campusmarket.app.module.market.product.ProductEnums;
import com.campusmarket.app.module.market.product.ProductMapper;
import com.campusmarket.app.module.system.user.UserMapper;
import com.campusmarket.app.support.content.ContentGuard;
import com.campusmarket.app.support.ratelimit.RateLimiter;
import com.campusmarket.common.api.ErrorCode;
import com.campusmarket.common.exception.BizException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("私密留言：单字符发送与边界校验")
class ProductMessageServiceTest {

    private static final Long BUYER_UID = 11L;
    private static final Long SELLER_UID = 22L;
    private static final Long PRODUCT_ID = 100L;

    private MessageMapper messageMapper;
    private ProductMapper productMapper;
    private RateLimiter rateLimiter;
    private ProductMessageService service;

    @BeforeEach
    void setUp() {
        messageMapper = mock(MessageMapper.class);
        productMapper = mock(ProductMapper.class);
        rateLimiter = mock(RateLimiter.class);

        Product product = new Product();
        product.setId(PRODUCT_ID);
        product.setSellerId(SELLER_UID);
        product.setStatus(ProductEnums.Status.ON_SALE.code());
        when(productMapper.selectById(PRODUCT_ID)).thenReturn(product);
        when(rateLimiter.tryAcquire(anyLong(), anyString(), anyInt())).thenReturn(true);
        when(messageMapper.insertFromUser(anyLong(), anyInt(), anyString(), anyString(), anyString(), anyLong(), anyLong()))
                .thenReturn(1);

        service = new ProductMessageService(messageMapper, productMapper, mock(ContentGuard.class),
                rateLimiter, mock(UserMapper.class));
    }

    @Test
    @DisplayName("发送单字符 ? 或 在 成功入库")
    void sendSingleCharSucceeds() {
        MessageVO.ProductItem q = service.send(BUYER_UID, PRODUCT_ID, "?");
        MessageVO.ProductItem zh = service.send(BUYER_UID, PRODUCT_ID, "在");

        assertEquals("?", q.content());
        assertEquals("在", zh.content());
        verify(messageMapper).insertFromUser(eq(SELLER_UID), eq(MessageMapper.TYPE_TRADE),
                anyString(), eq("?"), eq(MessageMapper.BIZ_PRODUCT_MESSAGE), eq(PRODUCT_ID), eq(BUYER_UID));
        verify(messageMapper).insertFromUser(eq(SELLER_UID), eq(MessageMapper.TYPE_TRADE),
                anyString(), eq("在"), eq(MessageMapper.BIZ_PRODUCT_MESSAGE), eq(PRODUCT_ID), eq(BUYER_UID));
    }

    @Test
    @DisplayName("纯空格拒绝并返回 1001")
    void sendBlankRejected() {
        BizException ex = assertThrows(BizException.class, () -> service.send(BUYER_UID, PRODUCT_ID, "   "));
        assertSame(ErrorCode.PARAM_INVALID, ex.getErrorCode());
    }

    @Test
    @DisplayName("超过 200 字拒绝并返回 1001")
    void sendTooLongRejected() {
        String text = "a".repeat(201);
        BizException ex = assertThrows(BizException.class, () -> service.send(BUYER_UID, PRODUCT_ID, text));
        assertSame(ErrorCode.PARAM_INVALID, ex.getErrorCode());
    }
}
