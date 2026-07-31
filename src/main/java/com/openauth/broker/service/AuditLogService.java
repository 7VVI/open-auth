package com.openauth.broker.service;

import com.openauth.broker.entity.AuditLog;
import com.openauth.broker.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 审计日志服务
 * 记录采用独立事务(REQUIRES_NEW), 保证即使业务事务回滚, 审计记录也能落库
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;

    /**
     * 记录一条审计日志 (独立事务, 异常不影响主流程)
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(AuditLog logEntry) {
        try {
            auditLogRepository.save(logEntry);
        } catch (Exception e) {
            log.warn("写入审计日志失败: {}", e.getMessage());
        }
    }

    /**
     * 便捷记录方法
     */
    public void log(String type, String action, String result,
                    String sourceAppId, String sourceUserId,
                    String targetAppId, String targetUserId,
                    String ip, String detail) {
        record(AuditLog.builder()
                .type(type)
                .action(action)
                .result(result)
                .sourceAppId(sourceAppId)
                .sourceUserId(sourceUserId)
                .targetAppId(targetAppId)
                .targetUserId(targetUserId)
                .ip(ip)
                .detail(detail)
                .build());
    }

    /**
     * 分页查询 (空串按 null 处理)
     */
    @Transactional(readOnly = true)
    public Page<AuditLog> search(String type, String appId, String keyword, int page, int size) {
        return auditLogRepository.search(
                blankToNull(type), blankToNull(appId), blankToNull(keyword),
                PageRequest.of(page, size));
    }

    private String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s;
    }
}
