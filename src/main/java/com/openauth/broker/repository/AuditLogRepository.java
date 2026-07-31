package com.openauth.broker.repository;

import com.openauth.broker.entity.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    /**
     * 按条件分页查询审计日志 (type / appId / keyword 均可为空)
     * appId 匹配 sourceAppId 或 targetAppId
     */
    @Query("SELECT a FROM AuditLog a WHERE " +
           "(:type IS NULL OR a.type = :type) AND " +
           "(:appId IS NULL OR a.sourceAppId = :appId OR a.targetAppId = :appId) AND " +
           "(:keyword IS NULL OR a.action LIKE %:keyword% OR a.sourceUserId LIKE %:keyword% OR a.targetUserId LIKE %:keyword%) " +
           "ORDER BY a.id DESC")
    Page<AuditLog> search(@Param("type") String type,
                          @Param("appId") String appId,
                          @Param("keyword") String keyword,
                          Pageable pageable);
}
