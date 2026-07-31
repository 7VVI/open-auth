package com.openauth.broker.repository;

import com.openauth.broker.entity.AuthCode;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface AuthCodeRepository extends JpaRepository<AuthCode, Long> {

    Optional<AuthCode> findByCode(String code);

    /**
     * 清理过期的授权码
     */
    @Modifying
    @Transactional
    @Query("UPDATE AuthCode a SET a.status = 'EXPIRED' WHERE a.status = 'ACTIVE' AND a.expireAt < :now")
    int expireOldCodes(LocalDateTime now);
}
