package com.openauth.broker.config;

import com.openauth.broker.entity.App;
import com.openauth.broker.repository.AppRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/**
 * 演示数据初始化
 * 为 demo-system-a / demo-system-b 预注册应用(固定密钥, 仅供演示)
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DemoDataInitializer implements CommandLineRunner {

    private final AppRepository appRepository;

    @Override
    public void run(String... args) {
        seedApp("demo-a", "demo-a-secret-123456", "演示系统A(OA办公)",
                "http://localhost:8081/sso/callback", null, "http://localhost:8081/");
        seedApp("demo-b", "demo-b-secret-123456", "演示系统B(CRM客户)",
                "http://localhost:8082/sso/callback", "http://localhost:8082/sso/bindLogin", "http://localhost:8082/");
    }

    private void seedApp(String appId, String appSecret, String appName,
                         String callbackUrl, String bindUrl, String homeUrl) {
        if (appRepository.existsByAppId(appId)) {
            return;
        }
        App app = App.builder()
                .appId(appId)
                .appSecret(appSecret)
                .appName(appName)
                .callbackUrl(callbackUrl)
                .bindUrl(bindUrl)
                .homeUrl(homeUrl)
                .description("演示应用")
                .enabled(true)
                .build();
        appRepository.save(app);
        log.info("初始化演示应用: {} ({})", appId, appName);
    }
}
