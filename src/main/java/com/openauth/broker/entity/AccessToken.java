package com.openauth.broker.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;

import java.time.LocalDateTime;

/**
 * Access Token 实体
 * 目标系统通过 code 换取 token 后, 可凭 token 获取用户信息
 */
@Data
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "access_token")
public class AccessToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Token 值
     */
    @Column(nullable = false, unique = true, length = 128)
    private String token;

    /**
     * 目标系统应用ID
     */
    @Column(nullable = false, length = 64)
    private String appId;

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
     * 用户在目标系统的ID
     */
    @Column(nullable = false, length = 128)
    private String targetUserId;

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
}
