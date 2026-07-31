package com.demo.systemb;

import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

/**
 * 演示系统B - 目标系统
 *
 * 内置模拟用户: bob/123456, carol/123456
 *
 * SSO 相关端点:
 * - GET /sso/callback?code=xxx     已绑定用户的免登入口 (Broker 302过来)
 * - GET /sso/bindLogin?bind_token= 首次授权的绑定登录页 (Broker 302过来)
 * - POST /sso/bindLogin            用户提交账密, 认证后调 Broker 确认绑定
 */
@Controller
public class MainController {

    // 模拟用户库 (username -> password)
    private static final Map<String, String> USERS = Map.of(
            "bob", "123456",
            "carol", "123456"
    );

    private final RestTemplate restTemplate;

    @Value("${sso.broker-url}")
    private String brokerUrl;

    @Value("${sso.app-id}")
    private String appId;

    @Value("${sso.app-secret}")
    private String appSecret;

    public MainController(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    // ==================== 普通页面 ====================

    /**
     * 首页(工作台) - 需要登录
     */
    @GetMapping("/")
    public String home(HttpSession session, Model model) {
        String user = (String) session.getAttribute("user");
        if (user == null) {
            return "redirect:/login";
        }
        model.addAttribute("username", user);
        model.addAttribute("loginType", session.getAttribute("loginType"));
        return "dashboard";
    }

    /**
     * 普通登录页
     */
    @GetMapping("/login")
    public String loginPage() {
        return "login";
    }

    /**
     * 普通登录提交
     */
    @PostMapping("/login")
    public String doLogin(@RequestParam String username,
                          @RequestParam String password,
                          HttpSession session,
                          Model model) {
        if (password.equals(USERS.get(username))) {
            session.setAttribute("user", username);
            session.setAttribute("loginType", "普通登录");
            return "redirect:/";
        }
        model.addAttribute("error", "用户名或密码错误 (试试 bob/123456)");
        return "login";
    }

    @GetMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/login";
    }

    // ==================== SSO: 已绑定回调 ====================

    /**
     * SSO 回调 - 已绑定用户免登入口
     * Broker 302 重定向过来: /sso/callback?code=xxx&state=yyy
     *
     * 后端拿 code 去 Broker 换取用户身份 (server-to-server), 然后建立登录态
     */
    @GetMapping("/sso/callback")
    public String ssoCallback(@RequestParam String code,
                              @RequestParam(required = false) String state,
                              HttpSession session,
                              Model model) {
        try {
            // server-to-server: code 换取用户身份
            Map<String, String> body = Map.of(
                    "code", code,
                    "appId", appId,
                    "appSecret", appSecret
            );

            @SuppressWarnings("unchecked")
            Map<String, Object> resp = restTemplate.postForObject(
                    brokerUrl + "/sso/token", body, Map.class);

            if (resp == null || !Integer.valueOf(0).equals(resp.get("code"))) {
                model.addAttribute("error", "换取Token失败: " + (resp == null ? "无响应" : resp.get("message")));
                return "sso-error";
            }

            @SuppressWarnings("unchecked")
            Map<String, Object> data = (Map<String, Object>) resp.get("data");
            String targetUserId = data.get("target_user_id").toString();
            String sourceUserId = data.get("source_user_id").toString();

            // 免登: 直接为绑定的账号建立登录态
            session.setAttribute("user", targetUserId);
            session.setAttribute("loginType", "SSO免登 (来自系统A用户: " + sourceUserId + ")");
            return "redirect:/";
        } catch (Exception e) {
            model.addAttribute("error", "SSO回调处理失败: " + e.getMessage());
            return "sso-error";
        }
    }

    // ==================== SSO: 首次绑定登录 ====================

    /**
     * 绑定登录页 - 首次授权时 Broker 302 过来
     * /sso/bindLogin?bind_token=xxx
     */
    @GetMapping("/sso/bindLogin")
    public String bindLoginPage(@RequestParam("bind_token") String bindToken, Model model) {
        model.addAttribute("bindToken", bindToken);
        return "bind-login";
    }

    /**
     * 绑定登录提交
     * 1. 用本系统自己的认证逻辑验证用户
     * 2. server-to-server 调 Broker 确认绑定
     * 3. 直接建立登录态 (本系统已经认证了用户, 无需再换token)
     */
    @PostMapping("/sso/bindLogin")
    public String doBindLogin(@RequestParam String bindToken,
                              @RequestParam String username,
                              @RequestParam String password,
                              HttpSession session,
                              Model model) {
        // 1. 本系统认证
        if (!password.equals(USERS.get(username))) {
            model.addAttribute("bindToken", bindToken);
            model.addAttribute("error", "用户名或密码错误 (试试 bob/123456)");
            return "bind-login";
        }

        try {
            // 2. server-to-server: 通知 Broker 建立绑定
            Map<String, String> body = Map.of(
                    "bindToken", bindToken,
                    "appId", appId,
                    "appSecret", appSecret,
                    "targetUserId", username
            );

            @SuppressWarnings("unchecked")
            Map<String, Object> resp = restTemplate.postForObject(
                    brokerUrl + "/sso/bind-confirm", body, Map.class);

            if (resp == null || !Integer.valueOf(0).equals(resp.get("code"))) {
                model.addAttribute("bindToken", bindToken);
                model.addAttribute("error", "绑定失败: " + (resp == null ? "无响应" : resp.get("message")));
                return "bind-login";
            }

            @SuppressWarnings("unchecked")
            Map<String, Object> data = (Map<String, Object>) resp.get("data");
            String sourceUserId = data.get("source_user_id").toString();

            // 3. 直接登录 (本系统已认证用户, 无需再换token)
            session.setAttribute("user", username);
            session.setAttribute("loginType", "SSO首次绑定 (来自系统A用户: " + sourceUserId + ")");
            return "redirect:/";
        } catch (Exception e) {
            model.addAttribute("bindToken", bindToken);
            model.addAttribute("error", "绑定失败: " + e.getMessage());
            return "bind-login";
        }
    }
}
