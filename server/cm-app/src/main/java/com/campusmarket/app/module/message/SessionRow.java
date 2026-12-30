package com.campusmarket.app.module.message;

import java.time.LocalDateTime;

/**
 * 会话列表行（v1.6，M13）：按对端分组后的最近一条内容、最后时间与我对端未读数。
 */
public class SessionRow {

    private Long peerId;
    private String lastContent;
    private LocalDateTime lastTime;
    private int unread;

    public Long getPeerId() {
        return peerId;
    }

    public void setPeerId(Long peerId) {
        this.peerId = peerId;
    }

    public String getLastContent() {
        return lastContent;
    }

    public void setLastContent(String lastContent) {
        this.lastContent = lastContent;
    }

    public LocalDateTime getLastTime() {
        return lastTime;
    }

    public void setLastTime(LocalDateTime lastTime) {
        this.lastTime = lastTime;
    }

    public int getUnread() {
        return unread;
    }

    public void setUnread(int unread) {
        this.unread = unread;
    }
}
