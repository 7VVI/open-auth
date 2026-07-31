package com.openauth.broker.controller;

import com.openauth.broker.dto.ApiResponse;
import com.openauth.broker.dto.AppRegisterRequest;
import com.openauth.broker.entity.App;
import com.openauth.broker.service.AppService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 应用管理接口
 * 系统接入 Broker 前需要先注册
 */
@RestController
@RequestMapping("/api/app")
@RequiredArgsConstructor
public class AppController {

    private final AppService appService;

    /**
     * 注册新应用
     * POST /api/app/register
     */
    @PostMapping("/register")
    public ApiResponse<Map<String, String>> register(@Valid @RequestBody AppRegisterRequest request) {
        try {
            App app = appService.registerApp(request);
            Map<String, String> result = new HashMap<>();
            result.put("appId", app.getAppId());
            result.put("appSecret", app.getAppSecret());
            result.put("appName", app.getAppName());
            return ApiResponse.success("应用注册成功, 请妥善保管 appSecret", result);
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(400, e.getMessage());
        }
    }

    /**
     * 获取应用列表
     * GET /api/app/list
     */
    @GetMapping("/list")
    public ApiResponse<List<App>> list() {
        List<App> apps = appService.listApps();
        // 隐藏密钥
        apps.forEach(app -> app.setAppSecret("******"));
        return ApiResponse.success(apps);
    }

    /**
     * 获取应用信息
     * GET /api/app/{appId}
     */
    @GetMapping("/{appId}")
    public ApiResponse<App> getApp(@PathVariable String appId) {
        return appService.getApp(appId)
                .map(app -> {
                    app.setAppSecret("******");
                    return ApiResponse.success(app);
                })
                .orElse(ApiResponse.error(404, "应用不存在"));
    }

    /**
     * 重置密钥
     * POST /api/app/{appId}/reset-secret
     */
    @PostMapping("/{appId}/reset-secret")
    public ApiResponse<Map<String, String>> resetSecret(@PathVariable String appId) {
        try {
            App app = appService.resetSecret(appId);
            Map<String, String> result = new HashMap<>();
            result.put("appId", app.getAppId());
            result.put("appSecret", app.getAppSecret());
            return ApiResponse.success("密钥重置成功", result);
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(400, e.getMessage());
        }
    }
}
