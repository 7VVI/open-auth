package com.openauth.broker.service;

import com.openauth.broker.entity.*;
import com.openauth.broker.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * SSO 核心服务 (标准模式, 无跨域)
 *
 * 完整流程:
 * 1. 源系统后端调用 createTicket() 生成 ticket (server-to-server)
 * 2. 源系统用 ticket 重定向用户到 Broker 的 /sso/authorize (302)
 * 3. Broker 调用 authorize() 验证 ticket 并检查绑定:
 *    - 已绑定: 生成 code, 返回重定向 URL → 目标系统 callback
 *    - 未绑定: 生成 bind_token, 返回重定向 URL → 目标系统 bindUrl
 * 4. (未绑定时) 用户在目标系统登录, 目标系统后端调用 bindConfirm() (server-to-server)
 * 5. 目标系统后端调用 exchangeCodeForToken() 换取 token (server-to-server)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SsoService {

    private final AppRepository appRepository;
    private final UserBindingRepository userBindingRepository;
    private final AuthCodeRepository authCodeRepository;
    private final AccessTokenRepository accessTokenRepository;
    private final TicketRepository ticketRepository;
    private final BindTokenRepository bindTokenRepository;
    private final AuditLogService auditLogService;

    @Value("${broker.ticket-expire-seconds:300}")
    private int ticketExpireSeconds;

    @Value("${broker.bind-token-expire-seconds:600}")
    private int bindTokenExpireSeconds;

    @Value("${broker.auth-code-expire-seconds:300}")
    private int authCodeExpireSeconds;

    @Value("${broker.access-token-expire-seconds:7200}")
    private int accessTokenExpireSeconds;

    // ==================== 1. 创建 Ticket (源系统后端调用) ====================

    /**
     * 创建 Ticket
     * 源系统后端调用, 验证 appId+appSecret 后生成 ticket
     *
     * @return ticket 字符串
     */
    @Transactional
    public String createTicket(String appId, String appSecret, String sourceUserId, String targetAppId, String state) {
        // 验证源系统身份
        App sourceApp = appRepository.findByAppIdAndAppSecret(appId, appSecret)
                .orElseThrow(() -> new IllegalArgumentException("应用认证失败: appId或appSecret错误"));

        if (!sourceApp.getEnabled()) {
            throw new IllegalStateException("源系统已禁用: " + appId);
        }

        // 验证目标系统存在
        App targetApp = appRepository.findByAppId(targetAppId)
                .orElseThrow(() -> new IllegalArgumentException("目标系统未注册: " + targetAppId));

        if (!targetApp.getEnabled()) {
            throw new IllegalStateException("目标系统已禁用: " + targetAppId);
        }

        // 生成 ticket
        String ticketValue = UUID.randomUUID().toString().replace("-", "");
        Ticket ticket = Ticket.builder()
                .ticket(ticketValue)
                .sourceAppId(appId)
                .sourceUserId(sourceUserId)
                .targetAppId(targetAppId)
                .state(state)
                .status("ACTIVE")
                .expireAt(LocalDateTime.now().plusSeconds(ticketExpireSeconds))
                .build();
        ticketRepository.save(ticket);

        log.info("创建Ticket: sourceApp={}, sourceUser={}, targetApp={}", appId, sourceUserId, targetAppId);
        auditLogService.log("TICKET_CREATE", "创建Ticket发起SSO", "SUCCESS",
                appId, sourceUserId, targetAppId, null, null, null);
        return ticketValue;
    }

    // ==================== 2. 授权入口 (浏览器 302 跳转) ====================

    /**
     * 处理授权请求: 验证 ticket, 检查绑定, 返回重定向 URL
     *
     * @return 重定向 URL (已绑定→目标callback, 未绑定→目标bindUrl)
     */
    @Transactional
    public String authorize(String ticketValue) {
        // 查找并验证 ticket
        Ticket ticket = ticketRepository.findByTicket(ticketValue)
                .orElseThrow(() -> new IllegalArgumentException("无效的Ticket"));

        if (!ticket.isUsable()) {
            throw new IllegalStateException("Ticket已过期或已使用");
        }

        // 标记 ticket 已使用 (一次性)
        ticket.setStatus("USED");
        ticketRepository.save(ticket);

        String sourceAppId = ticket.getSourceAppId();
        String sourceUserId = ticket.getSourceUserId();
        String targetAppId = ticket.getTargetAppId();
        String state = ticket.getState();

        // 获取目标系统信息
        App targetApp = appRepository.findByAppId(targetAppId)
                .orElseThrow(() -> new IllegalArgumentException("目标系统未注册: " + targetAppId));

        // 查找绑定关系
        Optional<UserBinding> binding = userBindingRepository
                .findBySourceAppIdAndSourceUserIdAndTargetAppIdAndStatus(
                        sourceAppId, sourceUserId, targetAppId, "ACTIVE");

        if (binding.isPresent()) {
            // 已绑定: 生成授权码, 重定向到目标系统 callback
            String code = generateAuthCode(sourceAppId, sourceUserId, targetAppId, binding.get().getTargetUserId());
            String redirectUrl = buildRedirectUrl(targetApp.getCallbackUrl(), code, state);

            log.info("SSO已绑定直接跳转: sourceApp={}, sourceUser={}, targetApp={}, targetUser={}",
                    sourceAppId, sourceUserId, targetAppId, binding.get().getTargetUserId());
            auditLogService.log("SSO_AUTHORIZE", "已绑定免登跳转", "SUCCESS",
                    sourceAppId, sourceUserId, targetAppId, binding.get().getTargetUserId(), null, null);
            return redirectUrl;
        } else {
            // 未绑定: 生成 bind_token, 重定向到目标系统 bindUrl
            String bindUrl = targetApp.getBindUrl();
            if (bindUrl == null || bindUrl.isBlank()) {
                throw new IllegalStateException("目标系统未配置绑定登录地址(bindUrl): " + targetAppId);
            }

            String bindTokenValue = generateBindToken(sourceAppId, sourceUserId, targetAppId, state);
            String redirectUrl = buildBindRedirectUrl(bindUrl, bindTokenValue);

            log.info("SSO未绑定, 跳转目标系统登录: sourceApp={}, sourceUser={}, targetApp={}",
                    sourceAppId, sourceUserId, targetAppId);
            auditLogService.log("SSO_AUTHORIZE", "未绑定跳转绑定登录页", "SUCCESS",
                    sourceAppId, sourceUserId, targetAppId, null, null, null);
            return redirectUrl;
        }
    }

    // ==================== 3. 绑定确认 (目标系统后端调用) ====================

    /**
     * 绑定确认: 目标系统用户登录成功后调用, 仅建立绑定关系
     *
     * 因为目标系统已经自己认证了用户(用户是在目标系统的登录页完成登录的),
     * 它已经知道 targetUserId, 不需要再通过 code 换 token 来获取用户身份。
     * 此接口只负责在 Broker 中记录绑定关系, 返回 state 供目标系统透传。
     *
     * @return 包含 state 的绑定结果
     */
    @Transactional
    public BindConfirmResult bindConfirm(String bindTokenValue, String appId, String appSecret, String targetUserId, String extraInfo) {
        // 验证目标系统身份
        appRepository.findByAppIdAndAppSecret(appId, appSecret)
                .orElseThrow(() -> new IllegalArgumentException("应用认证失败: appId或appSecret错误"));

        // 查找并验证 bind_token
        BindToken bindToken = bindTokenRepository.findByBindToken(bindTokenValue)
                .orElseThrow(() -> new IllegalArgumentException("无效的bindToken"));

        if (!bindToken.isUsable()) {
            throw new IllegalStateException("bindToken已过期或已使用");
        }

        // 验证调用者是目标系统
        if (!bindToken.getTargetAppId().equals(appId)) {
            throw new IllegalArgumentException("bindToken与应用不匹配");
        }

        // 标记 bind_token 已使用
        bindToken.setStatus("USED");
        bindTokenRepository.save(bindToken);

        String sourceAppId = bindToken.getSourceAppId();
        String sourceUserId = bindToken.getSourceUserId();
        String targetAppId = bindToken.getTargetAppId();
        String state = bindToken.getState();

        // 检查是否已存在绑定(防止重复)
        Optional<UserBinding> existing = userBindingRepository
                .findBySourceAppIdAndSourceUserIdAndTargetAppIdAndStatus(
                        sourceAppId, sourceUserId, targetAppId, "ACTIVE");

        if (existing.isEmpty()) {
            // 创建绑定关系
            UserBinding binding = UserBinding.builder()
                    .sourceAppId(sourceAppId)
                    .sourceUserId(sourceUserId)
                    .targetAppId(targetAppId)
                    .targetUserId(targetUserId)
                    .extraInfo(extraInfo)
                    .status("ACTIVE")
                    .build();
            userBindingRepository.save(binding);
        }

        log.info("绑定确认成功: sourceApp={}, sourceUser={}, targetApp={}, targetUser={}",
                sourceAppId, sourceUserId, targetAppId, targetUserId);
        auditLogService.log("BIND_CONFIRM", "首次绑定确认", "SUCCESS",
                sourceAppId, sourceUserId, targetAppId, targetUserId, null,
                existing.isEmpty() ? "新建绑定关系" : "绑定已存在");

        return new BindConfirmResult(sourceAppId, sourceUserId, state);
    }

    // ==================== 4. 授权码换取 Token (目标系统后端调用) ====================

    /**
     * 用授权码换取 Access Token
     */
    @Transactional
    public AccessToken exchangeCodeForToken(String code, String appId, String appSecret) {
        // 验证应用身份
        appRepository.findByAppIdAndAppSecret(appId, appSecret)
                .orElseThrow(() -> new IllegalArgumentException("应用认证失败"));

        // 查找并验证授权码
        AuthCode authCode = authCodeRepository.findByCode(code)
                .orElseThrow(() -> new IllegalArgumentException("无效的授权码"));

        if (!authCode.isUsable()) {
            throw new IllegalStateException("授权码已过期或已使用");
        }

        // 验证目标应用匹配
        if (!authCode.getTargetAppId().equals(appId)) {
            throw new IllegalArgumentException("授权码与应用不匹配");
        }

        // 标记授权码已使用
        authCode.setStatus("USED");
        authCodeRepository.save(authCode);

        // 生成 Access Token
        AccessToken accessToken = AccessToken.builder()
                .token(UUID.randomUUID().toString().replace("-", ""))
                .appId(appId)
                .sourceAppId(authCode.getSourceAppId())
                .sourceUserId(authCode.getSourceUserId())
                .targetUserId(authCode.getTargetUserId())
                .expireAt(LocalDateTime.now().plusSeconds(accessTokenExpireSeconds))
                .build();

        accessToken = accessTokenRepository.save(accessToken);
        log.info("授权码换取Token成功: appId={}, targetUser={}", appId, authCode.getTargetUserId());
        auditLogService.log("TOKEN_EXCHANGE", "授权码换取Token", "SUCCESS",
                authCode.getSourceAppId(), authCode.getSourceUserId(), appId, authCode.getTargetUserId(), null, null);

        return accessToken;
    }

    // ==================== 5. 通过 Token 获取用户信息 ====================

    /**
     * 通过 Token 获取用户信息
     */
    public Optional<AccessToken> getUserInfoByToken(String token) {
        return accessTokenRepository.findByToken(token)
                .filter(t -> !t.isExpired());
    }

    // ==================== 私有方法 ====================

    private String generateAuthCode(String sourceAppId, String sourceUserId, String targetAppId, String targetUserId) {
        String code = UUID.randomUUID().toString().replace("-", "");
        AuthCode authCode = AuthCode.builder()
                .code(code)
                .sourceAppId(sourceAppId)
                .sourceUserId(sourceUserId)
                .targetAppId(targetAppId)
                .targetUserId(targetUserId)
                .status("ACTIVE")
                .expireAt(LocalDateTime.now().plusSeconds(authCodeExpireSeconds))
                .build();
        authCodeRepository.save(authCode);
        return code;
    }

    private String generateBindToken(String sourceAppId, String sourceUserId, String targetAppId, String state) {
        String bindTokenValue = UUID.randomUUID().toString().replace("-", "");
        BindToken bindToken = BindToken.builder()
                .bindToken(bindTokenValue)
                .sourceAppId(sourceAppId)
                .sourceUserId(sourceUserId)
                .targetAppId(targetAppId)
                .state(state)
                .status("ACTIVE")
                .expireAt(LocalDateTime.now().plusSeconds(bindTokenExpireSeconds))
                .build();
        bindTokenRepository.save(bindToken);
        return bindTokenValue;
    }

    private String buildRedirectUrl(String callbackUrl, String code, String state) {
        StringBuilder url = new StringBuilder(callbackUrl);
        url.append(callbackUrl.contains("?") ? "&" : "?");
        url.append("code=").append(code);
        if (state != null && !state.isEmpty()) {
            url.append("&state=").append(state);
        }
        return url.toString();
    }

    private String buildBindRedirectUrl(String bindUrl, String bindToken) {
        StringBuilder url = new StringBuilder(bindUrl);
        url.append(bindUrl.contains("?") ? "&" : "?");
        url.append("bind_token=").append(bindToken);
        return url.toString();
    }

    // ==================== 定时清理 ====================

    @Scheduled(fixedRate = 300000)
    @Transactional
    public void cleanExpiredData() {
        int tickets = ticketRepository.expireOldTickets(LocalDateTime.now());
        int bindTokens = bindTokenRepository.expireOldBindTokens(LocalDateTime.now());
        int codes = authCodeRepository.expireOldCodes(LocalDateTime.now());
        if (tickets + bindTokens + codes > 0) {
            log.debug("清理过期数据: tickets={}, bindTokens={}, codes={}", tickets, bindTokens, codes);
        }
    }

    // ==================== 内部结果类 ====================

    /**
     * 绑定确认结果
     */
    public record BindConfirmResult(String sourceAppId, String sourceUserId, String state) {}
}
