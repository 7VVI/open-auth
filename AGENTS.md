# AGENTS.md

This file provides guidance to Qoder (qoder.com) when working with code in this repository.

## What this is

A **generic SSO Broker authorization center** (Spring Boot) modeled on WeChat Work's single-sign-on principle. It lets any registered system single-sign-on into any other registered system with no direct coupling between them. The broker sits in the middle: first-time access binds the user's accounts across the two systems; subsequent access is seamless (免登).

The defining design constraint: **the entire flow is CORS-free**. Browsers only ever do 302 redirects; all data exchange between systems and the broker is server-to-server. Do not introduce browser-side cross-origin AJAX to the broker — it breaks the core design.

## Commands

Windows PowerShell is the shell — use `;` as the separator, never `&&`.

```powershell
# Build / compile the broker (run from repo root)
mvn compile
mvn clean package -DskipTests

# Run the broker (port 8080, H2 file DB at ./data/)
mvn spring-boot:run
mvn spring-boot:run "-Dspring-boot.run.jvmArguments=--spring.profiles.active=prod"   # MySQL profile

# Run the two demo systems (each is an INDEPENDENT maven project, not a module)
cd demos/demo-system-a ; mvn spring-boot:run    # source system, port 8081
cd demos/demo-system-b ; mvn spring-boot:run    # target system, port 8082
```

There is **no test suite** and no lint config in this repo — `mvn compile` is the fastest correctness check after code changes.

### Restart gotcha (H2 file lock)
The broker uses a **file-based** H2 DB (`./data/open-auth-db.mv.db`), so a running instance holds a lock. Before restarting you MUST stop the old process, or startup fails with "Database may be already in use". Find and kill by port:
```powershell
$line = netstat -ano | Select-String ":8080\s.*LISTENING" | Select-Object -First 1
taskkill /F /PID (($line -split '\s+')[-1])
```

### Template vs code changes
Thymeleaf cache is off (`spring.thymeleaf.cache: false`). Editing an `admin-*.html` template can take effect **without restart** by copying it into `target/classes/templates/`. Any Java change (entity/controller/service) requires recompile + full restart.

## Architecture

### Three temporary credentials (the crux of the flow)
Reading `SsoService` alone won't convey why there are three separate tokens. Each guards a different trust boundary:

| Credential | Direction | Proves | TTL | Entity |
|-----------|-----------|--------|-----|--------|
| **Ticket** | source backend → broker | "source system authenticated this user" | 5 min | `Ticket` |
| **BindToken** | broker → target → broker | "a legitimate pending binding request" | 10 min | `BindToken` |
| **AuthCode** | broker → target backend | "this user may log in as targetUser" | 5 min | `AuthCode` |

All three are single-use (marked `USED` after consumption) and expired by a scheduled sweep in `SsoService.cleanExpiredData()`.

### The two branches (see `SsoService.authorize`)
1. **Already bound → seamless login**: broker generates an `AuthCode`, 302s to target's `callbackUrl?code=...`. Target backend calls `POST /sso/token` (server-to-server, with appSecret) to exchange the code for `target_user_id`. The `/sso/token` step is mandatory here because `code` travels through the untrusted browser redirect.
2. **First time → bind**: broker generates a `BindToken`, 302s to target's `bindUrl?bind_token=...`. The user logs in with the **target system's own** login page/auth. Target backend then calls `POST /sso/bind-confirm`.

**Critical distinction — do not "fix" this into symmetry:** `bind-confirm` does NOT return a code/token and the target does NOT then call `/sso/token`. Because the target system just authenticated the user itself, it already knows who they are; `bind-confirm` only records the binding in the broker and returns `{source_app_id, source_user_id, state}`. Only the already-bound callback path uses `/sso/token`.

### Binding = the single source of truth, stored centrally
All "who is bound to whom" data lives in the broker's `user_binding` table. Client systems keep only their own native user tables and store **zero** SSO bookkeeping. Never push binding state to clients.

### Controllers map to distinct callers
- `TicketController` (`/api/ticket/create`), `SsoController` (`/sso/*`) — the SSO protocol surface (source/target backends + browser 302).
- `AppController` (`/api/app/*`), `BindingController` (`/api/binding/*`) — REST management APIs.
- `AdminController` (`/admin/*`) — Thymeleaf server-rendered admin UI, **session-gated by a single admin key** (`broker.admin-key` in `application.yml`), not the app credentials. `appId` is immutable on edit (path variable drives update; the form field is disabled).

### Audit logging is fire-and-forget
`AuditLogService.record` uses `@Transactional(propagation = REQUIRES_NEW)` wrapped in try/catch, so audit rows persist even if the business transaction rolls back, and audit failures never break the main flow. When adding a new auditable action, log it via `auditLogService.log(...)` and add its type to the filter dropdown in `admin-audit.html`.

### Demo seed data
`DemoDataInitializer` (CommandLineRunner) auto-registers `demo-a` / `demo-b` with fixed secrets on startup so the two demo systems work out of the box. Test accounts: system A `alice`/`123456`, system B `bob`/`123456`.

## Conventions

- Entities using Lombok `@Builder` with a field default must annotate that field `@Builder.Default` (e.g. `status`, `enabled`) — otherwise the default is silently dropped.
- Admin UI destructive actions (reset secret / toggle / delete app / delete binding) use the shared in-page `openConfirm(...)` modal, not the browser's native `confirm()`.
- UI theme follows a fixed reference: primary `#e94560`, white background, left-nav + right-content admin layout, FontAwesome 6 + Noto Sans SC.
- Any `<text>`/attribute content in hand-written SVG must escape `&` as `&amp;` or it becomes invalid XML.

## Remote

`origin` → https://github.com/7VVI/open-auth.git (branch `main`).
