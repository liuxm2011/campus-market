package com.campusmarket.app.module.system.user;

import com.campusmarket.app.module.market.product.FavoriteMapper;
import com.campusmarket.app.module.market.product.ProductMapper;
import com.campusmarket.app.module.system.config.ConfigService;
import com.campusmarket.app.module.system.school.School;
import com.campusmarket.app.module.system.school.SchoolService;
import com.campusmarket.app.module.system.school.SchoolVO;
import com.campusmarket.app.module.wanted.WantedMapper;
import com.campusmarket.app.support.crypto.ContactCipher;
import com.campusmarket.app.web.auth.JwtUtil;
import com.campusmarket.common.api.ErrorCode;
import com.campusmarket.common.exception.BizException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 账号与用户资料。
 *
 * <p>三条纪律：
 * <ol>
 *   <li><b>协议同意只在这一个类里写库</b>（{@link #acceptAgreement}）：登录与
 *       {@code POST /user/agreement} 共用，协议留痕只有一处实现，出问题才好查。</li>
 *   <li><b>openid 唯一键冲突不等于登录失败</b>：并发首登时另一线程刚插入，
 *       这里读回既有行继续签 token（契约 API-A01 明确要求）。</li>
 *   <li><b>身份与授权都在服务端</b>：所有方法第一个参数都是 token 里的 uid，
 *       没有任何方法接受前端传来的 userId。</li>
 * </ol>
 */
@Service
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);

    /** 协议版本键，与 {@code configs/public} 的 {@code agreementVersion} 同源 */
    private static final String KEY_AGREEMENT_VERSION = "mk.site.agreement.version";

    /** 单校默认模式配置键，与 {@code configs/public} 同源 */
    private static final String KEY_SCHOOL_MULTI_ENABLED = "mk.school.multi_enabled";
    private static final String KEY_SCHOOL_DEFAULT_NAME = "mk.school.default_name";
    private static final String DEFAULT_SCHOOL_NAME = "萍乡学院";

    /** 头像必须来自本系统上传，防外链（前端可传 {@code javascript:} 或盗链图） */
    private static final String UPLOAD_PREFIX = "/mk/upload/";

    /** 昵称为空时的兜底文案 */
    private static final String DEFAULT_NICKNAME = "校园用户";

    /**
     * 随机昵称词库：微信已收回 {@code wx.getUserProfile}，服务端拿不到真实微信昵称，
     * 首登时用「形容词 + 名词」组合生成一个可读昵称（如「安静的柠檬」）。
     */
    private static final String[] NICK_ADJECTIVES = {
            "安静的", "快乐的", "元气的", "热心的", "勇敢的", "温柔的", "可爱的", "机灵的",
            "悠闲的", "认真的", "洒脱的", "爱笑的", "好奇的", "淡定的", "闪亮的", "自在的"
    };
    private static final String[] NICK_NOUNS = {
            "小熊", "小兔", "松鼠", "柠檬", "橘子", "海豚", "小鹿", "仓鼠",
            "猫咪", "考拉", "企鹅", "星星", "月亮", "云朵", "竹子", "向日葵"
    };

    private final UserMapper userMapper;
    private final JwtUtil jwtUtil;
    private final WxApiClient wxApiClient;
    private final SchoolService schoolService;
    private final ConfigService configService;
    private final ProductMapper productMapper;
    private final FavoriteMapper favoriteMapper;
    private final WantedMapper wantedMapper;
    private final ContactCipher contactCipher;
    private final String phonePepper;

    public UserService(UserMapper userMapper,
                       JwtUtil jwtUtil,
                       WxApiClient wxApiClient,
                       SchoolService schoolService,
                       ConfigService configService,
                       ProductMapper productMapper,
                       FavoriteMapper favoriteMapper,
                       WantedMapper wantedMapper,
                       ContactCipher contactCipher,
                       @Value("${cm.crypto.phone-pepper:}") String phonePepper) {
        this.userMapper = userMapper;
        this.jwtUtil = jwtUtil;
        this.wxApiClient = wxApiClient;
        this.schoolService = schoolService;
        this.configService = configService;
        this.productMapper = productMapper;
        this.favoriteMapper = favoriteMapper;
        this.wantedMapper = wantedMapper;
        this.contactCipher = contactCipher;
        this.phonePepper = phonePepper;
    }

    // ------------------------------------------------------------------ 登录

    /**
     * 微信登录（API-A01）。
     *
     * @param agreementAccepted 未勾选直接 1107，<b>不建号</b>——避免库里出现一批「从未同意协议」的账号
     */
    @Transactional
    public UserVO.LoginResult login(String code, boolean agreementAccepted) {
        if (!agreementAccepted) {
            throw new BizException(ErrorCode.AGREEMENT_NOT_ACCEPTED);
        }

        WxApiClient.WxSession session = wxApiClient.code2Session(code);
        User user = userMapper.selectByOpenid(session.openid());
        if (user == null) {
            user = createUser(session);
        }

        if (user.getStatus() != null && user.getStatus() == 1) {
            throw new BizException(ErrorCode.USER_BANNED);
        }
        if (user.getStatus() != null && user.getStatus() == 2) {
            // 注销时 openid 会被改写，正常查不到；真查到了说明数据被手工改过，不允许复用
            throw new BizException(ErrorCode.USER_BANNED);
        }

        // 历史账号/并发首登可能留下空昵称：登录时补齐，只填空值，不覆盖用户自己改过的名字
        if (user.getNickname() == null || user.getNickname().isBlank()) {
            String nickname = randomNickname();
            userMapper.updateNickname(user.getId(), nickname);
            user.setNickname(nickname);
        }

        userMapper.touchLogin(user.getId());

        // 协议版本可能升过级：不等就补写留痕（不阻断登录，用户下次进页面才看到弹窗）
        String currentVersion = currentAgreementVersion();
        if (!currentVersion.equals(user.getAgreementVersion())) {
            acceptAgreement(user.getId(), currentVersion);
            user.setAgreementVersion(currentVersion);
        }

        // 单校默认模式：新老用户登录时统一自动绑定/切回默认学校（后台开多校开关即恢复自主选校）
        if (!configService.getBool(KEY_SCHOOL_MULTI_ENABLED, false)) {
            String defaultSchoolName = configService.getString(KEY_SCHOOL_DEFAULT_NAME, DEFAULT_SCHOOL_NAME);
            School defaultSchool = schoolService.findActiveByName(defaultSchoolName);
            if (defaultSchool != null && (user.getSchoolId() == null || !defaultSchool.getId().equals(user.getSchoolId()))) {
                userMapper.updateSchool(user.getId(), defaultSchool.getId());
                user.setSchoolId(defaultSchool.getId());
            }
        }

        String token = jwtUtil.issue(user.getId(), user.getSchoolId());
        School school = user.getSchoolId() == null ? null : schoolService.requireSchool(user.getSchoolId());
        UserVO.LoginUser loginUser = new UserVO.LoginUser(
                user.getId(),
                user.getNickname(),
                user.getAvatar(),
                user.hasPhone(),
                user.getSchoolId(),
                school == null ? null : school.getName());

        return new UserVO.LoginResult(token, (int) jwtUtil.ttlSeconds(), loginUser,
                user.getSchoolId() == null);
    }

    /**
     * 首登建号。并发的两个请求会同时尝试插入，落败的一方捕获唯一键冲突后读回既有行。
     */
    private User createUser(WxApiClient.WxSession session) {
        User user = new User();
        user.setOpenid(session.openid());
        user.setUnionid(session.unionid());
        user.setNickname(randomNickname());
        user.setAvatar("");
        user.setAgreementVersion("");
        try {
            userMapper.insert(user);
            log.info("新用户注册 uid={}", user.getId());
            return user;
        } catch (DuplicateKeyException e) {
            User existing = userMapper.selectByOpenid(session.openid());
            if (existing == null) {
                throw e;
            }
            log.info("并发首登，复用既有账号 uid={}", existing.getId());
            return existing;
        }
    }

    // -------------------------------------------------------------- 当前用户

    public UserVO.Profile currentUser(Long uid) {
        User user = requireUser(uid);
        SchoolVO.Brief school = user.getSchoolId() == null ? null : schoolService.brief(user.getSchoolId());
        return new UserVO.Profile(
                user.getId(),
                user.getNickname(),
                user.getAvatar(),
                user.getPhoneTail(),
                // v1.7 资料中心联系方式（空串→null，前端判空统一）
                nullToNull(user.getWechat()),
                nullToNull(user.getQq()),
                school,
                user.hasPhone(),
                user.getCreateTime(),
                (int) userMapper.countSoldProducts(uid));
    }

    /**
     * 我的主页四格数据（P16 overview）。
     * 在售/已售出 = ct_product 状态计数；收藏 = ct_favorite 行数；求购 = 进行中的求购数。
     * {@code boughtCount} 恒为 0，仅为兼容尚未升级的旧版小程序保留字段。
     */
    public UserVO.Overview overview(Long uid) {
        requireUser(uid);
        return new UserVO.Overview(
                (int) productMapper.countOnSale(uid),
                0,
                (int) userMapper.countSoldProducts(uid),
                (int) favoriteMapper.countByUser(uid),
                wantedMapper.countActive(uid));
    }

    /**
     * 绑定手机号（微信「手机号快捷验证」）。
     *
     * <p>流程：前端 {@code button open-type=getPhoneNumber} 拿到 code →
     * 后端 {@link WxApiClient#getPhoneNumber} 换明文 → 加密落库（密文/哈希/后4位）。
     * 明文手机号只在本方法栈内短暂存在，绝不落日志。
     *
     * @throws BizException 1103 该手机号已绑定别的账号（先查 hash，再由 uk_phone_hash 兜底）
     */
    @Transactional
    public UserVO.PhoneBindResult bindPhone(Long uid, String phoneCode) {
        User user = requireUser(uid);
        if (user.hasPhone()) {
            // 已绑过：直接返回现状，不做重复解密（幂等且省一次微信调用）
            return new UserVO.PhoneBindResult(user.getPhoneTail(), false);
        }

        String phone = wxApiClient.getPhoneNumber(phoneCode);
        String phoneHash = contactCipher.hashPhone(phone, phonePepper);
        String phoneTail = ContactCipher.tailOf(phone);

        // 先查重，给出友好提示而不是靠唯一键报错
        User existing = userMapper.selectByPhoneHash(phoneHash);
        if (existing != null && !existing.getId().equals(uid)) {
            throw new BizException(ErrorCode.PHONE_ALREADY_BOUND);
        }

        try {
            userMapper.bindPhone(uid, contactCipher.encrypt(phone), phoneHash, phoneTail);
        } catch (DuplicateKeyException e) {
            // 并发绑定同一手机号：唯一键兜底
            throw new BizException(ErrorCode.PHONE_ALREADY_BOUND);
        }
        return new UserVO.PhoneBindResult(phoneTail, true);
    }

    /** 更新资料（API-A04）。昵称/头像/微信/QQ 均可空；全空等于白调，直接放行不改任何东西 */
    public void updateProfile(Long uid, String nickname, String avatar, String wechat, String qq) {
        requireUser(uid);

        String finalNickname = null;
        if (nickname != null) {
            String trimmed = nickname.trim();
            if (trimmed.isEmpty()) {
                finalNickname = DEFAULT_NICKNAME;
            } else if (trimmed.length() < 2 || trimmed.length() > 20) {
                throw BizException.paramInvalid("昵称需 2-20 个字");
            } else {
                finalNickname = trimmed;
            }
        }

        String finalAvatar = null;
        if (avatar != null && !avatar.isBlank()) {
            if (!avatar.startsWith(UPLOAD_PREFIX)) {
                throw BizException.paramInvalid("头像必须使用本系统上传的图片");
            }
            finalAvatar = avatar.trim();
        }

        // v1.7 联系方式：null 不改；"" 清空；非空按规则校验后写入
        String finalWechat = null;
        if (wechat != null) {
            String trimmed = wechat.trim();
            if (!trimmed.isEmpty()) {
                if (trimmed.length() > 64) {
                    throw BizException.paramInvalid("微信号过长");
                }
                finalWechat = trimmed;
            } else {
                finalWechat = "";
            }
        }
        String finalQq = null;
        if (qq != null) {
            String trimmed = qq.trim();
            if (!trimmed.isEmpty()) {
                if (!trimmed.matches("^\\d{5,12}$")) {
                    throw BizException.paramInvalid("请填写正确的 QQ 号");
                }
                finalQq = trimmed;
            } else {
                finalQq = "";
            }
        }

        if (finalNickname == null && finalAvatar == null && finalWechat == null && finalQq == null) {
            return;
        }
        // 只更新传了的字段：用现有值兜底，避免「只改头像把昵称清空」
        User current = userMapper.selectById(uid);
        userMapper.updateProfile(uid,
                finalNickname != null ? finalNickname : current.getNickname(),
                finalAvatar != null ? finalAvatar : current.getAvatar());
        if (finalWechat != null || finalQq != null) {
            userMapper.updateContact(uid,
                    finalWechat != null ? finalWechat : current.getWechat(),
                    finalQq != null ? finalQq : current.getQq());
        }
    }

    /** 提醒总开关（API-M 系列共用，D16 落库而非 Redis） */
    public void updateAlertEnabled(Long uid, boolean enabled) {
        requireUser(uid);
        userMapper.updateAlertEnabled(uid, enabled ? 1 : 0);
    }

    // ---------------------------------------------------------------- 注销

    /**
     * 注销账号（API-A08）。
     *
     * <p>纯信息撮合模式不再有进行中订单/结算/退款，因此只剩协议确认与在售商品下架。
     * 用户行脱敏后，商品与求购历史保留，便于对方回查。
     *
     * @param confirmText 必须精确等于「注销」，防误触与脚本误调
     */
    @Transactional
    public void deleteAccount(Long uid, String confirmText) {
        requireUser(uid);
        if (confirmText == null || !"注销".equals(confirmText.trim())) {
            throw BizException.paramInvalid("请输入「注销」以确认");
        }
        productMapper.offShelfOnSaleBySeller(uid);
        // openid 改写释放唯一键：同微信再登录会建新号，旧号数据不复活
        String anonymizedOpenid = "del_" + uid + "_" + UUID.randomUUID().toString().replace("-", "");
        userMapper.anonymize(uid, anonymizedOpenid);
        log.info("用户注销 uid={}", uid);
    }

    // ---------------------------------------------------------------- 切校

    /**
     * 切换学校（API-A05）。必须重签 token —— schoolId 在 payload 里，旧 token 换了校就不一致。
     */
    @Transactional
    public UserVO.SwitchSchoolResult switchSchool(Long uid, Integer schoolId) {
        requireUser(uid);
        School school = schoolService.requireSelectable(schoolId);

        userMapper.updateSchool(uid, schoolId);

        String token = jwtUtil.issue(uid, schoolId);
        return new UserVO.SwitchSchoolResult(token, SchoolVO.Brief.from(school), false, null);
    }

    // ---------------------------------------------------------------- 协议

    /**
     * 同意协议（API-A09）。<b>登录流程与这个接口共用本方法</b>，不允许写第二份落库逻辑。
     *
     * @param version 必须等于当前配置版本，防止前端用缓存的旧版本刷留痕
     */
    @Transactional
    public UserVO.AgreementResult acceptAgreement(Long uid, String version) {
        String currentVersion = currentAgreementVersion();
        if (version == null || !version.equals(currentVersion)) {
            throw BizException.paramInvalid("协议已更新，请刷新后重新阅读");
        }
        requireUser(uid);
        userMapper.updateAgreement(uid, currentVersion);
        return new UserVO.AgreementResult(currentVersion, java.time.LocalDateTime.now());
    }

    // ------------------------------------------------------------------ 内部

    /** 空串视为 null（ct_user 默认 ''，前端判空统一为 null） */
    private String nullToNull(String s) {
        return (s == null || s.isBlank()) ? null : s;
    }

    /** 生成随机昵称（长度 3-6 字，落在 2-20 字的昵称校验区间内） */
    private String randomNickname() {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        return NICK_ADJECTIVES[random.nextInt(NICK_ADJECTIVES.length)]
                + NICK_NOUNS[random.nextInt(NICK_NOUNS.length)];
    }

    public User requireUser(Long uid) {
        User user = userMapper.selectById(uid);
        if (user == null) {
            // token 有效但用户被物理删除：当作登录失效，前端重新登录即可
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        if (user.getStatus() != null && user.getStatus() == 2) {
            // 已注销账号：旧 token 可能还没过期（多端/Redis 黑名单故障），一律拒绝
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return user;
    }

    /** 当前协议版本；键缺失时回退 v1.0（配置类问题不该阻断登录） */
    private String currentAgreementVersion() {
        String version = configService.getString(KEY_AGREEMENT_VERSION, "v1.0");
        return version == null || version.isBlank() ? "v1.0" : version.trim();
    }
}
