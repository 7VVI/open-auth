package com.openauth.broker.repository;

import com.openauth.broker.entity.BindToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface BindTokenRepository extends JpaRepository<BindToken, Long> {

    Optional<BindToken> findByBindToken(String bindToken);

    @Modifying
    @Transactional
    @Query("UPDATE BindToken b SET b.status = 'EXPIRED' WHERE b.status = 'ACTIVE' AND b.expireAt < :now")
    int expireOldBindTokens(LocalDateTime now);
}
