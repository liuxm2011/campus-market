package com.campusmarket.app.module.system.user;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface UserMapper {

    String COLUMNS = """
            id, openid, unionid, nickname, avatar, school_id, phone_cipher, phone_hash, phone_tail,
            wechat, qq,
            status, alert_enabled, agreement_version, agreement_time, last_login_time, create_time, update_time
            """;

    @Select("SELECT " + COLUMNS + " FROM ct_user WHERE openid = #{openid}")
    User selectByOpenid(@Param("openid") String openid);

    @Select("SELECT " + COLUMNS + " FROM ct_user WHERE id = #{id}")
    User selectById(@Param("id") Long id);

    /** 批量取用户基础信息（会话列表对端昵称/头像用；只查三列） */
    @Select("""
            <script>
            SELECT id, nickname, avatar FROM ct_user
            WHERE id IN
            <foreach collection="ids" item="id" open="(" separator="," close=")">
                #{id}
            </foreach>
            </script>
            """)
    List<User> selectBriefByIds(@Param("ids") List<Long> ids);

    /** v1.3 真用户门槛：只查手机号绑定状态（轻量，发布/下单热路径用） */
    @Select("SELECT phone_hash FROM ct_user WHERE id = #{id}")
    String selectPhoneHash(@Param("id") Long id);

    /**
     * 首登建号。<b>不带 phone_*</b>：手机号是后续可选动作，建号时不该出现空串占位
     * （{@code uk_phone_hash} 是唯一索引，空串会导致第二个用户撞键）。
     */
    @Insert("""
            INSERT INTO ct_user (openid, unionid, nickname, avatar, status, alert_enabled,
                                 agreement_version, agreement_time, last_login_time)
            VALUES (#{openid}, #{unionid}, #{nickname}, #{avatar}, 0, 1,
                    #{agreementVersion}, #{agreementTime}, #{lastLoginTime})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(User user);

    @Update("UPDATE ct_user SET last_login_time = NOW() WHERE id = #{uid}")
    int touchLogin(@Param("uid") Long uid);

    /** 协议留痕：版本号 + 时间一起写，只留一处代码（登录与 POST /user/agreement 共用） */
    @Update("UPDATE ct_user SET agreement_version = #{version}, agreement_time = NOW() WHERE id = #{uid}")
    int updateAgreement(@Param("uid") Long uid, @Param("version") String version);

    /** 仅更新昵称：首登自动生成/空昵称补齐用，不碰头像与其他资料 */
    @Update("UPDATE ct_user SET nickname = #{nickname} WHERE id = #{uid}")
    int updateNickname(@Param("uid") Long uid, @Param("nickname") String nickname);

    @Update("UPDATE ct_user SET school_id = #{schoolId} WHERE id = #{uid}")
    int updateSchool(@Param("uid") Long uid, @Param("schoolId") Integer schoolId);

    @Update("""
            UPDATE ct_user
            SET nickname = #{nickname}, avatar = #{avatar}
            WHERE id = #{uid}
            """)
    int updateProfile(@Param("uid") Long uid,
                      @Param("nickname") String nickname,
                      @Param("avatar") String avatar);

    /**
     * 更新资料中心联系方式（v1.7）：发布/编辑商品时同步写回；null 不改（保持原值）。
     * 手机号不动（绑定手机号独立于 wechat/qq）。
     */
    @Update("""
            <script>
            UPDATE ct_user
            <set>
                <if test="wechat != null">wechat = #{wechat},</if>
                <if test="qq != null">qq = #{qq},</if>
            </set>
            WHERE id = #{uid}
            </script>
            """)
    int updateContact(@Param("uid") Long uid,
                      @Param("wechat") String wechat,
                      @Param("qq") String qq);

    @Update("UPDATE ct_user SET alert_enabled = #{enabled} WHERE id = #{uid}")
    int updateAlertEnabled(@Param("uid") Long uid, @Param("enabled") int enabled);

    /** 按手机号哈希查用户（绑定前查重：该手机号是否已绑到别的账号） */
    @Select("SELECT " + COLUMNS + " FROM ct_user WHERE phone_hash = #{phoneHash} LIMIT 1")
    User selectByPhoneHash(@Param("phoneHash") String phoneHash);

    /**
     * 绑定手机号。三字段一起写：密文 + 哈希 + 后 4 位。
     * {@code uk_phone_hash} 唯一索引兜底——并发两个请求绑同一手机号时，落败方抛 1062。
     */
    @Update("""
            UPDATE ct_user
            SET phone_cipher = #{phoneCipher}, phone_hash = #{phoneHash}, phone_tail = #{phoneTail}
            WHERE id = #{uid}
            """)
    int bindPhone(@Param("uid") Long uid,
                  @Param("phoneCipher") byte[] phoneCipher,
                  @Param("phoneHash") String phoneHash,
                  @Param("phoneTail") String phoneTail);

    /**
     * 已售出商品数（{@code ct_product.status=3}）。纯信息撮合模式下没有订单，
     * 卖出量按卖家手动标记的「已售出」商品计数。
     */
    @Select("SELECT COUNT(*) FROM ct_product WHERE seller_id = #{uid} AND status = 3")
    long countSoldProducts(@Param("uid") Long uid);

    /**
     * 注销账号（API-A08）：openid 改写释放唯一键，个人信息脱敏，状态置 2。
     *
     * <p>只动用户行，商品/订单/结算行一律保留（法定留存，且对方历史订单要能正常展示）。
     * {@code phone_*} 置 NULL 而不是空串——{@code uk_phone_hash} 是唯一索引，空串会让
     * 第二个注销用户撞键。
     */
    @Update("""
            UPDATE ct_user
            SET openid = #{openid},
                nickname = '已注销用户',
                avatar = '',
                wechat = '',
                qq = '',
                phone_cipher = NULL,
                phone_hash = NULL,
                phone_tail = NULL,
                status = 2
            WHERE id = #{uid}
            """)
    int anonymize(@Param("uid") Long uid, @Param("openid") String openid);
}
