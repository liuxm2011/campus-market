package com.campusmarket.app.module.wanted;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 联系方式查看留痕（{@code ct_contact_view}）。
 *
 * <p>纯信息撮合模式下只剩求购场景（{@code biz_type = WANTED}）：用户查看求购发布者
 * 的联系方式时落一条留痕，用于频控统计与争议举证。商品详情页的联系方式查看走
 * {@code mk.product.contact.daily.limit} 的 Redis 频控，不写本表。
 */
@Mapper
public interface ContactViewLogMapper {

    @Insert("""
            INSERT INTO ct_contact_view (biz_type, biz_id, viewer_id, viewed_id)
            VALUES (#{bizType}, #{bizId}, #{viewerId}, #{viewedId})
            """)
    int insert(@Param("bizType") String bizType,
               @Param("bizId") Long bizId,
               @Param("viewerId") Long viewerId,
               @Param("viewedId") Long viewedId);
}
