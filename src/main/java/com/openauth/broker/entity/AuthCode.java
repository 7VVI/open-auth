package com.openauth.broker.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;

import java.time.LocalDateTime;

/**
 * 授权码实体
 * 临时授权码, 用于 OAuth 授权码模式中的 code 交换
 * 类似企业微信 OAuth 流程中的 code 参数
 */
@Data
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "auth_code")
public class AuthCode {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * 授权码 (一次性使用)
     */
    @Column(nullable = false, unique = true, length = 128)
    private String code;

    /**
     * 源系统应用ID
     */
    @Column(nullable = false, length = 64)
    private String sourceAppId;

    /**
     * 用户在源系统的ID
     */
    @Column(nullable = false, length = 128)
    private String sourceUserId;

    /**
     * 目标系统应用ID
     */
    @Column(nullable = false, length = 64)
    private String targetAppId;

    /**
     * 用户在目标系统的ID (绑定后的)
     */
    @Column(nullable = false, length = 128)
    private String targetUserId;

    /**
     * 授权码状态: ACTIVE, USED, EXPIRED
     */
    @Builder.Default
    @Column(nullable = false, length = 16)
    private String status = "ACTIVE";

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

    /**
     * 判断是否过期
     */
    public boolean isExpired() {
        return LocalDateTime.now().isAfter(expireAt);
    }

    /**
     * 判断是否可用
     */
    public boolean isUsable() {
        return "ACTIVE".equals(status) && !isExpired();
    }
}
