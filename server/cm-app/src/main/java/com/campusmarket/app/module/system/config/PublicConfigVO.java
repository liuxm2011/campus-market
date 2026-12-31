package com.campusmarket.app.module.system.config;

import com.campusmarket.app.module.system.school.SchoolVO;

/**
 * 客户端公共配置（GET /configs/public 的响应体）。
 *
 * <p>字段与 document/api/openapi.yaml 的 {@code PublicConfig} 严格一一对应，不允许多返。
 * 原则：**前端不硬编码任何业务常量**——协议版本、有效期全由这里下发，
 * 否则改配置就得发版（小程序发版还要审核，最快 1 天）。
 *
 * @param contactPhone       客服电话
 * @param contactEmail       客服邮箱
 * @param agreementVersion   协议版本；与用户 ct_user.agreement_version 不一致时需重新同意
 * @param agreementUrl       用户协议地址
 * @param privacyUrl         隐私政策地址
 * @param aiEnabled          AI 发布助手总开关（关闭后前端隐藏入口，不是点了报错）
 * @param wantedExpireDays   求购有效期天数
 * @param multiSchoolEnabled 是否开启多校选择（false=单校默认模式）
 * @param defaultSchool      单校模式默认学校（未查到时为 null）
 */
public record PublicConfigVO(
        String contactPhone,
        String contactEmail,
        String agreementVersion,
        String agreementUrl,
        String privacyUrl,
        boolean aiEnabled,
        int wantedExpireDays,
        boolean multiSchoolEnabled,
        SchoolVO.Brief defaultSchool
) {

    public static PublicConfigVO from(ConfigService config) {
        return from(config, null);
    }

    public static PublicConfigVO from(ConfigService config, SchoolVO.Brief defaultSchool) {
        return new PublicConfigVO(
                config.getString("mk.support.phone", ""),
                config.getString("mk.support.email", ""),
                config.getString("mk.site.agreement.version", "v1.0"),
                config.getString("mk.site.agreement.url", ""),
                config.getString("mk.site.privacy.url", ""),
                config.getBool("mk.ai.enabled", false),
                config.getInt("mk.wanted.expire.days", 15),
                config.getBool("mk.school.multi_enabled", false),
                defaultSchool
        );
    }
}
