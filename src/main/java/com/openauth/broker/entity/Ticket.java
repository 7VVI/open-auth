package com.openauth.broker.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;

import java.time.LocalDateTime;

/**
 * Ticket 实体
 * 源系统后端调用 Broker 生成的临时凭证，用于证明用户身份
 * 类似企业微信的 jsapi_ticket 模式：源系统后端先获取 ticket，再用 ticket 重定向用户到 Broker
 *
 * 有效期 5 分钟，一次性使用
 */
@Data
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "sso_ticket")
public class Ticket {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Ticket 值 (UUID)
     */
    @Column(nullable = false, unique = true, length = 128)
    private String ticket;

    /**
     * 源系统应用ID (生成此 ticket 的应用)
     */
    @Column(nullable = false, length = 64)
    private String sourceAppId;

    /**
     * 用户在源系统中的唯一标识
     */
    @Column(nullable = false, length = 128)
    private String sourceUserId;

    /**
     * 目标系统应用ID
     */
    @Column(nullable = false, length = 64)
    private String targetAppId;

    /**
     * 状态参数 (透传给目标系统)
     */
    @Column(length = 512)
    private String state;

    /**
     * 状态: ACTIVE, USED, EXPIRED
     */
    @Column(nullable = false, length = 16)
    private String status;

    /**
     * 过期时间
     */
    @Column(nullable = false)
    private LocalDateTime expireAt;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public boolean isExpired() {
        return LocalDateTime.now().isAfter(expireAt);
    }

    public boolean isUsable() {
        return "ACTIVE".equals(status) && !isExpired();
    }
}
