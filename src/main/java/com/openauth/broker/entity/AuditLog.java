package com.openauth.broker.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;

import java.time.LocalDateTime;

/**
 * 审计日志
 * 记录 SSO 流程与后台管理的关键操作, 供审计追溯
 */
@Data
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "audit_log", indexes = {
        @Index(name = "idx_audit_type", columnList = "type"),
        @Index(name = "idx_audit_created", columnList = "createdAt")
})
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * 事件类型:
     * TICKET_CREATE / SSO_AUTHORIZE / BIND_CONFIRM / TOKEN_EXCHANGE
     * APP_REGISTER / APP_UPDATE / APP_DELETE / APP_TOGGLE / SECRET_RESET
     * BINDING_UNBIND / BINDING_REBIND / ADMIN_LOGIN
     */
    @Column(nullable = false, length = 32)
    private String type;

    /**
     * 事件摘要 (人类可读)
     */
    @Column(nullable = false, length = 256)
    private String action;

    /**
     * 结果: SUCCESS / FAIL
     */
    @Column(nullable = false, length = 16)
    private String result;

    @Column(length = 64)
    private String sourceAppId;

    @Column(length = 128)
    private String sourceUserId;

    @Column(length = 64)
    private String targetAppId;

    @Column(length = 128)
    private String targetUserId;

    /**
     * 操作来源 IP
     */
    @Column(length = 64)
    private String ip;

    /**
     * 详细信息 (失败原因等)
     */
    @Column(length = 512)
    private String detail;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
