package com.demo.systema;

import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

/**
 * 演示系统A - 源系统
 *
 * 内置模拟用户: alice/123456, tom/123456
 * 登录后可点击按钮单点跳转到系统B
 */
@Controller
public class MainController {

    // 模拟用户库 (username -> password)
    private static final Map<String, String> USERS = Map.of(
            "alice", "123456",
            "tom", "123456"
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

    /**
     * 首页 - 需要登录
     */
    @GetMapping("/")
    public String home(HttpSession session, Model model) {
        String user = (String) session.getAttribute("user");
        if (user == null) {
            return "redirect:/login";
        }
        model.addAttribute("username", user);
        return "home";
    }

    /**
     * 登录页
     */
    @GetMapping("/login")
    public String loginPage() {
        return "login";
    }

    /**
     * 登录提交
     */
    @PostMapping("/login")
    public String doLogin(@RequestParam String username,
                          @RequestParam String password,
                          HttpSession session,
                          Model model) {
        if (password.equals(USERS.get(username))) {
            session.setAttribute("user", username);
            return "redirect:/";
        }
        model.addAttribute("error", "用户名或密码错误 (试试 alice/123456)");
        return "login";
    }

    /**
     * 退出登录
     */
    @GetMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/login";
    }

    /**
     * 发起 SSO 单点跳转到系统B
     *
     * 1. 后端调用 Broker 获取 ticket (server-to-server)
     * 2. 302 重定向用户浏览器到 Broker 授权入口
     */
    @GetMapping("/sso/jump")
    public String ssoJump(@RequestParam("target") String targetAppId, HttpSession session) {
        String user = (String) session.getAttribute("user");
        if (user == null) {
            return "redirect:/login";
        }

        // server-to-server 调用 Broker 创建 ticket
        Map<String, String> body = Map.of(
                "appId", appId,
                "appSecret", appSecret,
                "sourceUserId", user,
                "targetAppId", targetAppId,
                "state", "from-demo-a"
        );

        @SuppressWarnings("unchecked")
        Map<String, Object> resp = restTemplate.postForObject(
                brokerUrl + "/api/ticket/create", body, Map.class);

        if (resp == null || !Integer.valueOf(0).equals(resp.get("code"))) {
            throw new IllegalStateException("获取ticket失败: " + (resp == null ? "无响应" : resp.get("message")));
        }

        @SuppressWarnings("unchecked")
        Map<String, String> data = (Map<String, String>) resp.get("data");
        String ticket = data.get("ticket");

        // 302 重定向用户到 Broker
        return "redirect:" + brokerUrl + "/sso/authorize?ticket=" + ticket;
    }
}
