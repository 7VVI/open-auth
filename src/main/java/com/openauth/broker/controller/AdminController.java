package com.openauth.broker.controller;

import com.openauth.broker.dto.AppRegisterRequest;
import com.openauth.broker.entity.App;
import com.openauth.broker.entity.AuditLog;
import com.openauth.broker.entity.UserBinding;
import com.openauth.broker.repository.UserBindingRepository;
import com.openauth.broker.service.AppService;
import com.openauth.broker.service.AuditLogService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 后台管理界面 (Thymeleaf 模板渲染)
 *
 * 登录方式: 管理密钥 (配置项 broker.admin-key)
 *
 * 页面:
 * - GET  /admin/login      登录页
 * - POST /admin/login      密钥校验
 * - GET  /admin/apps       应用管理主页 (列表+注册表单)
 * - POST /admin/apps/register              注册应用
 * - POST /admin/apps/{appId}/reset-secret  重置密钥
 * - POST /admin/apps/{appId}/toggle        启用/禁用
 */
@Controller
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {

    private static final String SESSION_KEY = "ADMIN_LOGGED_IN";

    private final AppService appService;
    private final AuditLogService auditLogService;
    private final UserBindingRepository userBindingRepository;

    @Value("${broker.admin-key}")
    private String adminKey;

    // ==================== 登录 ====================

    @GetMapping("/login")
    public String loginPage(HttpSession session) {
        if (isLoggedIn(session)) {
            return "redirect:/admin/apps";
        }
        return "admin-login";
    }

    @PostMapping("/login")
    public String doLogin(@RequestParam("adminKey") String inputKey,
                          HttpSession session, HttpServletRequest req, Model model) {
        if (adminKey.equals(inputKey)) {
            session.setAttribute(SESSION_KEY, true);
            auditLogService.log("ADMIN_LOGIN", "管理员登录后台", "SUCCESS",
                    null, null, null, null, clientIp(req), null);
            return "redirect:/admin/apps";
        }
        auditLogService.log("ADMIN_LOGIN", "管理员登录后台", "FAIL",
                null, null, null, null, clientIp(req), "密钥错误");
        model.addAttribute("error", "管理密钥错误");
        return "admin-login";
    }

    @GetMapping("/logout")
    public String logout(HttpSession session) {
        session.removeAttribute(SESSION_KEY);
        return "redirect:/admin/login";
    }

    // ==================== 应用管理 ====================

    @GetMapping({"", "/", "/apps"})
    public String apps(HttpSession session, Model model) {
        if (!isLoggedIn(session)) {
            return "redirect:/admin/login";
        }
        model.addAttribute("apps", appService.listApps());
        return "admin-apps";
    }

    @PostMapping("/apps/register")
    public String register(@ModelAttribute AppRegisterRequest request,
                           HttpSession session, HttpServletRequest req, RedirectAttributes ra) {
        if (!isLoggedIn(session)) {
            return "redirect:/admin/login";
        }
        try {
            App app = appService.registerApp(request);
            auditLogService.log("APP_REGISTER", "注册应用 " + app.getAppId(), "SUCCESS",
                    app.getAppId(), null, null, null, clientIp(req), null);
            ra.addFlashAttribute("success",
                    "应用 [" + app.getAppName() + "] 注册成功, appSecret: " + app.getAppSecret());
        } catch (Exception e) {
            auditLogService.log("APP_REGISTER", "注册应用 " + request.getAppId(), "FAIL",
                    request.getAppId(), null, null, null, clientIp(req), e.getMessage());
            ra.addFlashAttribute("error", "注册失败: " + e.getMessage());
        }
        return "redirect:/admin/apps";
    }

    @PostMapping("/apps/{appId}/reset-secret")
    public String resetSecret(@PathVariable String appId,
                              HttpSession session, HttpServletRequest req, RedirectAttributes ra) {
        if (!isLoggedIn(session)) {
            return "redirect:/admin/login";
        }
        try {
            App app = appService.resetSecret(appId);
            auditLogService.log("SECRET_RESET", "重置密钥 " + appId, "SUCCESS",
                    appId, null, null, null, clientIp(req), null);
            ra.addFlashAttribute("success",
                    "应用 [" + appId + "] 密钥已重置, 新密钥: " + app.getAppSecret());
        } catch (Exception e) {
            ra.addFlashAttribute("error", "重置失败: " + e.getMessage());
        }
        return "redirect:/admin/apps";
    }

    @PostMapping("/apps/{appId}/toggle")
    public String toggle(@PathVariable String appId,
                         HttpSession session, HttpServletRequest req, RedirectAttributes ra) {
        if (!isLoggedIn(session)) {
            return "redirect:/admin/login";
        }
        try {
            App app = appService.toggleEnabled(appId);
            String act = app.getEnabled() ? "启用" : "禁用";
            auditLogService.log("APP_TOGGLE", act + "应用 " + appId, "SUCCESS",
                    appId, null, null, null, clientIp(req), null);
            ra.addFlashAttribute("success", "应用 [" + appId + "] 已" + act);
        } catch (Exception e) {
            ra.addFlashAttribute("error", "操作失败: " + e.getMessage());
        }
        return "redirect:/admin/apps";
    }

    @PostMapping("/apps/{appId}/update")
    public String update(@PathVariable String appId,
                         @ModelAttribute AppRegisterRequest request,
                         HttpSession session, HttpServletRequest req, RedirectAttributes ra) {
        if (!isLoggedIn(session)) {
            return "redirect:/admin/login";
        }
        try {
            App app = appService.updateApp(appId, request);
            auditLogService.log("APP_UPDATE", "修改应用 " + appId, "SUCCESS",
                    appId, null, null, null, clientIp(req), null);
            ra.addFlashAttribute("success", "应用 [" + app.getAppName() + "] 修改成功");
        } catch (Exception e) {
            ra.addFlashAttribute("error", "修改失败: " + e.getMessage());
        }
        return "redirect:/admin/apps";
    }

    @PostMapping("/apps/{appId}/delete")
    public String delete(@PathVariable String appId,
                         HttpSession session, HttpServletRequest req, RedirectAttributes ra) {
        if (!isLoggedIn(session)) {
            return "redirect:/admin/login";
        }
        try {
            appService.deleteApp(appId);
            auditLogService.log("APP_DELETE", "删除应用 " + appId, "SUCCESS",
                    appId, null, null, null, clientIp(req), null);
            ra.addFlashAttribute("success", "应用 [" + appId + "] 已删除");
        } catch (Exception e) {
            ra.addFlashAttribute("error", "删除失败: " + e.getMessage());
        }
        return "redirect:/admin/apps";
    }

    /**
     * 应用详情 JSON (供查看/编辑弹窗加载数据)
     */
    @GetMapping("/apps/{appId}/detail")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> detail(@PathVariable String appId, HttpSession session) {
        if (!isLoggedIn(session)) {
            return ResponseEntity.status(401).build();
        }
        return appService.getApp(appId)
                .map(app -> {
                    Map<String, Object> m = new HashMap<>();
                    m.put("appId", app.getAppId());
                    m.put("appSecret", app.getAppSecret());
                    m.put("appName", app.getAppName());
                    m.put("callbackUrl", app.getCallbackUrl());
                    m.put("bindUrl", app.getBindUrl());
                    m.put("homeUrl", app.getHomeUrl());
                    m.put("description", app.getDescription());
                    m.put("enabled", app.getEnabled());
                    m.put("createdAt", app.getCreatedAt() == null ? null : app.getCreatedAt().toString());
                    m.put("updatedAt", app.getUpdatedAt() == null ? null : app.getUpdatedAt().toString());
                    return ResponseEntity.ok(m);
                })
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * 查看某应用的账号绑定情况 (JSON, 供弹窗加载)
     * 返回与该应用相关的全部绑定 (作为源系统或目标系统)
     */
    @GetMapping("/apps/{appId}/bindings")
    @ResponseBody
    public ResponseEntity<List<Map<String, Object>>> bindings(@PathVariable String appId, HttpSession session) {
        if (!isLoggedIn(session)) {
            return ResponseEntity.status(401).build();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (UserBinding b : userBindingRepository.findByApp(appId)) {
            Map<String, Object> m = new HashMap<>();
            m.put("id", b.getId());
            m.put("sourceAppId", b.getSourceAppId());
            m.put("sourceUserId", b.getSourceUserId());
            m.put("targetAppId", b.getTargetAppId());
            m.put("targetUserId", b.getTargetUserId());
            m.put("status", b.getStatus());
            m.put("role", appId.equals(b.getSourceAppId()) ? "SOURCE" : "TARGET");
            m.put("createdAt", b.getCreatedAt() == null ? null : b.getCreatedAt().toString());
            result.add(m);
        }
        return ResponseEntity.ok(result);
    }

    /**
     * 删除一条绑定关系 (由绑定情况弹窗 AJAX 调用)
     */
    @PostMapping("/bindings/{id}/delete")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> deleteBinding(@PathVariable Long id,
                                                             HttpSession session, HttpServletRequest req) {
        if (!isLoggedIn(session)) {
            return ResponseEntity.status(401).build();
        }
        return userBindingRepository.findById(id)
                .map(b -> {
                    userBindingRepository.delete(b);
                    auditLogService.log("BINDING_DELETE",
                            "删除绑定 " + b.getSourceAppId() + "/" + b.getSourceUserId()
                                    + " → " + b.getTargetAppId() + "/" + b.getTargetUserId(),
                            "SUCCESS", b.getSourceAppId(), b.getSourceUserId(),
                            b.getTargetAppId(), b.getTargetUserId(), clientIp(req), null);
                    Map<String, Object> m = new HashMap<>();
                    m.put("ok", true);
                    return ResponseEntity.ok(m);
                })
                .orElseGet(() -> {
                    Map<String, Object> m = new HashMap<>();
                    m.put("ok", false);
                    m.put("msg", "绑定关系不存在");
                    return ResponseEntity.ok(m);
                });
    }

    // ==================== 审计日志 ====================
    @GetMapping("/audit")
    public String audit(@RequestParam(value = "type", required = false) String type,
                        @RequestParam(value = "appId", required = false) String appId,
                        @RequestParam(value = "keyword", required = false) String keyword,
                        @RequestParam(value = "page", defaultValue = "0") int page,
                        HttpSession session, Model model) {
        if (!isLoggedIn(session)) {
            return "redirect:/admin/login";
        }
        Page<AuditLog> logs = auditLogService.search(type, appId, keyword, page, 20);
        model.addAttribute("logs", logs.getContent());
        model.addAttribute("page", page);
        model.addAttribute("totalPages", logs.getTotalPages());
        model.addAttribute("totalElements", logs.getTotalElements());
        model.addAttribute("type", type);
        model.addAttribute("appId", appId);
        model.addAttribute("keyword", keyword);
        model.addAttribute("apps", appService.listApps());
        return "admin-audit";
    }

    private String clientIp(HttpServletRequest req) {
        String xff = req.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            return xff.split(",")[0].trim();
        }
        return req.getRemoteAddr();
    }

    private boolean isLoggedIn(HttpSession session) {
        return Boolean.TRUE.equals(session.getAttribute(SESSION_KEY));
    }
}
