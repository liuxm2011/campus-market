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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * B4-2 回归：编辑商品时若「资料里的绑定手机号解密失败」，<b>不能把库里已有密文覆盖成 NULL</b>。
 *
 * <p>背景：{@code validate()} 解密失败后 {@code phone} 为 null，而 {@code applyValidated()} 会用
 * {@code encrypt(null)} 算出 null 密文，{@code ProductMapper.updateContent} 对
 * {@code contact_phone_cipher / contact_phone_tail} 是<b>无条件</b>覆盖 —— 修复前这是「500，数据不动」，
 * 加上 B4 的降级之后若不额外处理，就变成「200，密文被抹掉」，属于用数据换可用性，不可接受。
 *
 * <p>修复口径：解密失败时补读整行，把原密文/原尾号原样回写（语义上「这两列不改」）。
 *
 * <p><b>编辑接口本来就不具备「清空手机号」的能力</b>（别把本类当成能力描述）：{@code phone} 为 null
 * 只有两种成因 —— ① 用户没绑定手机号；② 解密失败。而 v1.7 的资料兜底会在 {@code phone} 为 null 时
 * 用已绑定手机号解密后填回，所以用户把表单里的手机号删掉，兜底仍会把它写回来。
 * 本类只针对 ② 做保留；① 维持既有「写成 null」的行为不变。
 */
@DisplayName("编辑商品：解密失败时保留原有手机号密文")
class EditKeepsPhoneCipherTest {

    private static final Long SELLER_UID = 9L;
    private static final Long PID = 100L;

    /** 库里已有的旧密文（内容无所谓，只要「被原样写回」） */
    private static final byte[] STORED_CIPHER = new byte[]{1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16};

    private static ProductService service(ProductMapper productMapper, UserMapper userMapper, ContactCipher cipher) {
        CategoryMapper categoryMapper = mock(CategoryMapper.class);
        ConfigService configService = mock(ConfigService.class);
        when(categoryMapper.countActiveById(3)).thenReturn(1);
        when(configService.getInt(any(String.class), anyInt())).thenReturn(9);
        ProductService service = new ProductService(productMapper,
                mock(ProductImageMapper.class),
                mock(FavoriteMapper.class),
                categoryMapper, userMapper, configService, mock(RateLimiter.class),
                mock(ContentGuard.class), cipher,
                new CursorCodec("campus-market-unit-test-secret-0123456789abcdef", new ObjectMapper()),
                mock(org.springframework.data.redis.core.StringRedisTemplate.class),
                mock(java.util.concurrent.Executor.class));
        return service;
    }

    /** 编辑请求：只有微信，没传手机号，也没传图片（表示「不改图」） */
    private static ProductRequest editRequest() {
        return new ProductRequest("二手自行车", "九成新，骑了半年，无磕碰也没有掉漆",
                3, "LIKE_NEW", "120", null,
                null, "MEET", "图书馆门口",
                new ContactRequest(null, "wx_me", null), false);
    }

    @Test
    @DisplayName("解密失败 + 用户改微信 → 原密文/原尾号被原样回写，不会被刷成 null")
    void updateKeepsStoredCipherWhenDecryptFails() {
        ProductMapper productMapper = mock(ProductMapper.class);
        UserMapper userMapper = mock(UserMapper.class);
        ContactCipher cipher = mock(ContactCipher.class);

        // requireOwnProduct 走 selectHeader（不含密文列）
        Product header = new Product();
        header.setId(PID);
        header.setSellerId(SELLER_UID);
        header.setStatus(ProductEnums.Status.ON_SALE.code());
        header.setCoverUrl("/mk/upload/a.jpg");
        header.setImageCount(1);
        when(productMapper.selectHeader(PID)).thenReturn(header);

        // 解密失败路径下补读整行（含密文列）
        Product full = new Product();
        full.setId(PID);
        full.setContactPhoneCipher(STORED_CIPHER);
        full.setContactPhoneTail("8000");
        when(productMapper.selectById(PID)).thenReturn(full);

        User user = new User();
        user.setId(SELLER_UID);
        user.setPhoneHash("hash");
        user.setPhoneCipher(new byte[]{9, 9, 9});
        when(userMapper.selectById(SELLER_UID)).thenReturn(user);
        when(cipher.decrypt(any())).thenThrow(new IllegalStateException("联系方式解密失败"));

        service(productMapper, userMapper, cipher).update(SELLER_UID, PID, editRequest());

        ArgumentCaptor<Product> saved = ArgumentCaptor.forClass(Product.class);
        verify(productMapper).updateContent(saved.capture());
        assertArrayEquals(STORED_CIPHER, saved.getValue().getContactPhoneCipher(),
                "解密失败不能把库里已有密文抹成 NULL");
        assertEquals("8000", saved.getValue().getContactPhoneTail(), "尾号同理必须保留");
        assertEquals("wx_me", saved.getValue().getContactWechat(), "其它联系方式照常更新");
    }

    @Test
    @DisplayName("解密失败且原行已被并发删除 → 报 4001 商品不存在，绝不把密文写成 NULL")
    void updateFailsLoudlyWhenOriginalRowVanished() {
        ProductMapper productMapper = mock(ProductMapper.class);
        UserMapper userMapper = mock(UserMapper.class);
        ContactCipher cipher = mock(ContactCipher.class);

        Product header = new Product();
        header.setId(PID);
        header.setSellerId(SELLER_UID);
        header.setStatus(ProductEnums.Status.ON_SALE.code());
        header.setCoverUrl("/mk/upload/a.jpg");
        header.setImageCount(1);
        when(productMapper.selectHeader(PID)).thenReturn(header);
        // 补读整行时行已不在（并发删除 / 事务快照异常）
        when(productMapper.selectById(PID)).thenReturn(null);

        User user = new User();
        user.setId(SELLER_UID);
        user.setPhoneHash("hash");
        user.setPhoneCipher(new byte[]{9, 9, 9});
        when(userMapper.selectById(SELLER_UID)).thenReturn(user);
        when(cipher.decrypt(any())).thenThrow(new IllegalStateException("联系方式解密失败"));

        BizException e = assertThrows(BizException.class,
                () -> service(productMapper, userMapper, cipher).update(SELLER_UID, PID, editRequest()));
        assertSame(ErrorCode.PRODUCT_NOT_FOUND, e.getErrorCode(), "宁可报错也不能静默写 NULL");
        verify(productMapper, never()).updateContent(any());
    }

    /**
     * 补读整行最危险的副作用：万一有人图省事写成 {@code update = original}（或用 original 覆盖整个对象），
     * 用户本次编辑的标题/价格/描述/地点就会被「旧值」改回去，而且接口还返回成功 —— 用户以为改好了。
     *
     * <p>这里故意让补读出来的整行带着一堆 {@code STALE} 假值，然后用请求里的新值做断言：
     * 只有 {@code contactPhoneCipher / contactPhoneTail} 允许来自 original，其余一律必须来自请求
     * （封面/图片数在「不传 images」时应来自 {@code selectHeader} 的 existing，而不是 original）。
     */
    @Test
    @DisplayName("补读整行只回写密文与尾号两列，其它字段一律用本次请求的新值（防旧值覆盖）")
    void updateCarriesOverOnlyCipherAndTailFromReReadRow() {
        ProductMapper productMapper = mock(ProductMapper.class);
        UserMapper userMapper = mock(UserMapper.class);
        ContactCipher cipher = mock(ContactCipher.class);

        Product header = new Product();
        header.setId(PID);
        header.setSellerId(SELLER_UID);
        header.setStatus(ProductEnums.Status.ON_SALE.code());
        header.setCoverUrl("/mk/upload/header.jpg");
        header.setImageCount(1);
        when(productMapper.selectHeader(PID)).thenReturn(header);

        Product stale = new Product();
        stale.setId(PID);
        stale.setContactPhoneCipher(STORED_CIPHER);
        stale.setContactPhoneTail("8000");
        stale.setTitle("STALE 旧标题");
        stale.setPrice(new java.math.BigDecimal("999"));
        stale.setDescription("STALE 旧描述，长度也足够十个字以上");
        stale.setMeetPlace("STALE 旧地点");
        stale.setCoverUrl("/mk/upload/STALE.jpg");
        stale.setImageCount(9);
        when(productMapper.selectById(PID)).thenReturn(stale);

        User user = new User();
        user.setId(SELLER_UID);
        user.setPhoneHash("hash");
        user.setPhoneCipher(new byte[]{9, 9, 9});
        when(userMapper.selectById(SELLER_UID)).thenReturn(user);
        when(cipher.decrypt(any())).thenThrow(new IllegalStateException("联系方式解密失败"));

        ProductRequest request = new ProductRequest("全新标题", "本次编辑的新描述，长度足够十个字以上",
                3, "LIKE_NEW", "88", null,
                null, "MEET", "新地点在食堂门口",
                new ContactRequest(null, "wx_new", null), false);

        service(productMapper, userMapper, cipher).update(SELLER_UID, PID, request);

        ArgumentCaptor<Product> saved = ArgumentCaptor.forClass(Product.class);
        verify(productMapper).updateContent(saved.capture());
        Product v = saved.getValue();

        assertEquals("全新标题", v.getTitle(), "标题被旧值覆盖了");
        assertEquals(0, new java.math.BigDecimal("88").compareTo(v.getPrice()), "价格被旧值覆盖了");
        assertEquals("本次编辑的新描述，长度足够十个字以上", v.getDescription(), "描述被旧值覆盖了");
        assertEquals("新地点在食堂门口", v.getMeetPlace(), "约见地点被旧值覆盖了");
        assertEquals("wx_new", v.getContactWechat(), "微信被旧值覆盖了");
        // 不传 images 时封面/图片数取 selectHeader 的 existing，绝不能取补读出来的 original
        assertEquals("/mk/upload/header.jpg", v.getCoverUrl(), "封面取错了来源（可能来自 original）");
        assertEquals(Integer.valueOf(1), v.getImageCount(), "图片数取错了来源（可能来自 original）");
        // 只有这两列允许来自 original
        assertArrayEquals(STORED_CIPHER, v.getContactPhoneCipher());
        assertEquals("8000", v.getContactPhoneTail());
    }

    @Test
    @DisplayName("解密成功 → 不额外补读整行（不给正常路径加一次查询）")
    void updateDoesNotReReadWhenDecryptSucceeds() {
        ProductMapper productMapper = mock(ProductMapper.class);
        UserMapper userMapper = mock(UserMapper.class);
        ContactCipher cipher = mock(ContactCipher.class);

        Product header = new Product();
        header.setId(PID);
        header.setSellerId(SELLER_UID);
        header.setStatus(ProductEnums.Status.ON_SALE.code());
        header.setCoverUrl("/mk/upload/a.jpg");
        header.setImageCount(1);
        when(productMapper.selectHeader(PID)).thenReturn(header);

        User user = new User();
        user.setId(SELLER_UID);
        user.setPhoneHash("hash");
        user.setPhoneCipher(STORED_CIPHER);
        when(userMapper.selectById(SELLER_UID)).thenReturn(user);
        when(cipher.decrypt(any())).thenReturn("13800138000");
        when(cipher.encrypt("13800138000")).thenReturn(STORED_CIPHER);

        service(productMapper, userMapper, cipher).update(SELLER_UID, PID, editRequest());

        ArgumentCaptor<Product> saved = ArgumentCaptor.forClass(Product.class);
        verify(productMapper).updateContent(saved.capture());
        assertArrayEquals(STORED_CIPHER, saved.getValue().getContactPhoneCipher());
        assertEquals("8000", ContactCipher.tailOf("13800138000"), "尾号取自解密出的明文");
        verify(productMapper, never()).selectById(PID);
    }
}
