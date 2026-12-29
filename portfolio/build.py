"""포트폴리오 링크 페이지(/portfolio) 만들기 (12/29, OL-111)

    python3 portfolio/build.py           글(content.py) · 모양(style.css)을 HTML 한 장으로
    python3 portfolio/build.py --fonts   글자를 새로 썼으면: 쓴 글자만 담은 글꼴도 다시 만듦 (pip install fonttools brotli)

화면 사진은 앱에 견본 데이터를 넣고 찍은 것. 핫페퍼 · 구글 내용(가게 이름, 사진)이 들어간 화면은 올리지 않음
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

def t(pair, tag="span", cls="", raw=True):
    """일본어 · 한국어 짝을 나란히 넣음. 안 고른 말은 CSS로 숨김"""
    if pair is None: return ""
    c = f" {cls}" if cls else ""
    ja, ko = pair
    return f'<{tag} class="ja{c}">{ja}</{tag}><{tag} class="ko{c}" lang="ko">{ko}</{tag}>'

# ---- 앱과 같은 7세그먼트 전광판 (frontend/components/FirstRun.tsx)
ON = ["abcdef", "bc", "abdeg", "abcdg", "bcfg", "acdfg", "acdefg", "abc", "abcdefg", "abcdfg"]
W, HH, T_, G, STEP = 24, 40, 5.5, 1.2, 32
LONG, TALL = W - T_ - 2 * G, HH / 2 - T_ / 2 - 2 * G
SEG = dict(a=(T_/2+G, 0, LONG, T_), g=(T_/2+G, (HH-T_)/2, LONG, T_), d=(T_/2+G, HH-T_, LONG, T_),
           f=(0, T_/2+G, T_, TALL), b=(W-T_, T_/2+G, T_, TALL), e=(0, HH/2+G, T_, TALL), c=(W-T_, HH/2+G, T_, TALL))
def led(n):
    ds = str(n); w = len(ds) * STEP - (STEP - W); out = ""
    for i, d in enumerate(ds):
        for k, (x, y, sw, sh) in SEG.items():
            op = "1" if k in ON[int(d)] else ".12"
            out += f'<rect x="{i*STEP+x:g}" y="{y:g}" width="{sw:g}" height="{sh:g}" rx="{T_/2}" opacity="{op}"/>'
    return f'<svg class="led" viewBox="0 0 {w} {HH}" width="{w}" height="{HH}" fill="#FF6A3D" aria-hidden="true">{out}</svg>'

# ---- 앱의 마스코트 식권이 얼굴 (frontend/components/Shokken.tsx, mood=found)
FACE = ('<svg class="face" viewBox="66 88 68 40" aria-hidden="true"><g fill="none" stroke="#1F1F1C" stroke-width="4.5" stroke-linecap="round" stroke-linejoin="round">'
        '<path d="M79 103 q6 -10 12 0 M109 103 q6 -10 12 0"/></g><ellipse cx="77" cy="113" rx="7" ry="4.5" fill="#FF6A3D" fill-opacity=".28"/><ellipse cx="123" cy="113" rx="7" ry="4.5" fill="#FF6A3D" fill-opacity=".28"/>'
        '<path d="M90 112 h20 q0 13 -10 13 q-10 0 -10 -13z" fill="#1F1F1C"/><path d="M95 121 q5 -4 10 0 q-5 5 -10 0z" fill="#FF6A3D"/></svg>')
ARM = '<svg class="arm {s}" viewBox="0 0 24 26" aria-hidden="true"><path d="M24 18 q-12 -2 -15 -12" fill="none" stroke="#1F1F1C" stroke-width="2.6" stroke-linecap="round"/><circle cx="8.5" cy="5" r="3.6" fill="#fff" stroke="#1F1F1C" stroke-width="2"/></svg>'

# ---- 시스템 구성도
A = dict(hp=(("ホットペッパー", "핫페퍼"), ("店舗情報API", "가게 정보 API")), py=(("Python 収集", "Python 수집"), ("GitHub Actions、1日2回", "GitHub Actions, 하루 2번")),
         ai=(("Geminiで整理", "Gemini로 정리"), ("週1回、原文と照合", "주 1번, 원문과 대조")), db=(("Supabase PostgreSQL",)*2, ("RLS、pg_cron", "RLS, pg_cron")),
         gm=(("Gemini＋Googleマップ", "Gemini＋구글 지도"), ("代表メニュー（保存しない）", "대표 메뉴 (저장 안 함)")), api=(("Spring Boot 4.2 API",)*2, ("Java 17、Docker、Render", "Java 17, Docker, Render")),
         web=(("Next.js 画面", "Next.js 화면"), ("TypeScript、Vercel、PWA", "TypeScript, Vercel, PWA")), dlq=(("DLQ → メール", "DLQ → 메일"), ("失敗の見落とし防止", "실패 놓침 방지")),
         sqs=(("AWS SQS",)*2, ("通知のキュー", "알림 큐")), lam=(("AWS Lambda",)*2, ("通知ワーカー", "알림 워커")), red=(("Redis",)*2, ("1日の利用上限を計数", "하루 이용 한도 계산")))
L = dict(l1=("一覧は直接読む", "목록은 직접 읽음"), l2=("書き込み", "쓰기"), l3=("都度問い合わせ", "그때마다 조회"), l4=("保存", "저장"), l5=("コミット後", "커밋 뒤"), l6=("1件ずつ依頼", "한 건씩 요청"), l7=("3回失敗", "3번 실패"))
def st(pair, attrs):
    if pair[0] == pair[1]: return f"<text {attrs}>{pair[0]}</text>"
    return f'<text class="ja" {attrs}>{pair[0]}</text><text class="ko" lang="ko" {attrs}>{pair[1]}</text>'
def box(x, y, w, h, k, style=""):
    fill, s, c1, c2 = {"": ("#EEF3FC", "#2457C5", "#1B2233", "#55606F"), "out": ("#fff", "#9AA6B6", "#1B2233", "#55606F"), "main": ("#2457C5", "#2457C5", "#fff", "#E4ECFD")}[style]
    a, b = A[k]
    return (f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="6" fill="{fill}" stroke="{s}"/>'
            + st(a, f'x="{x+w/2:g}" y="{y+h/2-2.5:g}" font-size="11" font-weight="700" fill="{c1}"') + st(b, f'x="{x+w/2:g}" y="{y+h/2+11:g}" font-size="9.2" fill="{c2}"'))
arch = f'''<svg viewBox="0 0 680 232" role="img" aria-label="{DESIGN['arch'][0]}">
<defs><marker id="ar" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="6.5" markerHeight="6.5" orient="auto"><path d="M0,0L10,5L0,10z" fill="#55606F"/></marker></defs>
<g text-anchor="middle">{box(2,3,126,40,'hp','out')}{box(172,3,140,40,'py')}{box(356,3,126,40,'ai')}{box(534,3,144,40,'db','main')}
{box(2,95,138,40,'gm','out')}{box(222,95,212,40,'api','main')}{box(534,95,144,40,'web')}
{box(2,189,126,40,'dlq')}{box(186,189,122,40,'sqs')}{box(356,189,122,40,'lam')}{box(534,189,144,40,'red')}</g>
<g stroke="#55606F" stroke-width="1.3" fill="none" marker-end="url(#ar)"><path d="M128,23H170"/><path d="M312,23H354"/><path d="M482,23H532"/><path d="M620,43V93"/><path d="M534,115H436"/><path d="M222,115H142"/>
<path d="M420,95L540,45"/><path d="M247,135V187"/><path d="M308,209H354"/><path d="M417,189V137"/><path d="M186,209H130"/><path d="M434,131L540,187"/></g>
<g font-size="9.6" fill="#3D4756">{st(L['l1'],'x="613" y="73" text-anchor="end"')}{st(L['l2'],'x="485" y="109" text-anchor="middle"')}{st(L['l3'],'x="181" y="109" text-anchor="middle"')}
{st(L['l4'],'x="452" y="69" text-anchor="middle"')}{st(L['l5'],'x="241" y="166" text-anchor="end"')}{st(L['l6'],'x="411" y="166" text-anchor="end"')}{st(L['l7'],'x="157" y="203" text-anchor="middle"')}</g></svg>'''

def img(name, alt, h_ja=1482, h_ko=1482):
    """말에 맞는 화면 사진. 안 보이는 쪽은 lazy라서 받지 않음"""
    return "".join(f'<img class="{l}" src="/portfolio/{name}-{l}.jpg" width="741" height="{h}" loading="lazy" alt="{a}">'
                   for l, h, a in (("ja", h_ja, alt[0]), ("ko", h_ko, alt[1])))


pr = lambda n: f'<a class="pr" href="{PR(n)}">PR #{n}</a>'

def sec(id_, body): return f'<section id="{id_}">{body}</section>'

# ---- 발매기
keys = "".join(f'<li><a class="key{" lit" if k == "ai" else ""}" href="#{k}">{t(n, cls="n")}{t(v, cls="v")}</a></li>' for k, n, v in KEYS)
def machine(minutes):
    return f'''<header class="machine">
<div class="face-text"><p class="who">{t(HERO['who'])}</p><h1>{t(HERO['h1'])}</h1><p class="sum">{t(HERO['p'])}</p>
<p class="go"><a href="/">{t(HERO['app'])}</a><a href="{GH}">{t(HERO['code'])}</a></p></div>
<nav aria-label="{HERO['nav'][0]}"><div class="panel"><span class="lcd">{led(minutes)}{t(HERO['led'])}</span><i class="coin"></i></div><ul>{keys}</ul></nav>
<div class="slot" aria-hidden="true"></div></header>'''

app = APP_SEC
s_app = sec("app", f'''<h2>{t(app['h'])}</h2><p class="lead">{t(app['lead'])}</p>
<div class="shots">{"".join(f'<figure>{img(k, c)}<figcaption>{t(c)}</figcaption></figure>' for k, c in app['shots'])}</div>
<p class="note">{t(app['note'])}</p><dl class="facts">{"".join(f'<div><dt>{t(a)}</dt><dd>{t(b)}</dd></div>' for a, b in app['facts'])}</dl>''')

def step(i, s):
    me = s["who"] == "me"
    b = f'<h3><b>{i}</b>{t(s["h"])}</h3>'
    if "q" in s: b += f'<p class="q">{t((f"「{s["q"][0]}」", f"“{s["q"][1]}”"))}</p>'
    if "p" in s: b += f'<p>{t(s["p"])}</p>'
    if "li" in s: b += "<ul>" + "".join(f"<li>{t(x)}</li>" for x in s["li"]) + "</ul>"
    if "pr" in s or "tools" in s: b += f'<p class="meta">{pr(s["pr"]) if "pr" in s else ""}{("<span>" + s["tools"] + "</span>") if "tools" in s else ""}</p>'
    return f'<li class="{s["who"]}"><span class="sr">{t(ME if me else CC)}</span>{b}</li>'
a = AI_SEC
s_ai = sec("ai", f'''<h2>{t(a['h'])}</h2><p class="lead">{t(a['lead'])}</p>
<div class="rally">
<div class="from"><h3>{t(a['start'])}</h3><ul>{"".join(f"<li>{t(x)}</li>" for x in a['start_items'])}</ul><p>{t(a['start_case'])}</p></div>
<div class="lanes" aria-hidden="true"><p class="me"><b>{t(ME)}</b>{t(a['me_role'])}</p><p class="cc"><b>{t(CC)}</b>{t(a['cc_role'])}</p></div>
<ol class="steps">{"".join(step(i + 1, s) for i, s in enumerate(a['steps']))}</ol>
<div class="result"><p>{t(a['result'])}</p><figure>{img("guess", a['result_cap'], 460, 528)}<figcaption>{t(a['result_cap'])}</figcaption></figure></div>
<div class="after"><h3>{t(a['after'])}</h3><ol>{"".join(f'<li{" class=me" if w[0] == "自分" else ""}><b>{t(n)}</b>{t(w)}</li>' for n, w in a['chain'])}</ol></div>
</div>
<h3 class="sub">{t(a['rules_h'])}</h3><dl class="pairs">{"".join(f'<div><dt>{t(x)}</dt><dd>{t(y)}</dd></div>' for x, y in a['rules'])}</dl>''')

e = ERR
line = "".join(f'<li{" class=me" if w[0] == "自分" else ""}><time>{c}</time><b>{t(w)}</b><span>{t(d)}{f" <a href={GH}/{l[0]}>{l[1]}</a>" if l else ""}</span></li>' for c, w, d, l in e["line"])
s_err = sec("error", f'''<h2>{t(e['h'])}</h2><p class="lead">{t(e['lead'])}</p>
<h3 class="sub">{t(e['rec'])}</h3><p class="note">{t(e['rec_note'])} {t(e['lang'])}</p><ol class="line">{line}</ol>
<h3 class="sub">{t(e['safe_h'])}</h3><dl class="pairs">{"".join(f'<div><dt>{t(x)}</dt><dd>{t(y)}</dd></div>' for x, y in e['safe'])}</dl>
<div class="story"><h3>{t(e['story_h'])}</h3>{"".join(f"<p>{t(x)}</p>" for x in e['story'])}<p class="meta">{pr(e['story_pr'])}</p></div>''')

d = DESIGN
def prob(p):
    rows = "".join(f'<div><dt>{t(lb)}</dt><dd>{t(r)}</dd></div>' for lb, r in zip(d["labels"], p["rows"]) if r)
    bars = ""
    if "bars" in p:
        bars = '<div class="bars" aria-hidden="true">' + "".join(f'<p>{t(n)}<i style="--v:{v/30:.3f}"></i><b>{v}/30</b></p>' for n, v in p["bars"]) + "</div>"
    return f'<article><h3>{t(p["h"])}</h3><div><dl>{rows}</dl>{bars}</div></article>'
s_des = sec("design", f'''<h2>{t(d['h'])}</h2><div class="arch" tabindex="0">{arch}</div>
<div class="probs">{"".join(prob(p) for p in d['items'])}</div>
<h3 class="sub">{t(d['ops_h'])}</h3><dl class="pairs">{"".join(f'<div><dt>{t(x)}</dt><dd>{t(y)}</dd></div>' for x, y in d['ops'])}</dl>''')

c = DEC
s_dec = sec("decision", f'''<h2>{t(c['h'])}</h2><dl class="pairs dec">{"".join(f'<div><dt>{t(x)}</dt><dd>{t(y)}</dd></div>' for x, y in c['items'])}</dl>
<h3 class="sub">{t(c['learn_h'])}</h3><ul class="learn">{"".join(f"<li>{t(x)}</li>" for x in c['learn'])}</ul>''')

y = DAILY
cols = y["cols"]
s_day = sec("daily", f'''<h2>{t(y['h'])}</h2><p class="lead">{t(y['lead'])}</p>
<table><thead><tr>{"".join(f'<th scope="col"{" class=me" if i == 3 else ""}>{t(x)}</th>' for i, x in enumerate(cols))}</tr></thead><tbody>{"".join(
    f'<tr><th scope="row">{t(n)}<small>{t(w)}</small></th><td><em>{t(cols[1])}</em>{t(do)}</td><td><em>{t(cols[2])}</em>{t(safe)}</td><td class="me"><em>{t(cols[3])}</em>{t(me)}</td></tr>' for n, w, do, safe, me in y["rows"])}</tbody></table>''')

CSS = (HERE / "style.css").read_text(encoding="utf-8")
JS = '''(function(){var r=document.documentElement,b=document.querySelectorAll("[data-set]"),T={ja:"%s",ko:"%s"};
function set(l){r.dataset.lang=l;r.lang=l;document.title=T[l];b.forEach(function(x){x.setAttribute("aria-pressed",String(x.dataset.set===l))})}
b.forEach(function(x){x.onclick=function(){set(x.dataset.set);history.replaceState(null,"",(x.dataset.set==="ko"?"?lang=ko":location.pathname)+location.hash)}});
if(new URLSearchParams(location.search).get("lang")==="ko")set("ko");
var k=document.querySelector(".back");if(window.IntersectionObserver)new IntersectionObserver(function(e){k.classList.toggle("on",!e[0].isIntersecting)}).observe(document.querySelector(".machine"))})()''' % META["title"]

def page(minutes):
    return f'''<!doctype html>
<html lang="ja" data-lang="ja" translate="no">
<head>
<meta charset="utf-8">
<meta name="google" content="notranslate">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>{META['title'][0]}</title>
<meta name="description" content="{META['desc']}">
<meta name="robots" content="noindex">
<meta property="og:type" content="website">
<meta property="og:title" content="{META['title'][0]}">
<meta property="og:description" content="{META['desc']}">
<meta property="og:url" content="{APP}portfolio">
<meta property="og:image" content="{APP}portfolio/og.png">
<meta name="twitter:card" content="summary_large_image">
<link rel="icon" href="/icons/icon-192.png">
<link rel="preload" href="/portfolio/bizud-bold.woff2" as="font" type="font/woff2" crossorigin>
<style>
{CSS}</style>
</head>
<body>
<div class="top" id="top"><button type="button" data-set="ja" lang="ja" aria-pressed="true">日本語</button><button type="button" data-set="ko" lang="ko" aria-pressed="false">한국어</button></div>
{machine(minutes)}
<main class="paper">
<p class="hello">{ARM.format(s="l")}{ARM.format(s="r")}{FACE}{t(HERO['legend'], cls="lg")}</p>
{s_app}
{s_ai}
{s_err}
{s_des}
{s_dec}
{s_day}
<footer><p>{t(FOOT['made'])}</p><p><a href="#top">{t(FOOT['back'])}</a></p></footer>
</main>
<a class="back" href="#top">{t(FOOT['menu'])}</a>
<script>{JS}</script>
</body>
</html>
'''


def body_text(page_html):
    """화면에 보이는 일본어 글자만"""
    body = page_html[page_html.index("<body>"):page_html.index("<script>")]
    body = re.sub(r'<(\w+) class="ko[^>]*>.*?</\1>', "", body, flags=re.S)
    return re.sub(r"\s+", "", H.unescape(re.sub(r"<[^>]+>", "", body)))


def used_chars(page_html):
    """글꼴에 필요한 글자 (한글은 휴대폰 글꼴을 써서 뺌)"""
    shown = re.sub(r"<(style|script).*?</\1>", "", page_html, flags=re.S)
    return "".join(c for c in sorted(set(shown)) if not "\uac00" <= c <= "\ud7a3")


def missing_chars(page_html):
    """새로 쓴 글자가 글꼴에 없으면 그 글자만 다른 글꼴로 보임"""
    try:
        from fontTools.ttLib import TTFont
    except ImportError:
        return ""
    have = TTFont(OUT / "bizud-regular.woff2").getBestCmap()
    return "".join(c for c in used_chars(page_html) if ord(c) > 32 and ord(c) not in have)


def fonts(page_html):
    """BIZ UDPGothic(SIL OFL)에서 이 페이지에 쓴 글자만 남김: 한 벌 4.6MB → 약 75KB"""
    chars = used_chars(page_html)
    for weight in ("Regular", "Bold"):
        with tempfile.TemporaryDirectory() as tmp:
            ttf = Path(tmp) / "font.ttf"
            urllib.request.urlretrieve(f"https://raw.githubusercontent.com/google/fonts/main/ofl/bizudpgothic/BIZUDPGothic-{weight}.ttf", ttf)
            subprocess.run(["pyftsubset", str(ttf), f"--text={chars}", "--flavor=woff2", "--layout-features=palt,kern",
                            f"--output-file={OUT}/bizud-{weight.lower()}.woff2"], check=True)


minutes = max(1, round(len(body_text(page(9))) / 550))  # 1분에 550자
result = page(minutes)
(OUT / "index.html").write_text(result, encoding="utf-8")
print(f"일본어 {len(body_text(result))}자, 약 {minutes}분, {len(result.encode()) // 1024}KB")
if "--fonts" in sys.argv:
    fonts(result)
if missing_chars(result):
    print("글꼴에 없는 글자:", missing_chars(result), "→ --fonts를 붙여서 다시")
