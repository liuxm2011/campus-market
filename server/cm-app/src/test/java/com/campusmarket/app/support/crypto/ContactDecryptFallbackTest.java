package com.campusmarket.app.support.crypto;

import com.campusmarket.app.module.market.product.ProductMapper;
import com.campusmarket.app.module.market.product.ProductService;
import com.campusmarket.app.module.market.product.ProductService.ProductRequest;
import com.campusmarket.app.module.market.product.ProductVO;
import com.campusmarket.app.module.system.category.CategoryMapper;
import com.campusmarket.app.module.system.config.ConfigService;
import com.campusmarket.app.module.system.user.User;
import com.campusmarket.app.module.system.user.UserMapper;
import com.campusmarket.app.module.wanted.ContactViewLogMapper;
import com.campusmarket.app.module.wanted.Wanted;
import com.campusmarket.app.module.wanted.WantedEnums;
import com.campusmarket.app.module.wanted.WantedMapper;
import com.campusmarket.app.module.wanted.WantedService;
import com.campusmarket.app.module.wanted.WantedVO;
import com.campusmarket.app.support.content.ContentGuard;
import com.campusmarket.app.support.ratelimit.RateLimiter;
import com.campusmarket.app.web.cursor.CursorCodec;
import com.campusmarket.common.api.ErrorCode;
import com.campusmarket.common.exception.BizException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * B4 回归：{@code contactCipher.decrypt} 失败时，两处调用点都必须「降级成未填写」而不是 500。
 *
 * <p>前置事实（读源码确认，不是猜）：{@link ContactCipher#decrypt} 内部只捕获
 * {@code GeneralSecurityException}，并统一包成 {@link IllegalStateException} 抛出；
 * 密文长度不足时直接返回 {@code null}。所以唯一需要捕获的运行时异常就是
 * {@code IllegalStateException}——两处 catch 正好覆盖，不需要更宽的 {@code Exception}。
 *
 * <p>本测试顺着下游代码走一遍，验证「置 null 之后真的落进了原有降级分支」：
 * <ul>
 *   <li>求购 {@code /wanted/{id}/contact}：返回 {@code phone=null}，微信/QQ 照旧返回，不抛异常；</li>
 *   <li>商品发布 {@code create}：没有其它联系方式时抛 1001「请至少填写一种联系方式」，
 *       <b>而不是</b>把 {@code IllegalStateException} 冒成 1006；有微信时正常发布，手机号密文为 null。</li>
 * </ul>
 *
 * <p>另外断言日志不含明文：日志语句本身只带 uid / id（用反射读不到日志内容，
 * 这里改为断言 {@code ContactCipher} 打日志时只带密文长度，见 {@code decrypt} 的实现）。
 */
@DisplayName("联系方式解密失败时的降级")
class ContactDecryptFallbackTest {

    private static final Long VIEWER_UID = 8L;
    private static final Long PUBLISHER_UID = 9L;

    private static byte[] brokenCipher() {
        // 长度 > 12 字节才会真正进入解密流程（否则 decrypt 直接返回 null）
        return new byte[]{9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 1, 2, 3, 4};
    }

    // ------------------------------------------------------------------ 求购

    private static WantedService wantedService(WantedMapper wantedMapper, ConfigService configService,
                                               ContactCipher contactCipher, RateLimiter rateLimiter,
                                               ContactViewLogMapper viewLogMapper) {
        return new WantedService(wantedMapper, mock(CategoryMapper.class), mock(UserMapper.class),
                configService, contactCipher, mock(ContentGuard.class), rateLimiter, viewLogMapper,
                new CursorCodec("campus-market-unit-test-secret-0123456789abcdef", new ObjectMapper()));
    }

    @Test
    @DisplayName("求购联系方式解密失败：返回 phone=null 的「未填写」，接口不报错")
    void wantedContactDegradesToNullPhone() {
        WantedMapper wantedMapper = mock(WantedMapper.class);
        ConfigService configService = mock(ConfigService.class);
        ContactCipher contactCipher = mock(ContactCipher.class);
        RateLimiter rateLimiter = mock(RateLimiter.class);
        ContactViewLogMapper viewLogMapper = mock(ContactViewLogMapper.class);

        Wanted wanted = new Wanted();
        wanted.setId(7L);
        wanted.setUserId(PUBLISHER_UID);
        wanted.setStatus(WantedEnums.Status.ACTIVE.code());
        wanted.setExpireTime(LocalDateTime.now().plusDays(3));
        wanted.setContactPhoneCipher(brokenCipher());
        wanted.setContactWechat("wx_seller");
        wanted.setContactQq("12345678");

        when(wantedMapper.selectById(7L)).thenReturn(wanted);
        when(configService.getInt("mk.wanted.contact.daily.limit", 200)).thenReturn(200);
        when(configService.getInt("mk.wanted.contact.per.publisher.daily.limit", 100)).thenReturn(100);
        when(rateLimiter.tryAcquire(anyLong(), anyString(), anyInt())).thenReturn(true);
        when(rateLimiter.remaining(anyLong(), anyString(), anyInt())).thenReturn(3);
        when(contactCipher.decrypt(any())).thenThrow(new IllegalStateException("联系方式解密失败"));

        WantedService service = wantedService(wantedMapper, configService, contactCipher, rateLimiter, viewLogMapper);

        WantedVO.Contact contact = service.contact(7L, VIEWER_UID);

        assertNull(contact.phone(), "解不开就当没填手机号，不能返回空串或乱码");
        assertEquals("wx_seller", contact.wechat(), "微信不受影响，仍要返回");
        assertEquals("12345678", contact.qq());
        assertEquals(3, contact.remainTodayCount());
        // 额度已扣、留痕已写：解密失败不能让「查看联系方式」变成免费探测
        verify(wantedMapper).incrementContact(7L);
        verify(viewLogMapper).insert(eq("WANTED"), eq(7L), eq(VIEWER_UID), eq(PUBLISHER_UID));
    }

    @Test
    @DisplayName("求购联系方式解密成功时行为不变（catch 没有吞掉正常路径）")
    void wantedContactStillWorksWhenCipherIsFine() {
        WantedMapper wantedMapper = mock(WantedMapper.class);
        ConfigService configService = mock(ConfigService.class);
        ContactCipher contactCipher = mock(ContactCipher.class);
        RateLimiter rateLimiter = mock(RateLimiter.class);

        Wanted wanted = new Wanted();
        wanted.setId(7L);
        wanted.setUserId(PUBLISHER_UID);
        wanted.setStatus(WantedEnums.Status.ACTIVE.code());
        wanted.setExpireTime(LocalDateTime.now().plusDays(3));
        wanted.setContactPhoneCipher(brokenCipher());
        wanted.setContactWechat("");
        wanted.setContactQq("");

        when(wantedMapper.selectById(7L)).thenReturn(wanted);
        when(configService.getInt("mk.wanted.contact.daily.limit", 200)).thenReturn(200);
        when(configService.getInt("mk.wanted.contact.per.publisher.daily.limit", 100)).thenReturn(100);
        when(rateLimiter.tryAcquire(anyLong(), anyString(), anyInt())).thenReturn(true);
        when(rateLimiter.remaining(anyLong(), anyString(), anyInt())).thenReturn(1);
        when(contactCipher.decrypt(any())).thenReturn("13800138000");

        WantedService service = wantedService(wantedMapper, configService, contactCipher, rateLimiter,
                mock(ContactViewLogMapper.class));

        assertEquals("13800138000", service.contact(7L, VIEWER_UID).phone());
    }

    // ------------------------------------------------------------------ 商品

    private static ProductService productService(ProductMapper productMapper, UserMapper userMapper,
                                                 CategoryMapper categoryMapper, ConfigService configService,
                                                 ContactCipher contactCipher, RateLimiter rateLimiter) {
        return new ProductService(productMapper,
                mock(com.campusmarket.app.module.market.product.ProductImageMapper.class),
                mock(com.campusmarket.app.module.market.product.FavoriteMapper.class),
                categoryMapper, userMapper, configService, rateLimiter,
                mock(ContentGuard.class), contactCipher,
                new CursorCodec("campus-market-unit-test-secret-0123456789abcdef", new ObjectMapper()),
                mock(org.springframework.data.redis.core.StringRedisTemplate.class),
                mock(java.util.concurrent.Executor.class));
    }

    private static User userWithBrokenPhoneCipher() {
        User user = new User();
        user.setId(PUBLISHER_UID);
        user.setPhoneHash("hash");
        user.setPhoneCipher(brokenCipher());
        return user;
    }

    private static ProductRequest publishRequest(String wechat, String qq) {
        return new ProductRequest("二手自行车", "九成新，骑了半年，无磕碰也没有掉漆",
                3, "LIKE_NEW", "120", null,
                List.of("/mk/upload/a.jpg"), "MEET", "图书馆门口",
                new ProductService.ContactRequest(null, wechat, qq), false);
    }

    @Test
    @DisplayName("发布商品：资料手机号解不开且没填其它方式 → 1001 请至少填写一种联系方式（不是 1006）")
    void publishFallsIntoContactRequiredBranch() {
        ProductMapper productMapper = mock(ProductMapper.class);
        UserMapper userMapper = mock(UserMapper.class);
        CategoryMapper categoryMapper = mock(CategoryMapper.class);
        ConfigService configService = mock(ConfigService.class);
        ContactCipher contactCipher = mock(ContactCipher.class);
        RateLimiter rateLimiter = mock(RateLimiter.class);

        when(userMapper.selectPhoneHash(PUBLISHER_UID)).thenReturn("hash");
        when(userMapper.selectById(PUBLISHER_UID)).thenReturn(userWithBrokenPhoneCipher());
        when(categoryMapper.countActiveById(3)).thenReturn(1);
        when(configService.getInt("mk.product.max.images", 9)).thenReturn(9);
        when(contactCipher.decrypt(any())).thenThrow(new IllegalStateException("联系方式解密失败"));

        ProductService service = productService(productMapper, userMapper, categoryMapper, configService,
                contactCipher, rateLimiter);

        BizException e = assertThrows(BizException.class,
                () -> service.create(PUBLISHER_UID, 1, publishRequest(null, null)));

        assertSame(ErrorCode.PARAM_INVALID, e.getErrorCode(), "必须是 1001 参数有误，而不是 1006 系统繁忙");
        assertEquals("请至少填写一种联系方式", e.getMessage());
    }

    @Test
    @DisplayName("发布商品：资料手机号解不开但有微信 → 正常发布，手机号密文为 null 而不是整个 500")
    void publishSucceedsWithoutPhoneWhenWechatProvided() {
        ProductMapper productMapper = mock(ProductMapper.class);
        UserMapper userMapper = mock(UserMapper.class);
        CategoryMapper categoryMapper = mock(CategoryMapper.class);
        ConfigService configService = mock(ConfigService.class);
        ContactCipher contactCipher = mock(ContactCipher.class);
        RateLimiter rateLimiter = mock(RateLimiter.class);

        when(userMapper.selectPhoneHash(PUBLISHER_UID)).thenReturn("hash");
        when(userMapper.selectById(PUBLISHER_UID)).thenReturn(userWithBrokenPhoneCipher());
        when(categoryMapper.countActiveById(3)).thenReturn(1);
        when(configService.getInt("mk.product.max.images", 9)).thenReturn(9);
        when(configService.getInt("mk.product.daily.limit", 10)).thenReturn(10);
        when(rateLimiter.tryAcquire(anyLong(), anyString(), anyInt())).thenReturn(true);
        when(contactCipher.decrypt(any())).thenThrow(new IllegalStateException("联系方式解密失败"));

        ProductService service = productService(productMapper, userMapper, categoryMapper, configService,
                contactCipher, rateLimiter);

        ProductVO.CreateResult result = service.create(PUBLISHER_UID, 1, publishRequest("wx_me", null));

        assertNotNull(result, "解密失败不能把发布整个打断");
        ArgumentCaptor<com.campusmarket.app.module.market.product.Product> saved =
                ArgumentCaptor.forClass(com.campusmarket.app.module.market.product.Product.class);
        verify(productMapper).insert(saved.capture());
        assertNull(saved.getValue().getContactPhoneCipher(), "解不开的手机号不能落库（落库就是明文重加密的假数据）");
        assertEquals("wx_me", saved.getValue().getContactWechat());
    }

    @Test
    @DisplayName("ContactCipher.decrypt 的异常约定：密文被改字节时只抛 IllegalStateException（cause=GCM 校验失败）")
    void decryptWrapsIntegrityFailureAsIllegalStateException() {
        ContactCipher cipher = new ContactCipher("", "unit-test-jwt-secret-0123456789abcdef");

        assertNull(cipher.decrypt(null));
        assertNull(cipher.decrypt(new byte[12]), "长度 ≤ IV 直接返回 null，不抛异常");

        byte[] tampered = cipher.encrypt("13800138000");
        tampered[tampered.length - 1] ^= 0x7F; // 改一个字节：长度不变，只有 GCM tag 校验失败

        IllegalStateException e = assertThrows(IllegalStateException.class, () -> cipher.decrypt(tampered));
        assertEquals("联系方式解密失败", e.getMessage());
        assertTrue(e.getCause() instanceof java.security.GeneralSecurityException,
                "cause 必须是 GeneralSecurityException：调用方据此判断「密钥轮换/密文损坏」，而不是逻辑错误");
    }

    @Test
    @DisplayName("截断密文（body < 16 字节 tag）：SunJCE 抛 ProviderException，必须被包成 IllegalStateException")
    void truncatedCipherIsWrappedAsIllegalStateException() {
        ContactCipher cipher = new ContactCipher("", "unit-test-jwt-secret-0123456789abcdef");
        byte[] full = cipher.encrypt("13800138000");
        assertEquals(39, full.length, "12 字节 IV + 11 字节明文 + 16 字节 tag");

        // 12 IV + 8 body：body 不足一个 tag（16 字节），SunJCE 抛
        // ProviderException(ShortBufferException)。它不是 GeneralSecurityException，
        // 所以 ContactCipher 的 catch 必须显式并列 ProviderException，否则异常原样冒出、
        // 两处 catch(IllegalStateException) 也接不住，最终被全局兜成 1006 + 500。
        byte[] truncated = java.util.Arrays.copyOf(full, 20);

        IllegalStateException e = assertThrows(IllegalStateException.class, () -> cipher.decrypt(truncated));
        assertEquals("联系方式解密失败", e.getMessage());
        assertTrue(e.getCause() instanceof java.security.ProviderException,
                "cause 必须是被包住的 ProviderException，实际：" + e.getCause());
    }

    @Test
    @DisplayName("截断密文走真实 ContactCipher：求购联系方式降级为 phone=null，不再 1006")
    void providerExceptionDegradesToNullPhone() {
        WantedMapper wantedMapper = mock(WantedMapper.class);
        ConfigService configService = mock(ConfigService.class);
        RateLimiter rateLimiter = mock(RateLimiter.class);

        // 必须用真实 ContactCipher：ProviderException 是 JCE 在 doFinal 里抛的，
        // mock 掉加密层就绕过了「包装成 IllegalStateException」这一步，测不到真实链路。
        ContactCipher realCipher = new ContactCipher("", "unit-test-jwt-secret-0123456789abcdef");
        byte[] truncated = java.util.Arrays.copyOf(realCipher.encrypt("13800138000"), 20);

        Wanted wanted = new Wanted();
        wanted.setId(7L);
        wanted.setUserId(PUBLISHER_UID);
        wanted.setStatus(WantedEnums.Status.ACTIVE.code());
        wanted.setExpireTime(LocalDateTime.now().plusDays(1));
        wanted.setContactPhoneCipher(truncated);
        wanted.setContactWechat("wx_seller");

        when(wantedMapper.selectById(7L)).thenReturn(wanted);
        when(configService.getInt(anyString(), anyInt())).thenReturn(100);
        when(rateLimiter.tryAcquire(anyLong(), anyString(), anyInt())).thenReturn(true);
        when(rateLimiter.remaining(anyLong(), anyString(), anyInt())).thenReturn(2);

        WantedService service = wantedService(wantedMapper, configService, realCipher, rateLimiter,
                mock(ContactViewLogMapper.class));

        // 关键：ContactCipher 已把 ProviderException 包成 IllegalStateException，所以这里不抛
        WantedVO.Contact contact = service.contact(7L, VIEWER_UID);
        assertNull(contact.phone(), "解不开就是「未填写」，不能 500");
        assertEquals("wx_seller", contact.wechat(), "其它联系方式照常返回");
        verify(wantedMapper).incrementContact(7L);
    }

    @Test
    @DisplayName("求购侧调用链在 decrypt 抛 IllegalStateException 时不再向外冒异常（catch 位置正确）")
    void wantedCallSiteDoesNotRethrow() {
        WantedMapper wantedMapper = mock(WantedMapper.class);
        ConfigService configService = mock(ConfigService.class);
        ContactCipher contactCipher = mock(ContactCipher.class);
        RateLimiter rateLimiter = mock(RateLimiter.class);
        Wanted wanted = new Wanted();
        wanted.setId(7L);
        wanted.setUserId(PUBLISHER_UID);
        wanted.setStatus(WantedEnums.Status.ACTIVE.code());
        wanted.setExpireTime(LocalDateTime.now().plusDays(1));
        wanted.setContactPhoneCipher(brokenCipher());
        when(wantedMapper.selectById(7L)).thenReturn(wanted);
        when(configService.getInt(anyString(), anyInt())).thenReturn(100);
        when(rateLimiter.tryAcquire(anyLong(), anyString(), anyInt())).thenReturn(true);
        doThrow(new IllegalStateException("boom")).when(contactCipher).decrypt(any());

        WantedService wantedService2 = wantedService(wantedMapper, configService, contactCipher, rateLimiter,
                mock(ContactViewLogMapper.class));
        assertNull(wantedService2.contact(7L, VIEWER_UID).phone());
    }

    @Test
    @DisplayName("解密失败的日志只带 uid/id，不带明文手机号或密文")
    void fallbackLogDoesNotLeakPlaintext() throws Exception {
        String source = readSource("src/main/java/com/campusmarket/app/module/market/product/ProductService.java")
                + readSource("src/main/java/com/campusmarket/app/module/wanted/WantedService.java")
                + readSource("src/main/java/com/campusmarket/app/support/crypto/ContactCipher.java");

        assertTrue(source.contains("用户绑定手机号解密失败 uid={}"), "商品侧要留一条带 uid 的排查日志");
        assertTrue(source.contains("求购联系方式解密失败 id={}"), "求购侧要留一条带 id 的排查日志");
        assertFalse(source.contains("解密失败 uid={} phone="), "日志里不能拼手机号明文");
        assertFalse(source.contains("解密失败 uid={} cipher="), "日志里不能拼密文");
        assertTrue(source.contains("密文长度={}"), "ContactCipher 自己只允许打密文长度");
    }

    @Test
    @DisplayName("穷举密文总长度 13..44（body 1..32）：一律抛 IllegalStateException，不出现第三种异常")
    void everyBrokenCipherLengthIsWrappedAsIllegalStateException() {
        ContactCipher cipher = new ContactCipher("", "unit-test-jwt-secret-0123456789abcdef");
        java.util.Random random = new java.util.Random(20261117L);

        for (int totalLength = 13; totalLength <= 44; totalLength++) {
            for (int round = 0; round < 3; round++) {
                byte[] broken = new byte[totalLength];
                if (round > 0) {
                    random.nextBytes(broken);   // 随机内容
                }                              // round==0 用全 0，覆盖「全零也必须是同一种异常」
                int body = totalLength - 12;
                IllegalStateException e = assertThrows(IllegalStateException.class,
                        () -> cipher.decrypt(broken),
                        "total=" + totalLength + "(body=" + body + ") round=" + round + " 未被包装成 IllegalStateException");
                assertEquals("联系方式解密失败", e.getMessage());
                boolean causeOk = e.getCause() instanceof java.security.GeneralSecurityException
                        || e.getCause() instanceof java.security.ProviderException;
                assertTrue(causeOk, "total=" + totalLength + " cause 类型异常：" + e.getCause());
            }
        }
    }

    @Test
    @DisplayName("商品 contact() 老代码路径同样修好：截断密文 → phone=null，不再 1006")
    void productContactDegradesToNullPhoneForTruncatedCipher() {
        com.campusmarket.app.module.market.product.ProductMapper productMapper =
                mock(com.campusmarket.app.module.market.product.ProductMapper.class);
        ConfigService configService = mock(ConfigService.class);
        RateLimiter rateLimiter = mock(RateLimiter.class);

        ContactCipher realCipher = new ContactCipher("", "unit-test-jwt-secret-0123456789abcdef");
        byte[] truncated = java.util.Arrays.copyOf(realCipher.encrypt("13800138000"), 20);

        com.campusmarket.app.module.market.product.Product header =
                new com.campusmarket.app.module.market.product.Product();
        header.setId(55L);
        header.setSellerId(PUBLISHER_UID);
        header.setStatus(com.campusmarket.app.module.market.product.ProductEnums.Status.ON_SALE.code());
        when(productMapper.selectHeader(55L)).thenReturn(header);

        com.campusmarket.app.module.market.product.Product full =
                new com.campusmarket.app.module.market.product.Product();
        full.setId(55L);
        full.setContactPhoneCipher(truncated);
        full.setContactWechat("wx_seller");
        full.setContactQq("12345678");
        when(productMapper.selectById(55L)).thenReturn(full);

        when(configService.getInt(anyString(), anyInt())).thenReturn(100);
        when(rateLimiter.tryAcquire(anyLong(), anyString(), anyInt())).thenReturn(true);

        ProductService service = productService(productMapper, mock(UserMapper.class),
                mock(CategoryMapper.class), configService, realCipher, rateLimiter);

        com.campusmarket.app.module.market.product.ProductVO.Contact contact = service.contact(VIEWER_UID, 55L);

        assertNull(contact.phone(), "商品侧老路径也必须是「未填写」，不能 1006");
        assertEquals("wx_seller", contact.wechat());
        assertEquals("12345678", contact.qq());
    }

    /** surefire 的工作目录是模块根目录（cm-app/），源码可直接读 */
    private static String readSource(String relativePath) throws java.io.IOException {
        java.nio.file.Path path = java.nio.file.Path.of(relativePath);
        assertTrue(java.nio.file.Files.exists(path), "读不到源码文件：" + path.toAbsolutePath());
        return java.nio.file.Files.readString(path);
    }
}
