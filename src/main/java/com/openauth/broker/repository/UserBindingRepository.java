package com.openauth.broker.repository;

import com.openauth.broker.entity.UserBinding;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserBindingRepository extends JpaRepository<UserBinding, Long> {

    /**
     * 查找用户在某个源系统到目标系统的绑定关系
     */
    Optional<UserBinding> findBySourceAppIdAndSourceUserIdAndTargetAppIdAndStatus(
            String sourceAppId, String sourceUserId, String targetAppId, String status);

    /**
     * 查找用户在源系统的所有绑定
     */
    List<UserBinding> findBySourceAppIdAndSourceUserId(String sourceAppId, String sourceUserId);

    /**
     * 查找目标系统某用户的所有绑定
     */
    List<UserBinding> findByTargetAppIdAndTargetUserId(String targetAppId, String targetUserId);

    /**
     * 查找与某应用相关的全部绑定 (作为源系统或目标系统)
     */
    @Query("SELECT b FROM UserBinding b WHERE b.sourceAppId = :appId OR b.targetAppId = :appId ORDER BY b.id DESC")
    List<UserBinding> findByApp(@Param("appId") String appId);
}
