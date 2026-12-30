"""포트폴리오 링크 페이지(/portfolio, /portfolio/automation) 만들기 (12/29, OL-111)

    python3 portfolio/build.py           글(content.py)과 모양(style.css)을 페이지마다 HTML 한 장으로
    python3 portfolio/build.py --fonts   글자를 새로 썼으면: 쓴 글자만 담은 글꼴도 다시 만듦 (pip install fonttools brotli)

화면 사진은 앱에 견본 데이터를 넣고 찍은 것. 핫페퍼와 구글 내용(가게 이름, 사진)이 들어간 화면은 올리지 않음
"""
import html as H
import re
import subprocess
import sys
import tempfile
import urllib.request
from pathlib import Path

from content import *

HERE = Path(__file__).parent
OUT = HERE.parent / "frontend/public/portfolio"


def t(pair, tag="span", cls=""):
    """일본어와 한국어를 나란히 넣음. 안 고른 말은 CSS로 숨김"""
    ja, ko = pair
    ko = ko.replace("<br>", " <br>")  # 휴대폰에서는 줄바꿈을 없애므로 띄어쓰기를 남김
    if ja == ko:
        return ja if tag == "span" and not cls else f'<{tag} class="{cls}">{ja}</{tag}>'
    c = f" {cls}" if cls else ""
    return f'<{tag} class="ja{c}">{ja}</{tag}><{tag} class="ko{c}" lang="ko">{ko}</{tag}>'


# ---- 시스템 구성도 (곧은 화살표만)
def st(pair, attrs):
    if pair[0] == pair[1]:
        return f"<text {attrs}>{pair[0]}</text>"
    return f'<text class="ja" {attrs}>{pair[0]}</text><text class="ko" lang="ko" {attrs}>{pair[1]}</text>'


def box(x, y, w, a, b, kind="", no=None, h=56):
    fill, line, c1, c2 = {"": ("#EEF3FD", "#9DB6E8", "#1D2430", "#55606F"), "out": ("#fff", "#C3CBD8", "#1D2430", "#55606F"),
                          "main": ("#fff", "#2557C7", "#1D2430", "#55606F")}[kind]
    out = (f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="8" fill="{fill}" stroke="{line}" stroke-width="{1.6 if kind == "main" else 1}"/>'
           + st(a, f'x="{x + w / 2:g}" y="{y + 25}" font-size="14.5" font-weight="700" fill="{c1}"')
           + st(b, f'x="{x + w / 2:g}" y="{y + 43}" font-size="12.5" fill="{c2}"'))
    if no:
        out += f'<circle cx="{x + 2}" cy="{y + 2}" r="11.5" fill="#2557C7"/><text x="{x + 2}" y="{y + 6.8}" font-size="13.5" font-weight="700" fill="#fff">{no}</text>'
    return out


same = lambda s: (s, s)
arch = f'''<svg viewBox="-1 -13 914 284" role="img" aria-label="{DESIGN['arch'][0]}">
<defs><marker id="m" viewBox="0 0 10 10" refX="8.5" refY="5" markerWidth="6" markerHeight="6" orient="auto"><path d="M0,0L10,5L0,10z" fill="#55606F"/></marker></defs>
<g text-anchor="middle">
{box(0, 0, 150, ("店舗情報API", "가게 정보 API"), ("ホットペッパー", "핫페퍼"), "out")}
{box(212, 0, 206, ("収集と整理", "수집과 정리"), same("Python, Gemini"), no=1)}
{box(480, 0, 190, same("PostgreSQL"), same("Supabase"), "main")}
{box(732, 0, 180, ("画面", "화면"), same("Next.js, Vercel"), "main")}
{box(212, 104, 206, same("AWS Lambda"), ("1件ずつ送信を依頼", "한 건씩 발송을 요청"))}
{box(480, 104, 432, same("Spring Boot API"), same("Java, Docker, Render"), "main")}
{box(0, 208, 150, ("メールで知らせる", "메일로 알림"), same("DLQ"))}
{box(480, 208, 190, same("AWS SQS"), ("通知のキュー", "알림 큐"), no=2)}
{box(732, 208, 180, same("Redis"), ("1日の利用上限を計数", "하루 이용 한도 계산"), no=3)}
</g>
<g stroke="#55606F" stroke-width="1.5" fill="none" marker-end="url(#m)">
<path d="M150 28H208"/><path d="M418 28H476"/><path d="M670 28H728"/><path d="M575 104V60"/><path d="M822 56V100"/><path d="M418 132H476"/>
<path d="M575 160V204"/><path d="M822 160V204"/><path d="M480 224H315V164"/><path d="M480 248H154"/></g>
<g font-size="12.5" fill="#3D4756">{st(("保存", "저장"), 'x="584" y="85"')}{st(("書き込み", "쓰기"), 'x="831" y="82"')}{st(("一覧を読む", "목록 읽기"), 'x="699" y="-1" text-anchor="middle" font-size="11.5"')}{st(("3回失敗したら", "3번 실패하면"), 'x="398" y="265" text-anchor="middle"')}</g></svg>'''


def img(name, alt):
    """말에 맞는 화면 사진. 안 보이는 쪽은 lazy라서 받지 않음"""
    return "".join(f'<img class="{l}" src="/portfolio/{name}-{l}.jpg" width="741" height="1482" loading="lazy" alt="{a}">' for l, a in zip(("ja", "ko"), alt))


# ---- 오사카 990엔 런치 도감
a = APP_SEC
hero = f'''<header class="hero"><div><span class="tag">{t(a['tag'])}</span><h2 class="t1">{t(a['h'])}</h2><p class="t2">{t(a['sub'])}</p>
<dl class="info">{"".join(f'<div><dt>{t(x)}</dt><dd>{t(y)}</dd></div>' for x, y in a['info'])}</dl>
<p class="go"><a href="/">{t(a['app'])}</a><a class="ja" href="{GH_JA}">{a['code'][0]}</a><a class="ko" lang="ko" href="{GH}">{a['code'][1]}</a></p></div>
<div><div class="shots">{"".join(f'<figure>{img(k, c)}<figcaption>{t(c)}</figcaption></figure>' for k, c in a['shots'])}</div></div></header>
<p class="note">{t(a['note'])}</p>'''

# ---- 나와 Claude가 주고받는 그림: 왼쪽 = 본인, 오른쪽 = Claude. 칸은 순서대로 놓고, 화살표는 앞뒤 칸의 자리로 정함
TALK = '<svg class="talk" viewBox="0 0 20 18" aria-hidden="true"><path d="M3 1.500h14a1.500 1.500 0 0 1 1.500 1.500v8.500a1.500 1.500 0 0 1-1.500 1.500H9l-4.500 3.700V13H3a1.500 1.500 0 0 1-1.500-1.500V3A1.500 1.500 0 0 1 3 1.500z"/></svg>'
ARROW = dict(
    side=(86, 16, "M2 8H83", "77,2 84,8 77,14"),            # 옆으로
    cross=(116, 40, "M112 4L5 36", "10.500,27.500 4,36.300 14.600,39"),  # 다음 줄 건너편으로
    down=(20, 34, "M10 3V30", "4,24 10,31 16,24"),          # 같은 쪽 아래로
    short=(44, 16, "M2 8H41", "35,2 42,8 35,14"),           # 옆으로, 짧게
)
DOWN = '<svg class="ar n" viewBox="0 0 20 26" aria-hidden="true"><path d="M10 2V23"/><polyline points="4,17 10,24 16,17"/></svg>'
TO = '<li class="to" aria-hidden="true"></li>'


def arrow(kind, row, col, flip=False):
    w, h, path, head = ARROW[kind]
    return (f'<svg class="ar w{" flip" if flip else ""}" style="grid-area:{row}/{col}" width="{w}" height="{h}" viewBox="0 0 {w} {h}" aria-hidden="true">'
            f'<path d="{path}"/><polyline points="{head}"/></svg>')


def cell(who, step, no=None, style=""):
    """칸 하나. 대화방이 있으면 칸 위에 이름과 시간을 적음"""
    w, room, when, h, p, tools = step
    head = f'<div class="room">{TALK}<b>{t(room)}</b>{t(when, cls="when")}</div>' if room else f'<em>{t(who[w])}</em>'
    at = f' style="{style}"' if style else ""
    num = f"<i>{no}</i>" if no else ""
    return f'<div class="bx {w}"{at}>{head}<h4>{num}{t(h)}</h4><p>{t(p)}</p>' + (f'<small>{t(tools)}</small>' if tools else "") + "</div>"


def duo(me, cc, steps, sys=None, cls="duo"):
    """steps: (누가, 대화방, 언제, 제목, 설명, 쓰는 것)"""
    who = dict(me=me[0], cc=cc[0], sys=sys)
    out = f'<p class="who me"><b>{t(me[0])}</b>{t(me[1])}</p><p class="who cc"><b>{t(cc[0])}</b>{t(cc[1])}</p>'
    row, last, full = 1, None, True
    for i, step in enumerate(steps, 1):
        col = 1 if step[0] == "me" else 3
        wide = i == len(steps) and full  # 마지막 칸이 줄에 혼자 남으면 끝까지 넓게
        if full or col == last:  # 새 줄
            if last:
                out += DOWN + (arrow("down", row + 1, last) if col == last or wide else arrow("cross", row + 1, 2, flip=col == 3))
            row, full = row + (2 if last else 1), False
        else:
            out += DOWN + arrow("side", row, 2, flip=col == 1)
            full = True
        out += cell(who, step, i, f"grid-area:{row}/" + (f"1/{row + 1}/4" if wide else str(col)))
        last = col
    return f'<div class="{cls}">{out}</div>'


# ---- 여러 곳의 정보가 한 방으로 모이는 그림
ICON = dict(
    mail='<path d="M2 4.500h16v11.500H2z"/><path d="M2.500 5l7.500 6 7.500-6"/>',
    cal='<path d="M2.500 4h15v13h-15z"/><path d="M2.500 8.300h15M6.500 2v3.700M13.500 2v3.700"/>',
    table='<path d="M2.500 3.500h15v13h-15z"/><path d="M2.500 7.800h15M2.500 12.200h15M7.500 3.500v13"/>',
    note='<path d="M4 2.500h12v15H4z"/><path d="M7 6.800h6M7 10h6M7 13.200h3.500"/>',
)
JOIN = ('<div class="join" aria-hidden="true"><svg viewBox="0 0 100 100" preserveAspectRatio="none"><path d="M0 11.200H42V88.800H0M0 37.100H42M0 62.900H42M42 50H100"/></svg>'
        '<svg viewBox="0 0 8 14"><path d="M1 1l6 6-6 6"/></svg></div>')


def hub(me, cc, x):
    who = dict(me=me[0], cc=cc[0])
    inputs = "".join(f'<li><svg class="ic" viewBox="0 0 20 20" aria-hidden="true">{ICON[k]}</svg><div><b>{t(a)}</b>{t(b)}</div></li>' for k, a, b in x["inputs"])
    return (f'<h4 class="part">{t(x["h"])}</h4><p class="lead">{t(x["p"])}</p><div class="hub rooms"><ul>{inputs}</ul>{JOIN}{DOWN}{cell(who, x["cc"])}'
            f'{arrow("short", 1, 4)}{DOWN}{cell(who, x["me"])}</div>')


s = AI_SEC
s_ai = f'''<section id="ai"><h3 class="h">{t(s['h'])}</h3><p class="lead">{t(s['lead'])} <span class="key">{t(KEY)}</span></p>
{duo(s['me'], s['cc'], [(w, None, None, h, p, (x, x) if isinstance(x, str) else x) for w, h, p, x in s['steps']], s['sys'])}</section>'''

d = DESIGN


def prob(i, p):
    head = f'<h4><b class="no">{i}</b>{t(p["n"], cls="big" if p["h"] else "")}</h4>' + (f'<p class="what">{t(p["h"])}</p>' if p["h"] else "")
    bars = ""
    if "bars" in p:
        bars = '<div class="bars">' + "".join(f'{t(n)}<i class="{"g" if v < 30 else ""}" style="--v:{v / 30:.0%}"></i><b>{v}/30</b>' for n, v in p["bars"]) + f'<small>{t(p["cap"])}</small></div>'
    return f'<article>{head}<p>{t(p["p"])}</p>{bars}</article>'


s_des = f'''<section id="design"><h3 class="h">{t(d['h'])}</h3><div class="arch" tabindex="0">{arch}</div>
<div class="hi">{"".join(prob(i, p) for i, p in enumerate(d['items'], 1))}</div></section>'''


PERSON = '<circle cx="7" cy="4" r="3.600"/><path d="M.6 17v-2.200a6.400 6.400 0 0 1 12.800 0V17z"/>'


def people(left, n, most):
    """한 사람 = 그림 하나. 진한 그림 = 나간 고객"""
    dark = ' class="o"'
    return (f'<svg class="ppl" viewBox="0 0 {most * 20 - 6} 17" aria-hidden="true">'
            + "".join(f'<use href="#p" x="{i * 20}"{dark if i < left else ""}/>' for i in range(n)) + "</svg>")


def result(q):
    """앞뒤 결과: 비율, 사람 수, 사람 그림"""
    most = max(n for _, _, n in q["rows"])
    rows = "".join(f'<li>{t(name, "b")}<strong>{left / n:.0%}</strong>{t((f"{n}人のうち{left}人", f"{n}명 중 {left}명"), "small")}{people(left, n, most)}</li>' for name, left, n in q["rows"])
    return f'<div class="out"><h6><svg viewBox="0 0 14 17" aria-hidden="true"><g id="p">{PERSON}</g></svg>{t(q["out"])}</h6><ul>{rows}</ul><p>{t(q["also"])}</p></div>'


def decided(q):
    """고친 일 하나를 왼쪽에서 오른쪽으로. 파란 칸 = 바꾼 것(me번째, 없으면 마지막). 글이 아니라 숫자면 크게"""
    me = q.get("me", len(q["steps"]) - 1)
    steps = TO.join(f'<li{" class=me" if i == me else ""}>{t(a, "b")}{f"<strong>{b}</strong>" if isinstance(b, str) else t(b, "div")}{t(c, "small")}</li>' for i, (a, b, c) in enumerate(q["steps"]))
    return (f'<div class="decided">{t(q["h"], "h5")}<ol class="flow">{steps}</ol>{result(q) if "rows" in q else ""}'
            f'<p>{t(q["note"])} <a href="{GH}/{q["link"][0]}">{q["link"][1]}</a></p></div>')


def flow(x):
    out = f'<div><h4>{t(x["h"])}{t(x["when"], cls="when") if "when" in x else ""}</h4>'
    if "p" in x:
        out += f'<p class="desc">{t(x["p"])}</p>'
    widest = max(x["flow"], key=lambda c: max(map(len, c[0].split("<br>"))))
    chips = TO.join(f"<li{' class=wide' if c is widest and len(x['flow']) > 3 else ''}>{t(c, 'div')}</li>" for c in x["flow"])
    out += f'<ol class="flow">{chips}{TO}<li class="me">{t(x["me"], "div")}</li></ol>'
    if "note" in x:
        links = "".join(f' <a href="{GH}/{u}">{n}</a>' for u, n in x.get("links", []))
        out += f'<p>{t(x["note"])}{links}</p>'
    if "decided" in x:
        out += "".join(map(decided, x["decided"]))
    if "safe" in x:
        out += f'<div class="safe"><b>{t(x["safe"]["h"])}</b><ul>{"".join(f"<li>{t(y)}</li>" for y in x["safe"]["li"])}</ul></div>'
    return out + "</div>"


auto = lambda items: f'<div class="auto">{"".join(flow(x) for x in items)}</div>'
s_ops = f'<section id="ops"><h3 class="h">{t(OPS["h"])}</h3>{auto(OPS["items"])}</section>'

b = BETA
cards = "".join(f'<li><div class="say">{t(src, "b")}{t(said, "p")}</div>{t(did, "div", "did")}{t(got, "small")}</li>' for src, said, did, got in b["cards"])
links = " ".join(f'<a href="{GH}/{u}">{n}</a>' for u, n in b["links"])
s_beta = f'<section id="beta"><h3 class="h">{t(b["h"])}</h3><p class="lead">{t(b["lead"])}</p><ol class="beta">{cards}</ol><p class="src">{t(b["note"])} {links}</p></section>'

# ---- 실생활 자동화
job, tube, daily = LIFE["job"], LIFE["tube"], LIFE["daily"]


def lane(name, when, todo, me):
    return (f'<ol class="flow lane"><li class="room"><div><b>{TALK}{t(name)}</b>{t(when)}</div></li>{TO}'
            + TO.join(f"<li>{t(x, 'div')}</li>" for x in todo) + f'{TO}<li class="me">{t(me, "div")}</li></ol>')


life = f'''<header class="head"><h2 class="t1">{t(LIFE['h'])}</h2><p class="t2">{t(LIFE['sub'])}</p></header>
<section id="job"><h3 class="h">{t(job['h'])}</h3><p class="lead">{t(job['lead'])} <span class="key">{t(KEY)}</span></p><h4 class="part">{t(job['part'])}</h4>{duo(job['me'], job['cc'], job['steps'], cls='duo rooms')}
{hub(job['me'], job['cc'], job['hub'])}</section>
<section id="youtube"><h3 class="h">{t(tube['h'])}</h3><p class="lead">{t(tube['lead'])}</p>{duo(job['me'], job['cc'], tube['steps'], cls='duo rooms')}</section>
<section id="daily"><h3 class="h">{t(daily['h'])}</h3><div class="lanes">{"".join(lane(*x) for x in daily['rows'])}</div></section>'''
BODY = dict(app="\n".join((hero, s_ai, s_des, s_ops, s_beta)), life=life)

CSS = (HERE / "style.css").read_text(encoding="utf-8")
JS = '''(function(){var r=document.documentElement,b=document.querySelectorAll("[data-set]"),n=document.querySelectorAll("nav a"),T={ja:"%s",ko:"%s"};
function set(l){r.dataset.lang=l;r.lang=l;document.title=T[l];b.forEach(function(x){x.setAttribute("aria-pressed",String(x.dataset.set===l))});n.forEach(function(x){x.search=l==="ko"?"?lang=ko":""})}
b.forEach(function(x){x.onclick=function(){set(x.dataset.set);history.replaceState(null,"",(x.dataset.set==="ko"?"?lang=ko":location.pathname)+location.hash)}});
if(new URLSearchParams(location.search).get("lang")==="ko")set("ko")})()'''


def page(key):
    m = PAGES[key]
    nav = "".join(f'<a href="/{PAGES[k]["path"]}"{" aria-current=page" if k == key else ""}>{t(n)}</a>' for k, n in TOP["nav"])
    return f'''<!doctype html>
<html lang="ja" data-lang="ja" translate="no">
<head>
<meta charset="utf-8">
<meta name="google" content="notranslate">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>{m['title'][0]}</title>
<meta name="description" content="{m['desc']}">
<meta name="robots" content="noindex">
<meta property="og:type" content="website">
<meta property="og:title" content="{m['title'][0]}">
<meta property="og:description" content="{m['desc']}">
<meta property="og:url" content="{APP}{m['path']}">
<meta property="og:image" content="{APP}portfolio/og.png">
<meta name="twitter:card" content="summary_large_image">
<link rel="icon" href="/icons/icon-192.png">
<style>
{CSS}</style>
</head>
<body>
<div class="wrap">
<div class="top"><h1>{t(TOP['h'])}</h1><p class="name">{"".join(f"<span>{t(w)}</span>" for w in TOP['who'])}</p>
<div class="lang"><button type="button" data-set="ja" lang="ja" aria-pressed="true">日本語</button><button type="button" data-set="ko" lang="ko" aria-pressed="false">한국어</button></div></div>
<nav>{nav}</nav>
<main>
{BODY[key]}
</main>
</div>
<script>{JS % m['title']}</script>
</body>
</html>
'''


HTML = {k: page(k) for k in PAGES}


def body_text(lang, key=None):
    """화면에 보이는 글자만 (lang: ja 또는 ko, key가 없으면 두 페이지 모두)"""
    other = "ko" if lang == "ja" else "ja"
    out = ""
    for k, h in HTML.items():
        if key in (None, k):
            body = re.sub(rf'<(\w+) class="{other}[ "][^>]*>.*?</\1>', "", h[h.index("<body>"):h.index("<script>")], flags=re.S)
            out += re.sub(r"<[^>]+>", " ", body)
    return re.sub(r"\s+", " ", H.unescape(out))


# 일본어는 BIZ UDPGothic, 한국어는 Pretendard (둘 다 SIL OFL). 쓴 글자만 남겨 한 벌 수 MB를 수십 KB로
FONTS = {
    "ja-regular": "https://raw.githubusercontent.com/google/fonts/main/ofl/bizudpgothic/BIZUDPGothic-Regular.ttf",
    "ja-bold": "https://raw.githubusercontent.com/google/fonts/main/ofl/bizudpgothic/BIZUDPGothic-Bold.ttf",
    "ko-regular": "https://raw.githubusercontent.com/orioncactus/pretendard/main/packages/pretendard/dist/public/static/alternative/Pretendard-Regular.ttf",
    "ko-bold": "https://raw.githubusercontent.com/orioncactus/pretendard/main/packages/pretendard/dist/public/static/alternative/Pretendard-Bold.ttf",
}
CHARS = {l: "".join(sorted(set(body_text(l)))) for l in ("ja", "ko")}


def fonts():
    for name, url in FONTS.items():
        with tempfile.TemporaryDirectory() as tmp:
            ttf = Path(tmp) / "font.ttf"
            urllib.request.urlretrieve(url, ttf)
            subprocess.run(["pyftsubset", str(ttf), f"--text={CHARS[name[:2]]}", "--flavor=woff2", "--layout-features=palt,kern",
                            "--name-IDs=0,13,14", f"--output-file={OUT}/{name}.woff2"], check=True)


def missing(lang):
    """새로 쓴 글자가 글꼴에 없으면 그 글자만 다른 글꼴로 보임"""
    try:
        from fontTools.ttLib import TTFont
    except ImportError:
        return ""
    f = OUT / f"{lang}-regular.woff2"
    have = TTFont(f).getBestCmap() if f.exists() else {}
    return "".join(c for c in CHARS[lang] if ord(c) > 32 and ord(c) not in have and c not in "日本語한국어")


for k, name in (("app", "index.html"), ("life", "automation.html")):
    (OUT / name).write_text(HTML[k], encoding="utf-8")
    print(f"{name}: 일본어 {len(body_text('ja', k).replace(' ', ''))}자, 한국어 {len(body_text('ko', k).replace(' ', ''))}자, {len(HTML[k].encode()) // 1024}KB")
if "--fonts" in sys.argv:
    fonts()
for l in ("ja", "ko"):
    if missing(l):
        print(f"글꼴에 없는 글자({l}):", missing(l), "→ --fonts를 붙여서 다시")
