package com.openauth.broker.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;

import java.time.LocalDateTime;

/**
 * BindToken 实体
 * 当用户首次 SSO 未绑定时，Broker 生成 bind_token 并重定向到目标系统的登录页
 * 目标系统完成用户认证后，凭此 bind_token 回调 Broker 建立绑定关系
 *
 * 有效期 10 分钟（用户需要在目标系统完成登录），一次性使用
 */
@Data
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "bind_token")
public class BindToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * BindToken 值 (UUID)
     */
    @Column(nullable = false, unique = true, length = 128)
    private String bindToken;

    /**
     * 源系统应用ID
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
     * 状态参数 (透传)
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
