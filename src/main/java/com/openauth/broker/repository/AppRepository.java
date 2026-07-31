package com.openauth.broker.repository;

import com.openauth.broker.entity.App;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface AppRepository extends JpaRepository<App, Long> {

    Optional<App> findByAppId(String appId);

    Optional<App> findByAppIdAndAppSecret(String appId, String appSecret);

    boolean existsByAppId(String appId);
}
