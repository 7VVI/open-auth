package com.openauth.broker.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;

import java.time.LocalDateTime;

/**
 * 用户账号绑定关系
 * 记录用户在源系统和目标系统之间的账号绑定关系
 * 类似企业微信中: 企业微信用户 <-> 第三方应用用户 的绑定
 */
@Data
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "user_binding",
       uniqueConstraints = @UniqueConstraint(
           columnNames = {"sourceAppId", "sourceUserId", "targetAppId"}
       ))
public class UserBinding {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * 源系统应用ID (发起SSO的系统)
     */
    @Column(nullable = false, length = 64)
    private String sourceAppId;

    /**
     * 用户在源系统中的唯一标识
     */
    @Column(nullable = false, length = 128)
    private String sourceUserId;

    /**
     * 目标系统应用ID (被SSO跳转到的系统)
     */
    @Column(nullable = false, length = 64)
    private String targetAppId;

    /**
     * 用户在目标系统中的唯一标识 (通过绑定登录获得)
     */
    @Column(nullable = false, length = 128)
    private String targetUserId;

    /**
     * 绑定时的额外信息 (JSON格式, 如用户昵称等)
     */
    @Column(length = 2048)
    private String extraInfo;

    /**
     * 绑定状态: ACTIVE, DISABLED
     */
    @Builder.Default
    @Column(nullable = false, length = 16)
    private String status = "ACTIVE";

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
