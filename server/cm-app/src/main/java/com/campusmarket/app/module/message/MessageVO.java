package com.campusmarket.app.module.message;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 消息域响应体。字段名与接口说明书 §4.10 逐字对齐。
 *
 * <p>{@code total}、{@code unreadTotal} 一律 {@code int}（全局 Long→String 会把计数变字符串）。
 */
public final class MessageVO {

    private MessageVO() {
    }

    // ---------------------------------------------------------------- M01 列表

    /**
     * @param targetPath 跳转路径；失效目标为 null（前端只展示文案不跳转）
     */
    public record Item(String id, String type, String title, String content,
                       String bizType, String bizId, String targetPath,
                       boolean isRead, LocalDateTime createdAt) {
    }

    public record Page(List<Item> list, String nextCursor, boolean hasMore) {
    }

    // ---------------------------------------------------------------- M02 未读数

    /**
     * @param total  未读总数（>99 前端显示 99+）
     * @param byType 各类型未读数，键为大写类型名（TRADE/SYSTEM/ALERT）
     */
    public record UnreadCount(int total, Map<String, Integer> byType) {
    }

    // ---------------------------------------------------------------- M03 单条已读

    public record ReadResult(int unreadTotal) {
    }

    // ---------------------------------------------------------------- 私密留言（v1.5）

    /**
     * 单条留言（商品详情内嵌线程）。
     *
     * @param id       消息 ID（回复时回传）
     * @param fromUserId 发送方 ID（前端用于判断气泡左右：等于当前用户即「我」）
     * @param isMine   是否本人发出（服务端算好，前端不用再判）
     */
    public record ProductItem(String id, Long fromUserId, String content,
                              boolean isMine, boolean isRead, LocalDateTime createdAt) {
    }

    /** 某商品下双方留言线程（时间正序，天然成对话流） */
    public record ProductThread(List<ProductItem> list, int unread) {
    }

    // ---------------------------------------------------------------- 私密留言·会话列表（v1.6）

    /**
     * 会话列表项（按对端分组）。
     *
     * @param peerId      对端用户 ID
     * @param peerNick    对端昵称
     * @param peerAvatar  对端头像（相对路径，前端补域名）
     * @param lastContent 对端最近一条留言内容
     * @param lastTime    最近一条时间
     * @param unread      该会话内我收到的未读条数
     */
    public record Session(Long peerId, String peerNick, String peerAvatar,
                          String lastContent, LocalDateTime lastTime, int unread) {
    }

    /**
     * 会话列表响应。
     *
     * @param focusPeerId 消息中心跳入定位：focusMsgId 反查出的会话对端；无 focusMsgId 或消息非本人时为 null
     */
    public record SessionList(List<Session> list, Long focusPeerId) {
    }
}
