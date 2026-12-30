package com.campusmarket.app.module.admin;

import com.campusmarket.app.web.admin.AdminContext;
import com.campusmarket.app.web.auth.AuthPrincipal;
import com.campusmarket.app.web.auth.JwtUtil;
import com.campusmarket.app.web.auth.TokenBlacklist;
import com.campusmarket.common.api.ErrorCode;
import com.campusmarket.common.exception.BizException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminPasswordTest {

    private static final String SECRET = "0123456789abcdef0123456789abcdef0123456789abcdef";

    private AdminMapper adminMapper;
    private RoleMapper roleMapper;
    private TokenBlacklist tokenBlacklist;
    private AdminLogMapper adminLogMapper;
    private AdminService adminService;
    private AdminManageService adminManageService;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    @BeforeEach
    void setUp() {
        adminMapper = mock(AdminMapper.class);
        roleMapper = mock(RoleMapper.class);
        tokenBlacklist = mock(TokenBlacklist.class);
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        adminLogMapper = mock(AdminLogMapper.class);
        JwtUtil jwtUtil = new JwtUtil(SECRET, 30, 24);
        adminService = new AdminService(adminMapper, roleMapper, jwtUtil, tokenBlacklist,
                redis, new ObjectMapper(), adminLogMapper);
        adminManageService = new AdminManageService(adminMapper, roleMapper, adminLogMapper, adminService);
    }

    private AdminWithRole activeAdmin(int id, String username, String rawPassword) {
        AdminWithRole row = new AdminWithRole();
        row.setId(id);
        row.setUsername(username);
        row.setPassword(encoder.encode(rawPassword));
        row.setRealName("测试管理员");
        row.setRoleId(1);
        row.setRoleCode("SUPER_ADMIN");
        row.setStatus(0);
        row.setPermJson("[\"*\"]");
        return row;
    }

    @Test
    @DisplayName("自助改密：原密码错误时拒绝")
    void changeMyPasswordRejectsWrongOldPassword() {
        when(adminMapper.selectById(1)).thenReturn(activeAdmin(1, "admin", "OldPass123!"));
        AuthPrincipal principal = new AuthPrincipal(1L, null, "jti-1", 9999999999L, JwtUtil.SCOPE_ADMIN);

        BizException ex = assertThrows(BizException.class,
                () -> adminService.changeMyPassword(principal, "WrongPass1!", "NewPass123!", "1.2.3.4", "UA"));
        assertEquals(ErrorCode.PARAM_INVALID, ex.getErrorCode());
        verify(adminMapper, never()).updatePassword(anyInt(), anyString());
        verify(tokenBlacklist, never()).revoke(any());
    }

    @Test
    @DisplayName("自助改密：新密码少于 8 位时拒绝")
    void changeMyPasswordRejectsShortNewPassword() {
        when(adminMapper.selectById(1)).thenReturn(activeAdmin(1, "admin", "OldPass123!"));
        AuthPrincipal principal = new AuthPrincipal(1L, null, "jti-1", 9999999999L, JwtUtil.SCOPE_ADMIN);

        BizException ex = assertThrows(BizException.class,
                () -> adminService.changeMyPassword(principal, "OldPass123!", "short7!", "1.2.3.4", "UA"));
        assertEquals(ErrorCode.PARAM_INVALID, ex.getErrorCode());
        verify(adminMapper, never()).updatePassword(anyInt(), anyString());
        verify(tokenBlacklist, never()).revoke(any());
    }

    @Test
    @DisplayName("自助改密：新密码与原密码相同时拒绝")
    void changeMyPasswordRejectsSamePassword() {
        when(adminMapper.selectById(1)).thenReturn(activeAdmin(1, "admin", "OldPass123!"));
        AuthPrincipal principal = new AuthPrincipal(1L, null, "jti-1", 9999999999L, JwtUtil.SCOPE_ADMIN);

        BizException ex = assertThrows(BizException.class,
                () -> adminService.changeMyPassword(principal, "OldPass123!", "OldPass123!", "1.2.3.4", "UA"));
        assertEquals(ErrorCode.PARAM_INVALID, ex.getErrorCode());
        verify(adminMapper, never()).updatePassword(anyInt(), anyString());
        verify(tokenBlacklist, never()).revoke(any());
    }

    @Test
    @DisplayName("自助改密：成功更新哈希、吊销当前 token 并留痕（不记录明文密码）")
    void changeMyPasswordSuccess() {
        when(adminMapper.selectById(1)).thenReturn(activeAdmin(1, "admin", "OldPass123!"));
        AuthPrincipal principal = new AuthPrincipal(1L, null, "jti-1", 9999999999L, JwtUtil.SCOPE_ADMIN);

        adminService.changeMyPassword(principal, "OldPass123!", "NewPass456!", "10.0.0.1", "TestUA");

        ArgumentCaptor<String> hashCaptor = ArgumentCaptor.forClass(String.class);
        verify(adminMapper).updatePassword(eq(1), hashCaptor.capture());
        String newHash = hashCaptor.getValue();
        assertNotEquals("NewPass456!", newHash);
        assertTrue(encoder.matches("NewPass456!", newHash));

        verify(tokenBlacklist).revoke(principal);

        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(adminLogMapper).insert(eq(1), eq("CHANGE_PASSWORD"), eq("ADMIN"), eq(1L),
                isNull(), afterCaptor.capture(), eq("10.0.0.1"), eq("TestUA"));
        String afterJson = afterCaptor.getValue();
        assertFalse(afterJson.contains("OldPass123!"));
        assertFalse(afterJson.contains("NewPass456!"));
    }

    @Test
    @DisplayName("重置密码：非全平台管理员被拒")
    void resetPasswordRejectsNonAllScope() {
        AdminContext schoolAdmin = new AdminContext(2, "school_op", "校级运营", "SCHOOL_ADMIN", 10, Set.of("admin:*"));

        BizException ex = assertThrows(BizException.class,
                () -> adminManageService.resetPassword(schoolAdmin, 3, "ResetPass123!", "1.2.3.4", "UA"));
        assertEquals(ErrorCode.ADMIN_FORBIDDEN, ex.getErrorCode());
        verify(adminMapper, never()).updatePassword(anyInt(), anyString());
    }

    @Test
    @DisplayName("重置密码：目标管理员不存在时返回 NOT_FOUND")
    void resetPasswordRejectsMissingTarget() {
        AdminContext superAdmin = new AdminContext(1, "admin", "超管", "SUPER_ADMIN", null, Set.of("*"));
        when(adminMapper.selectById(99)).thenReturn(null);

        BizException ex = assertThrows(BizException.class,
                () -> adminManageService.resetPassword(superAdmin, 99, "ResetPass123!", "1.2.3.4", "UA"));
        assertEquals(ErrorCode.NOT_FOUND, ex.getErrorCode());
        verify(adminMapper, never()).updatePassword(anyInt(), anyString());
    }

    @Test
    @DisplayName("重置密码：新密码少于 8 位时拒绝")
    void resetPasswordRejectsShortPassword() {
        AdminContext superAdmin = new AdminContext(1, "admin", "超管", "SUPER_ADMIN", null, Set.of("*"));
        when(adminMapper.selectById(3)).thenReturn(activeAdmin(3, "op1", "OldPass123!"));

        BizException ex = assertThrows(BizException.class,
                () -> adminManageService.resetPassword(superAdmin, 3, "1234567", "1.2.3.4", "UA"));
        assertEquals(ErrorCode.PARAM_INVALID, ex.getErrorCode());
        verify(adminMapper, never()).updatePassword(anyInt(), anyString());
    }

    @Test
    @DisplayName("重置密码：全平台管理员成功更新哈希并留痕（不记录明文密码）")
    void resetPasswordSuccess() {
        AdminContext superAdmin = new AdminContext(1, "admin", "超管", "SUPER_ADMIN", null, Set.of("*"));
        when(adminMapper.selectById(3)).thenReturn(activeAdmin(3, "op1", "OldPass123!"));

        adminManageService.resetPassword(superAdmin, 3, "ResetPass789!", "10.0.0.2", "AdminUA");

        ArgumentCaptor<String> hashCaptor = ArgumentCaptor.forClass(String.class);
        verify(adminMapper).updatePassword(eq(3), hashCaptor.capture());
        String newHash = hashCaptor.getValue();
        assertNotEquals("ResetPass789!", newHash);
        assertTrue(encoder.matches("ResetPass789!", newHash));

        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(adminLogMapper).insert(eq(1), eq("RESET_ADMIN_PASSWORD"), eq("ADMIN"), eq(3L),
                isNull(), afterCaptor.capture(), eq("10.0.0.2"), eq("AdminUA"));
        assertFalse(afterCaptor.getValue().contains("ResetPass789!"));
    }

    @Test
    @DisplayName("管理端登录签发独立 24 小时 TTL")
    void adminLoginUsesIndependentTtl() {
        when(adminMapper.selectByUsername("admin")).thenReturn(activeAdmin(1, "admin", "AdminPass123!"));

        AdminVO.LoginResult res = adminService.login("admin", "AdminPass123!", "10.0.0.1");
        assertEquals(24 * 3600L, res.expiresIn());
    }
}
