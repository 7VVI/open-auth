package com.openauth.broker.service;

import com.openauth.broker.dto.AppRegisterRequest;
import com.openauth.broker.entity.App;
import com.openauth.broker.repository.AppRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AppService {

    private final AppRepository appRepository;

    /**
     * 注册新应用
     */
    public App registerApp(AppRegisterRequest request) {
        if (appRepository.existsByAppId(request.getAppId())) {
            throw new IllegalArgumentException("应用ID已存在: " + request.getAppId());
        }

        App app = App.builder()
                .appId(request.getAppId())
                .appSecret(generateAppSecret())
                .appName(request.getAppName())
                .callbackUrl(request.getCallbackUrl())
                .bindUrl(request.getBindUrl())
                .homeUrl(request.getHomeUrl())
                .description(request.getDescription())
                .enabled(true)
                .build();

        app = appRepository.save(app);
        log.info("注册新应用: appId={}, appName={}", app.getAppId(), app.getAppName());
        return app;
    }

    /**
     * 验证应用身份
     */
    public Optional<App> authenticate(String appId, String appSecret) {
        return appRepository.findByAppIdAndAppSecret(appId, appSecret);
    }

    /**
     * 获取应用信息
     */
    public Optional<App> getApp(String appId) {
        return appRepository.findByAppId(appId);
    }

    /**
     * 获取所有应用列表
     */
    public List<App> listApps() {
        return appRepository.findAll();
    }

    /**
     * 重置应用密钥
     */
    public App resetSecret(String appId) {
        App app = appRepository.findByAppId(appId)
                .orElseThrow(() -> new IllegalArgumentException("应用不存在: " + appId));
        app.setAppSecret(generateAppSecret());
        return appRepository.save(app);
    }

    /**
     * 切换应用启用/禁用状态
     */
    public App toggleEnabled(String appId) {
        App app = appRepository.findByAppId(appId)
                .orElseThrow(() -> new IllegalArgumentException("应用不存在: " + appId));
        app.setEnabled(!app.getEnabled());
        return appRepository.save(app);
    }

    /**
     * 更新应用信息 (appId 和 appSecret 不可修改)
     */
    public App updateApp(String appId, AppRegisterRequest request) {
        App app = appRepository.findByAppId(appId)
                .orElseThrow(() -> new IllegalArgumentException("应用不存在: " + appId));
        app.setAppName(request.getAppName());
        app.setCallbackUrl(request.getCallbackUrl());
        app.setBindUrl(request.getBindUrl());
        app.setHomeUrl(request.getHomeUrl());
        app.setDescription(request.getDescription());
        app = appRepository.save(app);
        log.info("更新应用: appId={}, appName={}", app.getAppId(), app.getAppName());
        return app;
    }

    /**
     * 删除应用
     */
    public void deleteApp(String appId) {
        App app = appRepository.findByAppId(appId)
                .orElseThrow(() -> new IllegalArgumentException("应用不存在: " + appId));
        appRepository.delete(app);
        log.info("删除应用: appId={}", appId);
    }

    private String generateAppSecret() {
        return UUID.randomUUID().toString().replace("-", "") +
               UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    }
}
