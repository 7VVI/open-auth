package com.openauth.broker.controller;

import com.openauth.broker.dto.ApiResponse;
import com.openauth.broker.dto.BindConfirmRequest;
import com.openauth.broker.dto.TokenExchangeRequest;
import com.openauth.broker.entity.AccessToken;
import com.openauth.broker.service.SsoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * SSO 核心接口 (标准模式, 无跨域)
 *
 * 所有浏览器端交互都是 302 重定向, 数据交换全是 server-to-server:
 *
 * 1. GET  /sso/authorize?ticket=xxx         - 浏览器跳转入口 (302 重定向)
 * 2. POST /sso/bind-confirm                 - 目标系统后端调用 (server-to-server)
 * 3. POST /sso/token                        - 目标系统后端调用 (server-to-server)
 * 4. GET  /sso/userinfo?access_token=xxx    - 目标系统后端调用 (server-to-server)
 */
@Controller
@RequestMapping("/sso")
@RequiredArgsConstructor
public class SsoController {

    private final SsoService ssoService;

    /**
     * SSO 授权入口 (浏览器 302 跳转)
     *
     * 源系统后端先调用 /api/ticket/create 获取 ticket,
     * 然后让用户浏览器重定向到此地址:
     *   GET /sso/authorize?ticket=xxxxx
     *
     * 处理结果:
     * - 已绑定: 302 → 目标系统 callbackUrl?code=xxx&state=yyy
     * - 未绑定: 302 → 目标系统 bindUrl?bind_token=xxx
     */
    @GetMapping("/authorize")
    public String authorize(@RequestParam("ticket") String ticket, Model model) {
        try {
            String redirectUrl = ssoService.authorize(ticket);
            return "redirect:" + redirectUrl;
        } catch (Exception e) {
            model.addAttribute("error", e.getMessage());
            return "error";
        }
    }

    /**
     * 绑定确认 (REST API, 目标系统后端调用)
     *
     * 目标系统在用户登录成功后, 后端调用此接口完成绑定:
     * POST /sso/bind-confirm
     * Body: { "bindToken": "xxx", "appId": "B", "appSecret": "xxx", "targetUserId": "bob" }
     *
     * 返回: { code: 0, data: { "source_app_id": "A", "source_user_id": "zhangsan", "state": "透传参数" } }
     *
     * 注意: 目标系统已经自己认证了用户, 无需再换 token, 直接登录即可
     */
    @PostMapping("/bind-confirm")
    @ResponseBody
    public ApiResponse<Map<String, String>> bindConfirm(@Valid @RequestBody BindConfirmRequest request) {
        try {
            SsoService.BindConfirmResult result = ssoService.bindConfirm(
                    request.getBindToken(),
                    request.getAppId(),
                    request.getAppSecret(),
                    request.getTargetUserId(),
                    request.getExtraInfo()
            );

            Map<String, String> data = new HashMap<>();
            data.put("source_app_id", result.sourceAppId());
            data.put("source_user_id", result.sourceUserId());
            data.put("state", result.state());
            return ApiResponse.success("绑定成功", data);
        } catch (Exception e) {
            return ApiResponse.error(401, e.getMessage());
        }
    }

    /**
     * 授权码换取 Token (REST API, 目标系统后端调用)
     *
     * POST /sso/token
     * Body: { "code": "xxx", "appId": "B", "appSecret": "xxx" }
     *
     * 返回: { code: 0, data: { "access_token": "xxx", "target_user_id": "bob", ... } }
     */
    @PostMapping("/token")
    @ResponseBody
    public ApiResponse<Map<String, Object>> exchangeToken(@Valid @RequestBody TokenExchangeRequest request) {
        try {
            AccessToken token = ssoService.exchangeCodeForToken(
                    request.getCode(), request.getAppId(), request.getAppSecret());

            Map<String, Object> result = new HashMap<>();
            result.put("access_token", token.getToken());
            result.put("target_user_id", token.getTargetUserId());
            result.put("source_app_id", token.getSourceAppId());
            result.put("source_user_id", token.getSourceUserId());
            result.put("expire_at", token.getExpireAt().toString());

            return ApiResponse.success(result);
        } catch (Exception e) {
            return ApiResponse.error(401, e.getMessage());
        }
    }

    /**
     * 通过 Token 获取用户信息 (REST API, 目标系统后端调用)
     *
     * GET /sso/userinfo?access_token=xxx
     */
    @GetMapping("/userinfo")
    @ResponseBody
    public ApiResponse<Map<String, Object>> getUserInfo(@RequestParam("access_token") String accessToken) {
        return ssoService.getUserInfoByToken(accessToken)
                .map(token -> {
                    Map<String, Object> result = new HashMap<>();
                    result.put("target_user_id", token.getTargetUserId());
                    result.put("source_app_id", token.getSourceAppId());
                    result.put("source_user_id", token.getSourceUserId());
                    result.put("app_id", token.getAppId());
                    return ApiResponse.success(result);
                })
                .orElse(ApiResponse.error(401, "Token无效或已过期"));
    }
}
