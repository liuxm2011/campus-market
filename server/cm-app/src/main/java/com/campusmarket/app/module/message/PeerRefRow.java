package com.campusmarket.app.module.message;

/**
 * focusMsg 反查行（v1.6，M13）：某条消息的收件人/发件人与归属商品，Service 据此算会话对端。
 */
public class PeerRefRow {

    private Long fromUserId;
    private Long userId;
    private String bizType;
    private Long bizId;

    public Long getFromUserId() {
        return fromUserId;
    }

    public void setFromUserId(Long fromUserId) {
        this.fromUserId = fromUserId;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getBizType() {
        return bizType;
    }

    public void setBizType(String bizType) {
        this.bizType = bizType;
    }

    public Long getBizId() {
        return bizId;
    }

    public void setBizId(Long bizId) {
        this.bizId = bizId;
    }
}
