# -*- coding: utf-8 -*-
"""SSO Broker 交互时序图生成器 (style-1 flat icon)"""

FONT = "'Helvetica Neue', Helvetica, Arial, 'PingFang SC', 'Microsoft YaHei', sans-serif"

# 生命线 x 坐标
BR, AF, AB, BK, BB, BF = 110, 310, 510, 710, 910, 1110
W, H = 1240, 1330
LIFE_TOP, LIFE_BOT = 96, 1215

lines = []
lines.append(f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {W} {H}" width="{W}" height="{H}">')
lines.append(f'  <style>text {{ font-family: {FONT}; }}</style>')
lines.append('  <defs>')
for mid, color in [("arr-blue", "#2563eb"), ("arr-orange", "#ea580c"),
                   ("arr-green", "#16a34a"), ("arr-gray", "#6b7280")]:
    lines.append(f'    <marker id="{mid}" markerWidth="10" markerHeight="7" refX="9" refY="3.5" orient="auto">')
    lines.append(f'      <polygon points="0 0, 10 3.5, 0 7" fill="{color}"/>')
    lines.append('    </marker>')
lines.append('  </defs>')
lines.append(f'  <rect width="{W}" height="{H}" fill="#ffffff"/>')

# 标题
lines.append(f'  <text x="{W//2}" y="34" text-anchor="middle" font-size="18" font-weight="600" fill="#111827">SSO Broker 单点登录交互时序 (前后端分离 · 全程无跨域AJAX)</text>')

# 参与者头部
participants = [
    (BR, "用户浏览器", "", "#f3f4f6", "#d1d5db"),
    (AF, "系统A前端", "Vue/React", "#eff6ff", "#bfdbfe"),
    (AB, "系统A后端", ":8081", "#eff6ff", "#bfdbfe"),
    (BK, "Broker授权中心", ":8080", "#ede9fe", "#c4b5fd"),
    (BB, "系统B后端", ":8082", "#f0fdf4", "#bbf7d0"),
    (BF, "系统B前端", "Vue/React", "#f0fdf4", "#bbf7d0"),
]
for x, name, sub, fill, stroke in participants:
    lines.append(f'  <rect x="{x-80}" y="50" width="160" height="46" rx="8" fill="{fill}" stroke="{stroke}" stroke-width="1.5"/>')
    if sub:
        lines.append(f'  <text x="{x}" y="70" text-anchor="middle" font-size="14" font-weight="600" fill="#111827">{name}</text>')
        lines.append(f'  <text x="{x}" y="88" text-anchor="middle" font-size="11" fill="#6b7280">{sub}</text>')
    else:
        lines.append(f'  <text x="{x}" y="79" text-anchor="middle" font-size="14" font-weight="600" fill="#111827">{name}</text>')

# 生命线
for x, *_ in participants:
    lines.append(f'  <line x1="{x}" y1="{LIFE_TOP}" x2="{x}" y2="{LIFE_BOT}" stroke="#d1d5db" stroke-width="1" stroke-dasharray="4,4"/>')

def msg(y, x1, x2, label, color, marker, dashed=False, sub=""):
    """水平消息箭头 + 白底标签"""
    dash = ' stroke-dasharray="6,3"' if dashed else ''
    lines.append(f'  <line x1="{x1}" y1="{y}" x2="{x2}" y2="{y}" stroke="{color}" stroke-width="1.6"{dash} marker-end="url(#{marker})"/>')
    mx = (x1 + x2) // 2
    tw = int(len(label) * 6.8) + 12
    lines.append(f'  <rect x="{mx - tw//2}" y="{y-30}" width="{tw}" height="18" fill="#ffffff" opacity="0.95"/>')
    lines.append(f'  <text x="{mx}" y="{y-17}" text-anchor="middle" font-size="12.5" fill="#111827">{label}</text>')
    if sub:
        sw = int(len(sub) * 6.2) + 10
        lines.append(f'  <rect x="{mx - sw//2}" y="{y-13}" width="{sw}" height="15" fill="#ffffff" opacity="0.95"/>')
        lines.append(f'  <text x="{mx}" y="{y-2}" text-anchor="middle" font-size="11" fill="#6b7280">{sub}</text>')

def note(y, x, label, w=200):
    """生命线上的处理说明框"""
    lines.append(f'  <rect x="{x - w//2}" y="{y-16}" width="{w}" height="30" rx="6" fill="#fffbeb" stroke="#fcd34d" stroke-width="1.2"/>')
    lines.append(f'  <text x="{x}" y="{y+4}" text-anchor="middle" font-size="12" fill="#92400e">{label}</text>')

# ============ 公共阶段 ============
msg(150, BR, AF, '点击「单点跳转到系统B」', "#2563eb", "arr-blue")
msg(198, AF, AB, 'GET /api/sso/jump?target=B', "#2563eb", "arr-blue", sub='同域 AJAX')
msg(246, AB, BK, 'POST /api/ticket/create', "#16a34a", "arr-green", sub='appId+appSecret+sourceUserId (S2S)')
msg(294, BK, AB, '返回 ticket (5分钟有效·一次性)', "#6b7280", "arr-gray", dashed=True)
msg(342, AB, AF, '返回 {redirectUrl}', "#6b7280", "arr-gray", dashed=True)
msg(390, BR, BK, 'window.location = /sso/authorize?ticket=xxx', "#ea580c", "arr-orange", sub='浏览器页面跳转')
note(440, BK, '验证ticket · 查询 user_binding 绑定关系', 280)

# ============ alt 框架 ============
ALT_TOP, ALT_MID, ALT_BOT = 478, 900, 1200
lines.append(f'  <rect x="40" y="{ALT_TOP}" width="{W-80}" height="{ALT_BOT-ALT_TOP}" fill="none" stroke="#9ca3af" stroke-width="1.5"/>')
lines.append(f'  <path d="M 40 {ALT_TOP} L 130 {ALT_TOP} L 130 {ALT_TOP+22} L 118 {ALT_TOP+30} L 40 {ALT_TOP+30} Z" fill="#e5e7eb" stroke="#9ca3af" stroke-width="1"/>')
lines.append(f'  <text x="58" y="{ALT_TOP+20}" font-size="13" font-weight="600" fill="#374151">alt</text>')
lines.append(f'  <text x="150" y="{ALT_TOP+20}" font-size="13" font-weight="600" fill="#dc2626">[首次授权 · 未绑定]</text>')
lines.append(f'  <line x1="40" y1="{ALT_MID}" x2="{W-40}" y2="{ALT_MID}" stroke="#9ca3af" stroke-width="1.2" stroke-dasharray="8,4"/>')
lines.append(f'  <text x="150" y="{ALT_MID+24}" font-size="13" font-weight="600" fill="#16a34a">[已绑定 · 二次免登]</text>')

# ---- 分支1: 首次绑定 ----
msg(548, BK, BR, '302 → B前端 bindUrl?bind_token=xxx', "#ea580c", "arr-orange", sub='bind_token 10分钟有效')
msg(596, BR, BF, '打开系统B的绑定登录页', "#ea580c", "arr-orange")
msg(644, BF, BB, 'POST /api/sso/bindLogin', "#2563eb", "arr-blue", sub='{bindToken, 账号, 密码} 同域 AJAX')
note(690, BB, 'B系统本地认证用户 (自己的账密校验)', 260)
msg(738, BB, BK, 'POST /sso/bind-confirm', "#16a34a", "arr-green", sub='bindToken+appId+appSecret+targetUserId (S2S)')
note(784, BK, '写入绑定关系 user_binding 表', 230)
msg(832, BK, BB, '绑定成功 {source_user_id, state}', "#6b7280", "arr-gray", dashed=True)
msg(878, BB, BF, '签发JWT/Session → 前端跳转工作台', "#6b7280", "arr-gray", dashed=True)

# ---- 分支2: 已绑定免登 ----
msg(958, BK, BR, '302 → B后端 callback?code=xxx&amp;state=yyy', "#ea580c", "arr-orange", sub='授权码 5分钟有效·一次性')
msg(1006, BR, BB, 'GET /sso/callback?code=xxx', "#ea580c", "arr-orange", sub='浏览器页面跳转(非AJAX)')
msg(1054, BB, BK, 'POST /sso/token', "#16a34a", "arr-green", sub='code+appId+appSecret (S2S)')
msg(1102, BK, BB, '{target_user_id, access_token}', "#6b7280", "arr-gray", dashed=True)
note(1146, BB, '为 target_user_id 建立登录态 (免登)', 260)
msg(1188, BB, BF, '302 → /sso-landing?token=jwt → 工作台', "#6b7280", "arr-gray", dashed=True)

# ============ 图例 ============
LX, LY = 60, 1250
lines.append(f'  <rect x="{LX-20}" y="{LY-22}" width="880" height="52" rx="8" fill="#f9fafb" stroke="#e5e7eb" stroke-width="1"/>')
legend = [
    ("#2563eb", "arr-blue", False, '同域 AJAX (前端→自己后端)'),
    ("#ea580c", "arr-orange", False, '浏览器 302 跳转 (非AJAX·无跨域)'),
    ("#16a34a", "arr-green", False, 'server-to-server 后端调用'),
    ("#6b7280", "arr-gray", True, '响应 / 返回'),
]
lx = LX
for color, marker, dashed, label in legend:
    dash = ' stroke-dasharray="6,3"' if dashed else ''
    lines.append(f'  <line x1="{lx}" y1="{LY+4}" x2="{lx+34}" y2="{LY+4}" stroke="{color}" stroke-width="1.6"{dash} marker-end="url(#{marker})"/>')
    lines.append(f'  <text x="{lx+42}" y="{LY+8}" font-size="12" fill="#6b7280">{label}</text>')
    lx += 42 + int(len(label) * 11.2) + 30

lines.append('</svg>')

with open(r'c:\Users\yanx\Desktop\open-coding\open-auth\demos\sso-sequence.svg', 'w', encoding='utf-8') as f:
    f.write('\n'.join(lines))
print("SVG generated successfully:", len(lines), "lines")
