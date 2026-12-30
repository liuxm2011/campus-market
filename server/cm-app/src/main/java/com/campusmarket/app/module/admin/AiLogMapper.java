package com.campusmarket.app.module.admin;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;

/**
 * AI 调用日志（成本与失败率审计）。
 *
 * <p>降级调用（耗时 0 的规则模板兜底）也记一条 {@code fallback=1}——
 * 没有降级样本就无法回答「AI 到底管不管用」这个运营问题。
 */
@Mapper
public interface AiLogMapper {

    @Insert("""
            INSERT INTO ct_ai_log (user_id, scene, model, cost_ms, success, fallback, fail_reason, send_date)
            VALUES (#{userId}, #{scene}, #{model}, #{costMs}, #{success}, #{fallback}, #{failReason}, #{sendDate})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(AiLog log);

    /** 单用户当日调用数（限额 20 次/日依据） */
    @Select("""
            SELECT COUNT(*) FROM ct_ai_log
            WHERE user_id = #{userId} AND scene = #{scene} AND send_date = #{date}
            """)
    int countToday(@Param("userId") Long userId, @Param("scene") int scene, @Param("date") LocalDate date);
}
