# Open Auth Broker - SSO 单点登录授权中心

## 系统概述

基于企业微信单点登录原理实现的通用 SSO Broker 授权中心。采用**标准 OAuth2 授权码模式**，所有浏览器端交互通过 302 重定向完成，API 调用仅发生在 server-to-server，**完全不涉及跨域请求**。

支持任意系统之间的单点跳转授权，系统之间无需直接关联，通过 Broker 作为中间桥梁实现 A 系统到 B/C 系统的单点登录。

## 核心原理

```
┌──────────┐  server-to-server  ┌──────────────────┐  302 redirect   ┌──────────┐
│  系统 A   │ ─────────────────> │  SSO Broker 中心  │ ──────────────> │  系统 B   │
│ (源系统)  │   POST /ticket     │   (本系统)         │   callback?code │ (目标系统) │
└──────────┘                    └──────────────────┘                  └──────────┘
                                         ↑                                    │
                                         │      server-to-server              │
                                         └────────────────────────────────────┘
                                              POST /token (code换token)
```

### 与企业微信对照:
| 企业微信              | 本系统 (Open Auth Broker)     |
|-----------------------|-------------------------------|
| 企业微信应用          | 源系统 (Source App)            |
| 第三方/自建应用        | 目标系统 (Target App)          |
| 企业微信 OAuth Server | SSO Broker (本系统)            |
| 企业微信 userid       | 源系统 userId                  |
| 第三方应用 userid     | 目标系统 userId (通过绑定获得)  |

## 完整 SSO 流程

### 已绑定 - 直接单点跳转 (全程无跨域)
```
1. 用户在系统A点击 "跳转到系统B"
2. 系统A后端 → Broker: POST /api/ticket/create (传 appId, appSecret, sourceUserId, targetAppId)
3. Broker 返回 ticket
4. 系统A让用户浏览器 302 → Broker: GET /sso/authorize?ticket=xxx
5. Broker 验证 ticket, 查到绑定关系
6. Broker 生成授权码 code, 302 → 系统B: callback_url?code=xxx&state=yyy
7. 系统B后端 → Broker: POST /sso/token (传 code, appId, appSecret) → 获取 access_token + target_user_id
8. 系统B用 target_user_id 完成自动登录
```

### 首次授权 - 需要绑定 (跳转到目标系统登录)
```
1. 用户在系统A点击 "跳转到系统B"
2. 系统A后端 → Broker: POST /api/ticket/create → 获取 ticket
3. 系统A让用户浏览器 302 → Broker: GET /sso/authorize?ticket=xxx
4. Broker 验证 ticket, 发现未绑定
5. Broker 生成 bind_token, 302 → 系统B的绑定登录页: bind_url?bind_token=xxx
6. 用户在系统B自己的登录页面完成身份认证
7. 系统B后端 → Broker: POST /sso/bind-confirm (传 bindToken, appId, appSecret, targetUserId)
8. Broker 建立绑定关系, 返回成功
9. 系统B直接用已认证的 targetUserId 完成登录 (无需再换token, 因为系统B已经自己认证了用户)
```

**关键特点:** 浏览器只做 302 跳转，所有数据交换都是后端之间 HTTP 调用，无 CORS 问题。

## 快速开始

### 启动
```bash
# 方式1: Maven 启动 (开发环境, 使用H2文件数据库)
mvn spring-boot:run

# 方式2: 打包后启动
mvn clean package -DskipTests
java -jar target/open-auth-broker-1.0.0.jar

# 方式3: 使用MySQL (生产环境)
java -jar target/open-auth-broker-1.0.0.jar --spring.profiles.active=prod
```

启动后: http://localhost:8080
H2控制台: http://localhost:8080/h2-console

## 接入步骤

### 1. 注册应用 (源系统和目标系统都需要注册)

```bash
# 注册系统A (源系统)
curl -X POST http://localhost:8080/api/app/register \
  -H "Content-Type: application/json" \
  -d '{
    "appId": "system-a",
    "appName": "OA办公系统",
    "callbackUrl": "http://system-a.example.com/sso/callback",
    "description": "企业OA办公系统"
  }'

# 注册系统B (目标系统, 需要提供 bindUrl)
curl -X POST http://localhost:8080/api/app/register \
  -H "Content-Type: application/json" \
  -d '{
    "appId": "system-b",
    "appName": "CRM客户管理",
    "callbackUrl": "http://system-b.example.com/sso/callback",
    "bindUrl": "http://system-b.example.com/sso/bindLogin",
    "description": "客户关系管理系统"
  }'
```

> `bindUrl` 是目标系统提供的绑定登录页面地址, 用户首次授权时 Broker 会重定向到此页面

### 2. 源系统: 发起 SSO (前后端分离)

```javascript
// === 系统A前端 (Vue/React) ===
// 用户点击"跳转到系统B"按钮
async function gotoSystemB() {
    // 调用自己的后端获取跳转地址
    const res = await fetch('/api/sso/jump?target_app_id=system-b');
    const data = await res.json();
    // 直接跳转 (同域请求, 不跨域)
    window.location.href = data.redirectUrl;
}
```

```java
// === 系统A后端 (Spring Boot) ===
@GetMapping("/api/sso/jump")
public Map<String, String> ssoJump(@RequestParam("target_app_id") String targetAppId,
                                   HttpServletRequest request) {
    // 从当前登录态获取用户ID
    String currentUserId = SecurityContextHolder.getContext().getAuthentication().getName();

    // 调用 Broker 获取 ticket (server-to-server, 不跨域)
    Map<String, String> body = Map.of(
        "appId", "system-a",
        "appSecret", appSecret,
        "sourceUserId", currentUserId,
        "targetAppId", targetAppId,
        "state", "any_custom_data"
    );
    Map<String, Object> resp = restTemplate.postForObject(
        brokerUrl + "/api/ticket/create", body, Map.class);

    String ticket = ((Map) resp.get("data")).get("ticket").toString();

    // 返回重定向地址给前端
    return Map.of("redirectUrl", brokerUrl + "/sso/authorize?ticket=" + ticket);
}
```

### 3. 目标系统: 处理绑定登录 (首次, 前后端分离)

当用户首次授权，Broker 会重定向到目标系统的 `bindUrl?bind_token=xxx`:

```javascript
// === 系统B前端 (Vue/React) ===
// 绑定登录页面, 从 URL 取出 bind_token
const bindToken = new URLSearchParams(window.location.search).get('bind_token');

async function handleBindLogin(username, password) {
    // 调用自己的后端完成认证+绑定 (同域请求, 不跨域)
    const res = await fetch('/api/sso/bindLogin', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ bindToken, username, password })
    });
    const data = await res.json();
    if (data.success) {
        // 绑定成功, 后端已建立登录态, 跳转到主页
        window.location.href = '/dashboard';
    }
}
```

```java
// === 系统B后端 (Spring Boot) ===
@PostMapping("/api/sso/bindLogin")
public Map<String, Object> handleBindLogin(@RequestBody Map<String, String> req) {
    String bindToken = req.get("bindToken");
    String username = req.get("username");
    String password = req.get("password");

    // 1. 用目标系统自己的认证逻辑验证用户
    User user = authService.authenticate(username, password);

    // 2. 调用 Broker 确认绑定 (server-to-server, 不跨域)
    Map<String, String> body = Map.of(
        "bindToken", bindToken,
        "appId", "system-b",
        "appSecret", appSecret,
        "targetUserId", user.getId()
    );
    restTemplate.postForObject(brokerUrl + "/sso/bind-confirm", body, Map.class);

    // 3. 直接建立登录态 (系统B已经自己认证了用户, 无需再换token)
    String token = jwtService.generateToken(user);
    return Map.of("success", true, "token", token);
}
```

### 4. 目标系统: 处理 SSO 回调 (已绑定, 前后端分离)

当用户已经绑定过，Broker 会直接重定向到 `callbackUrl?code=xxx&state=yyy`。
回调地址必须是**后端接口**（因为需要 appSecret 换 token，不能暴露给前端）:

```java
// === 系统B后端: callbackUrl 指向此接口 ===
// 浏览器 302 进来的, 不是 AJAX
@GetMapping("/sso/callback")
public String ssoCallback(@RequestParam String code,
                          @RequestParam(required = false) String state,
                          HttpServletResponse response) {
    // 1. 用 code 换取用户身份 (server-to-server, 不跨域)
    Map<String, String> body = Map.of(
        "code", code,
        "appId", "system-b",
        "appSecret", appSecret
    );
    Map<String, Object> resp = restTemplate.postForObject(
        brokerUrl + "/sso/token", body, Map.class);

    String targetUserId = ((Map) resp.get("data")).get("target_user_id").toString();

    // 2. 为用户建立登录态 (生成 JWT 或 写入 Session)
    User user = userService.findById(targetUserId);
    String jwt = jwtService.generateToken(user);

    // 3. 重定向到前端页面, 携带登录凭证
    return "redirect:http://system-b-frontend.example.com/sso-landing?token=" + jwt;
}
```

```javascript
// === 系统B前端: SSO 落地页 (/sso-landing) ===
// 从 URL 取出后端签发的 token, 存入 localStorage
const token = new URLSearchParams(window.location.search).get('token');
if (token) {
    localStorage.setItem('auth_token', token);
    window.location.href = '/dashboard';
}
```

## API 文档

### 应用管理

| 接口 | 方法 | 说明 |
|------|------|------|
| `/api/app/register` | POST | 注册新应用 |
| `/api/app/list` | GET | 获取应用列表 |
| `/api/app/{appId}` | GET | 获取应用详情 |
| `/api/app/{appId}/reset-secret` | POST | 重置应用密钥 |

### Ticket (源系统后端调用)

| 接口 | 方法 | 说明 |
|------|------|------|
| `/api/ticket/create` | POST | 创建 Ticket (需要 appId+appSecret 认证) |

### SSO 核心

| 接口 | 方法 | 类型 | 说明 |
|------|------|------|------|
| `/sso/authorize?ticket=xxx` | GET | 浏览器302 | SSO授权入口 |
| `/sso/bind-confirm` | POST | server-to-server | 绑定确认 (目标系统后端调用) |
| `/sso/token` | POST | server-to-server | 授权码换取Token |
| `/sso/userinfo?access_token=xxx` | GET | server-to-server | 通过Token获取用户信息 |

### 绑定管理

| 接口 | 方法 | 说明 |
|------|------|------|
| `/api/binding/list` | GET | 查询用户绑定列表 |
| `/api/binding/{id}/unbind` | POST | 解除绑定 |
| `/api/binding/{id}/rebind` | POST | 重新绑定 |

## 安全设计

1. **Ticket**: 5分钟有效 + 一次性使用 + 绑定源系统appId防伪造
2. **BindToken**: 10分钟有效 + 一次性使用 + 绑定目标应用
3. **bind-confirm**: 需要 appId+appSecret 认证, 防止伪造绑定
4. **AuthCode**: 5分钟有效 + 一次性使用
5. **全链路无CORS**: 浏览器只做302跳转, 不发任何AJAX

## 项目结构

```
src/main/java/com/openauth/broker/
├── OpenAuthBrokerApplication.java    # 启动类
├── config/
│   └── GlobalExceptionHandler.java   # 全局异常处理
├── entity/
│   ├── App.java                      # 注册应用
│   ├── Ticket.java                   # 临时凭证 (源系统身份证明)
│   ├── BindToken.java                # 绑定令牌 (首次授权绑定流程)
│   ├── UserBinding.java              # 用户绑定关系
│   ├── AuthCode.java                 # 授权码
│   └── AccessToken.java              # 访问令牌
├── repository/                       # 数据访问层
├── service/
│   ├── AppService.java               # 应用管理
│   └── SsoService.java               # SSO 核心逻辑
├── controller/
│   ├── AppController.java            # 应用管理 API
│   ├── TicketController.java         # Ticket 创建 API
│   ├── SsoController.java            # SSO 核心 (authorize/token/bind)
│   └── BindingController.java        # 绑定管理 API
└── dto/                              # 数据传输对象
```

## 技术栈

- **Spring Boot 3.2.5** - 主框架
- **Spring Data JPA** - 数据持久层
- **H2 / MySQL** - 数据库 (默认H2, 可切换MySQL)
- **Thymeleaf** - 仅用于错误页面
- **Lombok** - 代码简化
