package com.openauth.broker.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;

import java.time.LocalDateTime;

/**
 * 注册应用实体
 * 每个接入 Broker 的系统都需要注册为一个 App
 */
@Data
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "broker_app")
public class App {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * 应用唯一标识 (类似企业微信的 corpId/agentId)
     */
    @Column(nullable = false, unique = true, length = 64)
    private String appId;

    /**
     * 应用密钥 (用于服务端调用验证)
     */
    @Column(nullable = false, length = 128)
    private String appSecret;

    /**
     * 应用名称
     */
    @Column(nullable = false, length = 128)
    private String appName;

    /**
     * 授权回调地址 (接收授权码的地址)
     */
    @Column(nullable = false, length = 512)
    private String callbackUrl;

    /**
     * 绑定登录地址 (用户首次授权时 Broker 重定向到此页面完成登录绑定)
     */
    @Column(length = 512)
    private String bindUrl;

    /**
     * 应用主页地址
     */
    @Column(length = 512)
    private String homeUrl;

    /**
     * 应用描述
     */
    @Column(length = 1024)
    private String description;

    /**
     * 是否启用
     */
    @Builder.Default
    @Column(nullable = false)
    private Boolean enabled = true;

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
