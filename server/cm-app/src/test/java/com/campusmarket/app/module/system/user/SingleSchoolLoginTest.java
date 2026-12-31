package com.campusmarket.app.module.system.user;

import com.campusmarket.app.module.market.product.FavoriteMapper;
import com.campusmarket.app.module.market.product.ProductMapper;
import com.campusmarket.app.module.system.config.ConfigService;
import com.campusmarket.app.module.system.config.PublicConfigVO;
import com.campusmarket.app.module.system.school.School;
import com.campusmarket.app.module.system.school.SchoolService;
import com.campusmarket.app.module.system.school.SchoolVO;
import com.campusmarket.app.module.wanted.WantedMapper;
import com.campusmarket.app.support.crypto.ContactCipher;
import com.campusmarket.app.web.auth.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("单校默认模式：登录自动绑定与公共配置")
class SingleSchoolLoginTest {

    private static final int PINGXIANG_ID = 688;
    private static final int PKU_ID = 1;

    private UserMapper userMapper;
    private JwtUtil jwtUtil;
    private WxApiClient wxApiClient;
    private SchoolService schoolService;
    private ConfigService configService;
    private UserService userService;
    private School pingxiang;

    @BeforeEach
    void setUp() {
        userMapper = mock(UserMapper.class);
        jwtUtil = mock(JwtUtil.class);
        wxApiClient = mock(WxApiClient.class);
        schoolService = mock(SchoolService.class);
        configService = mock(ConfigService.class);

        pingxiang = new School();
        pingxiang.setId(PINGXIANG_ID);
        pingxiang.setName("萍乡学院");
        pingxiang.setShortName("萍院");
        pingxiang.setStatus(0);

        when(wxApiClient.code2Session("wx-code")).thenReturn(new WxApiClient.WxSession("openid-1", null));
        when(configService.getString("mk.site.agreement.version", "v1.0")).thenReturn("v1.0");
        when(configService.getString("mk.school.default_name", "萍乡学院")).thenReturn("萍乡学院");
        when(schoolService.findActiveByName("萍乡学院")).thenReturn(pingxiang);
        when(schoolService.requireSchool(PINGXIANG_ID)).thenReturn(pingxiang);
        when(jwtUtil.ttlSeconds()).thenReturn(604800L);
        when(jwtUtil.issue(anyLong(), any())).thenReturn("jwt-token");

        userService = new UserService(userMapper, jwtUtil, wxApiClient, schoolService, configService,
                mock(ProductMapper.class), mock(FavoriteMapper.class), mock(WantedMapper.class),
                mock(ContactCipher.class), "pepper");
    }

    @Test
    @DisplayName("单校模式：新用户登录自动绑定萍乡学院且 needSchool=false")
    void singleSchoolBindsNewUser() {
        User newUser = new User();
        newUser.setId(10L);
        newUser.setNickname("元气小熊");
        newUser.setStatus(0);
        newUser.setAgreementVersion("v1.0");
        newUser.setSchoolId(null);
        when(userMapper.selectByOpenid("openid-1")).thenReturn(newUser);
        when(configService.getBool("mk.school.multi_enabled", false)).thenReturn(false);

        UserVO.LoginResult res = userService.login("wx-code", true);

        verify(userMapper).updateSchool(10L, PINGXIANG_ID);
        verify(jwtUtil).issue(10L, PINGXIANG_ID);
        assertEquals(PINGXIANG_ID, res.user().schoolId());
        assertEquals("萍乡学院", res.user().schoolName());
        assertFalse(res.needSchool());
    }

    @Test
    @DisplayName("单校模式：旧用户原为北京大学，再次登录统一切回萍乡学院")
    void singleSchoolRealignsExistingUser() {
        User oldUser = new User();
        oldUser.setId(20L);
        oldUser.setNickname("旧测试号");
        oldUser.setStatus(0);
        oldUser.setAgreementVersion("v1.0");
        oldUser.setSchoolId(PKU_ID);
        when(userMapper.selectByOpenid("openid-1")).thenReturn(oldUser);
        when(configService.getBool("mk.school.multi_enabled", false)).thenReturn(false);

        UserVO.LoginResult res = userService.login("wx-code", true);

        verify(userMapper).updateSchool(20L, PINGXIANG_ID);
        verify(jwtUtil).issue(20L, PINGXIANG_ID);
        assertEquals(PINGXIANG_ID, res.user().schoolId());
        assertEquals("萍乡学院", res.user().schoolName());
        assertFalse(res.needSchool());
    }

    @Test
    @DisplayName("多校模式：新用户保持未选校，老用户保持原校不被覆盖")
    void multiSchoolKeepsExistingBehavior() {
        when(configService.getBool("mk.school.multi_enabled", false)).thenReturn(true);

        User newUser = new User();
        newUser.setId(30L);
        newUser.setNickname("新同学");
        newUser.setStatus(0);
        newUser.setAgreementVersion("v1.0");
        newUser.setSchoolId(null);
        when(userMapper.selectByOpenid("openid-1")).thenReturn(newUser);

        UserVO.LoginResult newRes = userService.login("wx-code", true);
        verify(userMapper, never()).updateSchool(anyLong(), any());
        assertNull(newRes.user().schoolId());
        assertTrue(newRes.needSchool());

        School pku = new School();
        pku.setId(PKU_ID);
        pku.setName("北京大学");
        when(schoolService.requireSchool(PKU_ID)).thenReturn(pku);

        User oldUser = new User();
        oldUser.setId(40L);
        oldUser.setNickname("老同学");
        oldUser.setStatus(0);
        oldUser.setAgreementVersion("v1.0");
        oldUser.setSchoolId(PKU_ID);
        when(userMapper.selectByOpenid("openid-1")).thenReturn(oldUser);

        UserVO.LoginResult oldRes = userService.login("wx-code", true);
        verify(userMapper, never()).updateSchool(anyLong(), any());
        assertEquals(PKU_ID, oldRes.user().schoolId());
        assertEquals("北京大学", oldRes.user().schoolName());
        assertFalse(oldRes.needSchool());
    }

    @Test
    @DisplayName("PublicConfigVO.from 正确携带 multiSchoolEnabled 与 defaultSchool")
    void publicConfigCarriesSingleSchoolFields() {
        when(configService.getString(anyString(), anyString())).thenAnswer(inv -> inv.getArgument(1));
        when(configService.getBool("mk.school.multi_enabled", false)).thenReturn(false);
        when(configService.getBool("mk.ai.enabled", false)).thenReturn(true);
        when(configService.getInt("mk.wanted.expire.days", 15)).thenReturn(15);

        PublicConfigVO vo = PublicConfigVO.from(configService, SchoolVO.Brief.from(pingxiang));
        assertFalse(vo.multiSchoolEnabled());
        assertEquals(PINGXIANG_ID, vo.defaultSchool().id());
        assertEquals("萍乡学院", vo.defaultSchool().name());
    }
}
