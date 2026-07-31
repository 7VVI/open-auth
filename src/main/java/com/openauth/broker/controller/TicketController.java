package com.openauth.broker.controller;

import com.openauth.broker.dto.ApiResponse;
import com.openauth.broker.dto.TicketCreateRequest;
import com.openauth.broker.service.SsoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * Ticket 管理接口 (server-to-server)
 *
 * 源系统后端调用此接口获取 ticket,
 * 然后用 ticket 构造重定向 URL 让用户浏览器跳转到 Broker
 */
@RestController
@RequestMapping("/api/ticket")
@RequiredArgsConstructor
public class TicketController {

    private final SsoService ssoService;

    /**
     * 创建 Ticket (源系统后端调用)
     *
     * POST /api/ticket/create
     * Body: {
     *   "appId": "system-a",
     *   "appSecret": "xxx",
     *   "sourceUserId": "zhangsan",
     *   "targetAppId": "system-b",
     *   "state": "custom_data"
     * }
     *
     * 返回:
     * {
     *   "code": 0,
     *   "data": {
     *     "ticket": "abc123...",
     *     "authorize_url": "http://broker:8080/sso/authorize?ticket=abc123..."
     *   }
     * }
     *
     * 源系统拿到 authorize_url 后, 让用户浏览器 302 重定向到该地址
     */
    @PostMapping("/create")
    public ApiResponse<Map<String, String>> createTicket(@Valid @RequestBody TicketCreateRequest request) {
        try {
            String ticket = ssoService.createTicket(
                    request.getAppId(),
                    request.getAppSecret(),
                    request.getSourceUserId(),
                    request.getTargetAppId(),
                    request.getState()
            );

            Map<String, String> result = new HashMap<>();
            result.put("ticket", ticket);
            result.put("authorize_url", "/sso/authorize?ticket=" + ticket);

            return ApiResponse.success(result);
        } catch (Exception e) {
            return ApiResponse.error(401, e.getMessage());
        }
    }
}
