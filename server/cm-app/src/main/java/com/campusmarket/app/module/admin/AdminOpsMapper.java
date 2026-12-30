package com.campusmarket.app.module.admin;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 管理端业务域读写（AD12~AD17、AD29~AD31、AD34~AD35）。
 *
 * <p><b>数据范围在 SQL 里拼</b>：{@code schoolId != null} 时（校级管理员）自动追加过滤，
 * 全平台管理员传 null。不允许 Service 层二次过滤——口径只留一处。
 *
 * <p>纯信息撮合模式：平台不经手资金，本 Mapper 只保留商品、求购、看板三块。
 */
@Mapper
public interface AdminOpsMapper {

    // ---------------------------------------------------------------- 商品 AD12~AD17

    @Select("""
            <script>
            SELECT p.id, p.school_id, p.category_id, p.title, p.price, p.cond_level, p.cover_url,
                   p.status, p.status_reason, p.view_count, p.favorite_count, p.create_time,
                   u.nickname AS seller_nickname,
                   c.name AS category_name,
                   s.name AS school_name
            FROM ct_product p
            JOIN ct_user u ON u.id = p.seller_id
            LEFT JOIN ct_category c ON c.id = p.category_id
            LEFT JOIN ct_school s ON s.id = p.school_id
            <where>
              <if test="schoolId != null"> AND p.school_id = #{schoolId} </if>
              <if test="categoryId != null"> AND p.category_id = #{categoryId} </if>
              <if test="status != null"> AND p.status = #{status} </if>
              <if test="kw != null and kw != ''"> AND p.title LIKE CONCAT('%', #{kw}, '%') </if>
              <if test="sellerId != null"> AND p.seller_id = #{sellerId} </if>
            </where>
            ORDER BY p.create_time DESC, p.id DESC
            LIMIT #{fetch} OFFSET #{offset}
            </script>
            """)
    List<Map<String, Object>> selectProducts(@Param("schoolId") Integer schoolId,
                                             @Param("categoryId") Integer categoryId,
                                             @Param("status") Integer status,
                                             @Param("kw") String kw,
                                             @Param("sellerId") Long sellerId,
                                             @Param("fetch") int fetch,
                                             @Param("offset") int offset);

    @Select("""
            <script>
            SELECT COUNT(*) FROM ct_product p
            <where>
              <if test="schoolId != null"> AND p.school_id = #{schoolId} </if>
              <if test="categoryId != null"> AND p.category_id = #{categoryId} </if>
              <if test="status != null"> AND p.status = #{status} </if>
              <if test="kw != null and kw != ''"> AND p.title LIKE CONCAT('%', #{kw}, '%') </if>
              <if test="sellerId != null"> AND p.seller_id = #{sellerId} </if>
            </where>
            </script>
            """)
    int countProducts(@Param("schoolId") Integer schoolId, @Param("categoryId") Integer categoryId,
                      @Param("status") Integer status, @Param("kw") String kw,
                      @Param("sellerId") Long sellerId);

    @Select("""
            SELECT p.id, p.school_id, p.category_id, p.title, p.description, p.price, p.orig_price,
                   p.cond_level, p.delivery_type, p.meet_place, p.status, p.status_reason,
                   p.view_count, p.favorite_count, p.create_time,
                   u.nickname AS seller_nickname, c.name AS category_name, s.name AS school_name
            FROM ct_product p
            JOIN ct_user u ON u.id = p.seller_id
            LEFT JOIN ct_category c ON c.id = p.category_id
            LEFT JOIN ct_school s ON s.id = p.school_id
            WHERE p.id = #{id}
            """)
    Map<String, Object> selectProductDetail(@Param("id") Long id);

    @Select("SELECT url FROM ct_product_image WHERE product_id = #{id} ORDER BY sort")
    List<String> selectProductImages(@Param("id") Long id);

    /** 审核/强下架/恢复：CAS 防并发（两个管理员同时操作） */
    @Update("""
            UPDATE ct_product
            SET status = #{to}, status_reason = #{reason}
            WHERE id = #{id} AND status = #{from}
            """)
    int casProductStatus(@Param("id") Long id, @Param("from") int from, @Param("to") int to,
                         @Param("reason") String reason);

    // ---------------------------------------------------------------- 求购 AD29~AD31

    @Select("""
            <script>
            SELECT w.id, w.school_id, w.user_id, w.title, w.budget_min, w.budget_max, w.status,
                   w.view_count, w.contact_count, w.create_time, w.expire_time,
                   u.nickname AS publisher_nickname, c.name AS category_name,
                   s.name AS school_name
            FROM ct_wanted w
            JOIN ct_user u ON u.id = w.user_id
            LEFT JOIN ct_category c ON c.id = w.category_id
            LEFT JOIN ct_school s ON s.id = w.school_id
            <where>
              <if test="schoolId != null"> AND w.school_id = #{schoolId} </if>
              <if test="status != null"> AND w.status = #{status} </if>
              <if test="kw != null and kw != ''"> AND w.title LIKE CONCAT('%', #{kw}, '%') </if>
            </where>
            ORDER BY w.create_time DESC, w.id DESC
            LIMIT #{fetch} OFFSET #{offset}
            </script>
            """)
    List<Map<String, Object>> selectWanted(@Param("schoolId") Integer schoolId,
                                           @Param("status") Integer status,
                                           @Param("kw") String kw,
                                           @Param("fetch") int fetch,
                                           @Param("offset") int offset);

    /** 过滤条件全部落在 ct_wanted 上，与 countProducts 一致无需 join */
    @Select("""
            <script>
            SELECT COUNT(*) FROM ct_wanted w
            <where>
              <if test="schoolId != null"> AND w.school_id = #{schoolId} </if>
              <if test="status != null"> AND w.status = #{status} </if>
              <if test="kw != null and kw != ''"> AND w.title LIKE CONCAT('%', #{kw}, '%') </if>
            </where>
            </script>
            """)
    int countWanted(@Param("schoolId") Integer schoolId, @Param("status") Integer status, @Param("kw") String kw);

    /** school_id 供 Service 层点操作的数据范围校验（requireWantedInScope）反查使用 */
    @Select("""
            SELECT w.id, w.school_id, w.title, w.description, w.budget_min, w.budget_max, w.status, w.view_count,
                   w.contact_count, w.create_time, w.expire_time,
                   u.nickname AS publisher_nickname, c.name AS category_name
            FROM ct_wanted w
            JOIN ct_user u ON u.id = w.user_id
            LEFT JOIN ct_category c ON c.id = w.category_id
            WHERE w.id = #{id}
            """)
    Map<String, Object> selectWantedDetail(@Param("id") Long id);

    /** 求购强制下架：0有效 → 4违规下架 */
    @Update("UPDATE ct_wanted SET status = 4, close_reason = #{reason} WHERE id = #{id} AND status = 0")
    int casOffShelfWanted(@Param("id") Long id, @Param("reason") String reason);

    // ---------------------------------------------------------------- 看板 AD34/AD35
    // 数据范围：schoolId 非 null（校级）时过滤，null（全平台）不过滤——与列表口径一致

    /** 新增商品数：排除已删除（status=5），口径与列表默认一致 */
    @Select("""
            <script>
            SELECT COUNT(*) FROM ct_product
            WHERE create_time >= #{since} AND status &lt;&gt; 5
              <if test="schoolId != null"> AND school_id = #{schoolId} </if>
            </script>
            """)
    int countProductsSince(@Param("schoolId") Integer schoolId, @Param("since") LocalDateTime since);

    @Select("""
            <script>
            SELECT COUNT(*) FROM ct_user
            WHERE create_time >= #{since}
              <if test="schoolId != null"> AND school_id = #{schoolId} </if>
            </script>
            """)
    int countNewUsersSince(@Param("schoolId") Integer schoolId, @Param("since") LocalDateTime since);

    /** 新增求购数：排除已删除口径（求购无删除态，全部计入） */
    @Select("""
            <script>
            SELECT COUNT(*) FROM ct_wanted
            WHERE create_time >= #{since}
              <if test="schoolId != null"> AND school_id = #{schoolId} </if>
            </script>
            """)
    int countWantedSince(@Param("schoolId") Integer schoolId, @Param("since") LocalDateTime since);

    /** 站内消息量：ct_message 无 school_id，经接收人 ct_user.school_id 过滤 */
    @Select("""
            <script>
            SELECT COUNT(*) FROM ct_message m
            JOIN ct_user u ON u.id = m.user_id
            WHERE m.create_time >= #{since}
              <if test="schoolId != null"> AND u.school_id = #{schoolId} </if>
            </script>
            """)
    int countMessagesSince(@Param("schoolId") Integer schoolId, @Param("since") LocalDateTime since);

    @Select("""
            <script>
            SELECT COUNT(*) FROM ct_product WHERE status = 0
              <if test="schoolId != null"> AND school_id = #{schoolId} </if>
            </script>
            """)
    int countOnSaleProducts(@Param("schoolId") Integer schoolId);

    /** 待办：已下架待审商品（status=1，抽检/恢复入口） */
    @Select("""
            <script>
            SELECT COUNT(*) FROM ct_product WHERE status = 1
              <if test="schoolId != null"> AND school_id = #{schoolId} </if>
            </script>
            """)
    int countPendingProducts(@Param("schoolId") Integer schoolId);

    /** 趋势折线：商品新增按天分组 */
    @Select("""
            <script>
            SELECT DATE(create_time) AS d, COUNT(*) AS cnt
            FROM ct_product
            WHERE create_time >= #{since} AND status &lt;&gt; 5
              <if test="schoolId != null"> AND school_id = #{schoolId} </if>
            GROUP BY DATE(create_time)
            ORDER BY d
            </script>
            """)
    List<Map<String, Object>> productTrendSince(@Param("schoolId") Integer schoolId,
                                                @Param("since") LocalDateTime since);

    /** 趋势折线：用户新增按天分组 */
    @Select("""
            <script>
            SELECT DATE(create_time) AS d, COUNT(*) AS cnt
            FROM ct_user
            WHERE create_time >= #{since}
              <if test="schoolId != null"> AND school_id = #{schoolId} </if>
            GROUP BY DATE(create_time)
            ORDER BY d
            </script>
            """)
    List<Map<String, Object>> userTrendSince(@Param("schoolId") Integer schoolId, @Param("since") LocalDateTime since);

    /** 趋势折线：求购新增按天分组 */
    @Select("""
            <script>
            SELECT DATE(create_time) AS d, COUNT(*) AS cnt
            FROM ct_wanted
            WHERE create_time >= #{since}
              <if test="schoolId != null"> AND school_id = #{schoolId} </if>
            GROUP BY DATE(create_time)
            ORDER BY d
            </script>
            """)
    List<Map<String, Object>> wantedTrendSince(@Param("schoolId") Integer schoolId,
                                               @Param("since") LocalDateTime since);
}
