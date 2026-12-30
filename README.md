<div align="center">

<img src="frontend/public/og.png" alt="오사카 990엔 점심 도감" width="720" />

# 🍱 오사카 990엔 점심 도감

**오사카에서 지금 점심 영업 중인 990엔 이하 가게를 근처에서 골라 주는 웹 앱**

[앱 열어 보기](https://osaka-lunch-app.vercel.app) · [만든 과정](https://osaka-lunch-app.vercel.app/portfolio?lang=ko) · [日本語](README.ja.md)

[![Frontend CI](https://github.com/bettsLee/osaka_lunch_app/actions/workflows/frontend-ci.yml/badge.svg)](https://github.com/bettsLee/osaka_lunch_app/actions/workflows/frontend-ci.yml)
[![Backend CI](https://github.com/bettsLee/osaka_lunch_app/actions/workflows/backend-ci.yml/badge.svg)](https://github.com/bettsLee/osaka_lunch_app/actions/workflows/backend-ci.yml)
[![Collect Shops](https://github.com/bettsLee/osaka_lunch_app/actions/workflows/collect-shops.yml/badge.svg)](https://github.com/bettsLee/osaka_lunch_app/actions/workflows/collect-shops.yml)

![Next.js](https://img.shields.io/badge/Next.js_15-000000?logo=nextdotjs&logoColor=white)
![TypeScript](https://img.shields.io/badge/TypeScript-3178C6?logo=typescript&logoColor=white)
![Tailwind CSS](https://img.shields.io/badge/Tailwind_CSS-06B6D4?logo=tailwindcss&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot_4.2-6DB33F?logo=springboot&logoColor=white)
![Java](https://img.shields.io/badge/Java_17-007396?logo=openjdk&logoColor=white)
![Supabase](https://img.shields.io/badge/Supabase_PostgreSQL-3FCF8E?logo=supabase&logoColor=white)
![Redis](https://img.shields.io/badge/Redis-FF4438?logo=redis&logoColor=white)
![AWS](https://img.shields.io/badge/AWS-232F3E)
![Python](https://img.shields.io/badge/Python-3776AB?logo=python&logoColor=white)
![Gemini](https://img.shields.io/badge/Gemini-8E75B2?logo=googlegemini&logoColor=white)
![Google Maps Platform](https://img.shields.io/badge/Google_Maps_Platform-4285F4?logo=googlemaps&logoColor=white)

</div>

## 만든 이유

일본에서 점심을 고를 때마다 구글맵에서 가게별 영업시간과 가격을 하나하나 확인해야 해서 번거로웠습니다.

이 문제를 직접 풀어 보려고 기획부터 개발, 출시, 운영까지 혼자 진행하고 있습니다.

## 주요 기능

- 현재 위치 근처에서 **오늘 점심 영업 중인 가게만** 보여 줍니다. 가격 상한은 790엔, 990엔, 1,190엔 중에서 고를 수 있습니다.
- 룰렛, 목록, 지도 중 편한 방식으로 고르고, 걸어서 몇 분인지와 점심 마감 시간, 가격대를 한 화면에서 확인합니다.
- 가게 종류(라멘, 일식, 중식 등)와 걸어갈 거리로 좁혀 볼 수 있고, 지도 핀에도 종류 그림이 붙어 무슨 가게인지 바로 보입니다. 베타 설문에서 나온 요청입니다.
- 결과 카드에서 점심 가격과 그 근거가 된 **가게 글 원문 한 줄**, 구글 지도에서 찾은 **대표 메뉴 · 가격대 · 손님 사진(최대 6장, 옆으로 넘겨 보기)**을 함께 봅니다. 메뉴를 찾는 몇 초 동안에는 마스코트 식권이가 진행 막대 위를 달리고, 주문 팁을 보여 줍니다.
- 점심 가격이 적혀 있지 않은 가게도 스위치 하나로 지도에 함께 띄울 수 있습니다. (기본은 꺼짐)
- 주문 도우미가 직원에게 보여 줄 일본어 문장을 띄워 줍니다. 알레르기, 채식, 할랄 설정도 반영됩니다.
- 가게에 도착하면 자동으로 기록하고, 식사 후에는 영업 여부와 가격이 맞았는지 묻습니다. 다녀온 가게는 나만의 도감에 쌓입니다.
- 맛집 추천 링크 공유, 휴대폰 언어에 맞춘 다국어, 홈 화면 추가(PWA)를 지원합니다.
- 마스코트 **식권이**: 첫 화면 식권 발매기에서 나온 식권 한 장이 캐릭터가 됐습니다. 메인 화면 버튼 뒤에서 내다보고, 룰렛이 도는 동안 달리고, 가게가 없을 때나 도착했을 때 표정이 바뀝니다.

## 구조

```mermaid
flowchart LR
  HP[핫페퍼 API] -->|하루 2번 GitHub Actions| COL[Python 수집]
  COL --> AI[Gemini로 가게 글 정리 · 주 1번]
  AI --> DB[(Supabase PostgreSQL)]
  DB -->|가게 목록은 바로 읽기 · RLS| WEB[Next.js 프론트엔드 · Vercel]
  WEB -->|방문 기록 · 대표 메뉴 요청 · JWT| API[Spring Boot API · Render]
  API --> DB
  API -->|그때그때 묻고 저장 안 함| GM[Gemini + 구글 지도 그라운딩 · 장소 API]
  API -->|하루 한도 세기| RD[(Redis · Upstash)]
  API -->|보낼 알림 번호| Q[AWS SQS]
  Q --> L[Lambda 작업자] -->|한 건씩 발송 요청| API
  Q -->|3번 실패| DLQ[DLQ · 경보 메일]
  CRON[DB 예약 실행 pg_cron] -->|점심 뒤 알림 · 점심 시간 서버 깨우기| API
  API -->|웹 푸시| WEB
  WEB --> AMP[Amplitude 지표]
  API -->|처리 못 한 에러| ISSUE[GitHub 이슈] --> FIX[Claude Code가 조사 · 고침 PR]
```

| 영역 | 기술 | 역할 |
| --- | --- | --- |
| 프론트엔드 | Next.js 15, TypeScript, Tailwind CSS (Vercel) | 위치 기반 목록·룰렛·지도(MapLibre, OpenFreeMap), PWA, 웹 푸시 수신 |
| 백엔드 | Spring Boot 4.2, Java 17, Spring Security, JPA (Render) | 방문 기록, 알림 발송, 다국어 문구, 공유 링크, 구글 지도 대표 메뉴·사진 전달 (저장하지 않음) |
| DB | Supabase PostgreSQL | 가게·방문·알림 구독 데이터, RLS, 익명 로그인, pg_cron 예약 |
| 수집·AI | Python, Gemini (GitHub Actions) | 오사카 시내 12개 지역 가게 약 4,300곳을 하루 2번 수집하고, 소개 글이 바뀐 가게만 주 1번 AI로 정리 |
| 한도 · 알림 큐 | Redis (Upstash), AWS SQS · Lambda · CloudWatch · SNS | 하루 호출 한도 세기, 알림 비동기 발송 · 재시도 · 실패 경보. AWS 구성은 CloudFormation 파일로 관리 |
| 운영 | GitHub Actions, Amplitude, Claude Code | CI, 배포 후 버전 확인, 퍼널·재방문·유입 경로 지표, 에러 조사와 고침 PR |

### 읽기와 쓰기를 나눈 이유

- **읽기(가게 목록 · 룰렛 · 지도)**: 브라우저가 Supabase REST로 바로 읽습니다. 가게 테이블은 RLS로 '누구나 읽기, 쓰기는 배치만'으로 막아 두었습니다. 무료 서버가 잠들어 있어도 첫 화면은 바로 뜹니다.
- **쓰기와 외부 호출(방문 기록 · 알림 구독 · 대표 메뉴 · 사진 · 번역)**: Spring Boot 서버를 거칩니다. Supabase 익명 로그인이 준 JWT를 서버가 직접 검증합니다(서명, 발급처, 대상). Gemini와 구글 키는 서버에만 두고, 하루 호출 한도로 비용이 늘지 않게 막습니다.
- **예약 작업**: 수집은 GitHub Actions, 알림과 서버 깨우기는 DB 예약 실행(pg_cron)이 맡습니다.

## 주요 의사결정

### 1. 정규식 대신 AI로 정리하고, 정답지로 정확도 검증

핫페퍼의 가게 소개 글을 정규식으로 읽었을 때, 영업 요일을 모두 맞힌 가게는 40%에 그쳤습니다. 그래서 Gemini로 글을 정리하고 직접 만든 정답지 30곳과 비교해, 요일 판정 정확도를 40%에서 100%로, 990엔 판정을 87%에서 100%로 올렸습니다.

전체 가게에 적용한 뒤 무작위로 20곳을 다시 확인한 결과 19곳이 일치했습니다. 나머지 1곳은 그사이 가게 글이 바뀐 경우였습니다. 글이 바뀐 가게만 다시 처리해 AI 비용을 하루 약 $0.15로 유지했고, 사용자가 줄어든 12월 21일부터는 AI 정리만 주 1번으로 줄였습니다. 가게 목록 수집은 이용 조건(24시간 안 갱신) 때문에 하루 2번 그대로입니다. (구현은 [기술 1](#1-ai-정리-파이프라인-정확도--비용--실패를-함께-관리))

### 2. 기준 가격을 1,000엔이 아닌 990엔으로

'1000円～'처럼 대략 적힌 가격은 실제로 1,000엔을 넘는 경우가 많았습니다. 보여 주는 가게 수가 줄더라도 믿을 수 있는 가격만 보여 주기 위해 기준을 990엔 이하로 정했습니다.

### 3. 데이터 이용 조건에 맞춰 설계

- **핫페퍼**: 운영사(리크루트)에 이용 조건을 직접 문의하고, 답변에 맞춰 기능을 고쳤습니다. 가게 글 번역 기능을 없앴고, AI가 읽은 가격에는 'AI가 가게 글에서 읽음' 표시와 함께 가게 글 원문을 고치지 않고 그대로 보여 줍니다. 데이터는 24시간 안에 갱신합니다.
- **구글 지도**: 대표 메뉴, 가격대, 손님 사진은 저장하지 않고 카드를 열 때마다 받아 옵니다. 출처 링크와 'Google Maps' 표기, 사진을 올린 사람을 함께 보여 줍니다. 손님 사진 속 메뉴판을 AI로 읽어 가격을 뽑는 방법도 검토했지만, 구글 지도 콘텐츠로 새 콘텐츠를 만드는 것이 약관에 어긋나서 하지 않았습니다. 음식 사진만 골라 보여 주는 것도 같은 이유로 하지 않았고(구글 사진에는 음식 · 매장 같은 종류 정보도 없습니다), 대신 사진을 6장까지 받아 옆으로 넘겨 보게 해서 음식 사진을 볼 확률을 높였습니다.

### 4. 대표 메뉴 빈칸을 원인별로 줄이기

구글 지도 그라운딩으로 대표 메뉴를 붙인 뒤 30곳을 테스트해 보니 메뉴가 뜬 곳은 16곳뿐이었습니다. 빈칸을 원인별로 나눠 보니, 출처 없이 돌아온 답은 모두 AI가 구글 지도를 찾아보지 않은 경우였고, 다시 물으면 6곳 중 4곳이 메뉴를 찾았습니다.

그래서 한 번 자동으로 다시 묻고, 그래도 출처가 없으면 메뉴만 'AI 추측'으로 구분해 보여 줍니다. 이때 AI 추측 답의 가격과 영업 정보는 버립니다. 또 점심 뒤 '지금 닫힘'을 폐업으로 잘못 답하는 경우가 있어서, 구글 지도에 영구 폐업으로 표시된 가게만 폐업으로 안내합니다. (구현은 [기술 4](#4-느린-외부-ai를-기다리는-화면))

출시 전(11/23) 무작위로 다시 뽑은 30곳에 물었을 때는 21곳에서 구글 지도 출처가 있는 메뉴가 떴고, AI 추측까지 치면 23곳이었습니다. 남은 빈칸 7곳 중 6곳은 구글에 메뉴 정보 자체가 없는 가게라, 다시 묻기로 더 줄일 수 있는 부분은 거의 남지 않았습니다. (그사이 가게 목록이 바뀌어 11/17과 같은 30곳은 아닙니다.)

### 5. 점심 가격을 모르는 가게 63%를 다루는 법

수집한 가게 4,288곳 중 2,688곳(63%)은 소개 글에 점심 가격이 없어 앱에 나오지 않았습니다. 구글 답으로 가격을 채워 저장하는 방법은 약관 때문에 쓸 수 없었습니다. 대신 '가격 모르는 곳도' 스위치를 켜면 이 가게들을 회색 점선 핀으로 함께 보여 주고, 카드에서는 구글 지도 가격대를 참고로 붙입니다. 스위치를 켜면 고를 수 있는 가게가 약 4배로 늘어나지만, '990엔 점심'이라는 약속이 흐려지지 않도록 기본은 꺼 두었습니다.

### 6. 실험으로 접은 아이디어: 메뉴별 가격

메뉴마다 가격을 붙이고 싶어서, Gemini에 '가격이 알려진 메뉴와 점심 세트를 먼저 골라 달라'고 묻는 질문을 기존 질문과 같은 30곳에서 비교했습니다. 시작 전에 '30곳 중 10곳 이상에서 가격이 붙으면 바꾼다'는 기준을 먼저 정했습니다.

결과는 가격이 붙은 메뉴가 기존 0/50, 새 질문 0/44였고, 점심 메뉴를 찾은 가게는 10곳에서 6곳으로 오히려 줄었습니다. 그래서 기존 질문을 유지했습니다.

### 7. 첫 화면과 마스코트: 점심 가게의 식권 발매기에서

첫 화면이 지도 그림과 가격 핀이라 다른 지도 앱과 구분되지 않았습니다. 일본의 싼 점심 가게 입구에 있는 식권 발매기를 가져와, 불 들어온 버튼 하나가 '앱이 골라 준 가게'가 되게 했습니다. 룰렛으로 한 곳을 정해 주는 앱의 핵심과 같은 뜻입니다. 버튼의 가게 종류 이름은 이미 번역된 문구를 써서, 디자인을 바꾸고도 새로 번역할 문구가 없습니다.

기계에서 나온 식권은 마스코트 식권이(나라별로 식권이 · しょっけん · 小食券 · Shokken)가 됐습니다. '食券'은 한국어 · 일본어 · 중국어가 같은 한자라 어느 나라 사람에게도 뜻이 통합니다. 몸에는 가게 가격이 아니라 앱의 한도 ¥990을 적어, 도착 화면 같은 곳에서 가게 가격으로 읽히지 않게 했습니다. 메인 화면의 자리는 지도 위 내 위치, 버튼 뒤, 말풍선 세 가지를 실제 화면으로 찍어 비교해 버튼 뒤로 정했습니다. 지도 위 내 위치는 바로 옆 가게의 가격 핀을 가리는 문제가 있었습니다.

## 기술적으로 풀어 본 문제

### 1. AI 정리 파이프라인: 정확도 · 비용 · 실패를 함께 관리

[`batch/ai_structure.py`](batch/ai_structure.py) · [`batch/structure_shops.py`](batch/structure_shops.py) · [`batch/collect.py`](batch/collect.py)

- **환각 막기**: AI가 '990엔 이하'라고 답해도, 근거로 든 문구가 가게 글 원문에 그대로 없으면 '모름'으로 낮춥니다. 정답지 채점 스크립트([`batch/eval_ai.py`](batch/eval_ai.py))로 정규식과 AI를 같은 지표로 비교합니다.
- **바뀐 것만 다시 처리**: 가게 글의 SHA-256 해시, 모델, 프롬프트 버전 중 하나라도 바뀐 가게와 지난번에 실패한 가게만 다시 AI에 보냅니다. 처음 전체 처리(약 2,900곳)는 23분, 약 $17이 들었지만, 평소에는 몇 분, 하루 약 $0.15이면 끝납니다.
- **실행 관리**: 스레드 풀로 동시 32개를 처리하고, 45분이 지나면 남은 가게는 다음 실행으로 넘깁니다. 실패가 절반을 넘으면(3곳 이상) 키나 한도 문제로 보고 배치를 실패로 끝내서 알 수 있게 합니다.
- **수집 안전장치**: 약관상 24시간 안에 갱신해야 해서, 이번 수집에 안 보인 가게는 지웁니다. 다만 받은 수가 기존의 절반도 안 되면 API 이상으로 보고 지우지 않고 멈춥니다. 예약이 밀려도 24시간을 넘지 않도록 하루 2번 돌립니다.

### 2. 무료 서버가 잠드는 환경에서도 빠르게

무료 서버(Render)는 15분 동안 요청이 없으면 잠들고, 잠든 뒤 첫 요청은 서버가 깨어날 때까지 기다려야 합니다.

- 가게 목록은 서버를 거치지 않고 Supabase에서 바로 읽습니다.
- 룰렛이 도는 동안 서버의 `/health`를 불러 깨우고, 같은 시간에 뽑힌 가게의 대표 메뉴도 미리 물어 둡니다(prefetch).
- '여기 갈래요'는 브라우저 보관함(outbox, localStorage)에 먼저 넣고 뒤에서 보냅니다. 기록 ID(UUID)를 브라우저가 만들기 때문에, 서버가 잠들어 같은 요청을 다시 보내도 한 번만 저장됩니다(멱등). 3일이 지난 기록은 버립니다. ([`frontend/lib/api.ts`](frontend/lib/api.ts))
- DB 예약 실행이 7:00~23:50에 10분마다 서버를 깨웁니다. 처음에는 점심 시간(10:00~17:50)만이었는데, 출시 뒤 대표 메뉴를 못 받은 6번 중 5번이 그 시간 밖이어서 늘렸습니다.

### 3. '다녀왔어요?' 웹 푸시

[`push/PushJob.java`](backend/src/main/java/com/osakalunch/backend/push/PushJob.java) · [`push/WebPushCrypto.java`](backend/src/main/java/com/osakalunch/backend/push/WebPushCrypto.java) · [`visit/VisitRepository.java`](backend/src/main/java/com/osakalunch/backend/visit/VisitRepository.java)

- **제시간에 보내기**: 점심 뒤에 맞춰 가야 하는 알림이라, 실행 시각이 밀릴 수 있는 GitHub Actions 예약 대신 DB 예약 실행(pg_cron)으로 보냅니다. GitHub Actions는 예비로 두었습니다.
- **두 번 보내지 않기**: 두 곳이 동시에 불러도 같은 기록에 두 번 보내지 않도록, 보낼 대상을 고르는 쿼리에 비관적 락(`PESSIMISTIC_WRITE`)을 걸었습니다. 알림을 끈 브라우저(404 · 410)의 구독은 지웁니다. 일시적 실패를 다시 보내는 일은 [큐](#10-알림-발송을-큐로-실패를-놓치지-않기)가 맡습니다.
- **직접 구현**: Web Push 내용 암호화(RFC 8291 aes128gcm: ECDH → HKDF → AES-GCM)와 VAPID 인증(ES256 JWT)을 라이브러리 없이 Java 표준 API로 만들고, RFC에 나온 예시 값과 암호문이 같은지 테스트합니다. 구독을 저장할 때는 브라우저 공개 키가 P-256 곡선 위의 점인지 확인합니다.

### 4. 느린 외부 AI를 기다리는 화면

[`menu/MenuHintClient.java`](backend/src/main/java/com/osakalunch/backend/menu/MenuHintClient.java) · [`components/MenuHintBlock.tsx`](frontend/components/MenuHintBlock.tsx)

구글 지도 그라운딩 응답은 중간값 약 5.5초, 길면 10초가 넘게 걸립니다.

- **시간 예산 안에서만 재시도**: 전체 20초 안에서, 답에 구글 지도 근거(`groundingChunks`)가 없을 때만 한 번 더 묻습니다. 남은 시간이 4초보다 적거나 이미 시간 초과로 끝났다면 다시 묻지 않습니다.
- **비용 한도**: 그라운딩 무료 범위(월 5,000회)에 맞춰 하루 150회(오사카 날짜 기준) 한도를 두고, 재시도도 같은 한도에서 셉니다. 사진은 장소 API 필드 마스크를 `photos`로만 좁혀 가장 낮은 요금 등급을 쓰고, 하루 33장(월 무료 1,000장 이내)으로 막습니다. 카드마다 6장을 잡아 두었다가, 사진이 적은 가게는 실제로 받은 장 수만 한도에서 뺍니다. 쓴 수는 서버 메모리가 아니라 밖(처음에는 DB, 지금은 [Redis](#9-하루-한도-카운터-db-잠금에서-redis로))에 세서, 무료 서버가 쉬었다 다시 켜져도 그날 한도가 처음부터 다시 열리지 않습니다.
- **저장하지 않기**: 응답에 `Cache-Control: no-store`를 붙여 브라우저와 중간 서버도 보관하지 않습니다.
- **화면**: 기다리는 문구를 0 · 4 · 9 · 15초에 바꾸고 진행 막대와 주문 팁을 보여 줍니다. 답이 오면 1.2초 동안 높이를 유지했다가 줄여서, 아래 버튼이 갑자기 올라가 잘못 눌리지 않게 했습니다.

### 5. 다국어: 필요한 언어만 한 번 번역해 저장

[`i18n/TranslationService.java`](backend/src/main/java/com/osakalunch/backend/i18n/TranslationService.java)

- 한국어와 영어는 앱에 넣어 두고, 그 밖의 언어는 휴대폰 언어로 처음 열 때 서버가 Gemini로 한 번 번역해 DB에 저장합니다. 원문 버전이나 지시문 버전이 바뀌면 다시 번역합니다.
- 다른 나라 친구에게 보여 줄 때처럼 휴대폰 언어와 다른 언어로 보고 싶으면, 첫 화면이나 설정에서 6개 언어(한국어, 영어, 일본어, 중국어 번체 · 간체, 베트남어) 중 직접 고를 수 있습니다.
- 번역 결과의 `{자리}` 표시가 원문과 하나라도 다르면 쓰지 않습니다. 새 번역은 시간당 20개로 제한해, 언어 코드를 바꿔 가며 불러도 비용이 늘지 않게 했습니다.
- 베트남어에서 '이하(≤)'를 '미만(<)'으로 옮긴 문구가 11개 중 8개였는데, 지시문을 고쳐 11개 모두 맞게 했습니다.

### 6. 배포 확인 자동화

[`.github/workflows/deploy-check.yml`](.github/workflows/deploy-check.yml)

- **문제**: Vercel 환경 변수의 서버 주소 끝에 `/health`가 붙어서, 앱의 서버 호출이 전부 404였습니다. 테스트와 CI는 통과해서 잡지 못했습니다.
- **해결**: main에 머지되면 ① Vercel 운영 배포가 이 커밋으로 끝났는지 ② 배포된 화면 코드(JS)가 운영 서버 주소를 쓰는지 ③ Render의 `/health`가 돌려주는 커밋이 맞는지를 자동으로 확인합니다. 서버 코드가 바뀌지 않은 커밋은 서버가 다시 배포되지 않으므로, ③은 마지막 서버 커밋 이후 서버 코드 변경이 없으면 통과로 봅니다.

### 7. 보안 취약점 대응: Java4Shell과 Spring Boot 업데이트

[`backend/Dockerfile`](backend/Dockerfile) · [`backend/build.gradle`](backend/build.gradle)

- **문제**: 2026년 11월 17일, JDK 취약점 Java4Shell(CVE-2026-114938)이 공개됐습니다. AVX-512 VBMI를 지원하는 x86 CPU에서, JDK의 빠른 Base64 디코더가 조작된 입력을 받으면 버퍼 밖에 데이터를 씁니다. Java 17.0.6 이상이 해당합니다.
- **판단**: 서버가 쓰는 Temurin 17은 패치 빌드가 확인되지 않았고, Render 서버의 CPU 종류는 확인할 수 없었습니다. 코드에서 `java.util.Base64`로 외부 입력을 푸는 곳은 웹 푸시 구독 키 한 곳뿐이라 위험은 낮다고 봤지만, 막는 비용이 작아서 바로 막았습니다.
- **조치**: 먼저 서버 시작 옵션 `-XX:-UseBASE64Intrinsics`로 문제가 된 빠른 경로만 껐습니다(11/18). Temurin 패치 빌드(17.0.21.1+2)가 나온 뒤에는 서버 이미지 태그를 그 버전으로 고정하고 옵션을 뺐습니다(11/23). 태그를 고정한 건 예전 이미지 캐시를 다시 쓰지 않게 하기 위해서이고, 백엔드 CI가 서버 이미지를 직접 빌드해 실제 자바 버전을 PR 화면에 남기도록 했습니다.
- **의존성**: Spring Boot를 3.5.0에서 3.5.16(Spring Framework 6.2.19 · Spring Security 6.5.11 · Tomcat 10.1.55)으로 올렸습니다. 3.5대의 마지막 무료 버전입니다. 3.5의 무료 지원은 2026년 6월에 끝나서, 12월 14일에 4.2.0으로 옮겼습니다. starter 이름 변경(web → webmvc 등)과 Jackson 3(패키지 이름, 예외가 unchecked로 바뀜)에 맞춰 코드를 고치고, 테스트가 모두 통과한 뒤 배포했습니다.

### 8. 마스코트 애니메이션: 가볍게, 끌 수 있게

[`components/Shokken.tsx`](frontend/components/Shokken.tsx) · [`components/FirstRun.tsx`](frontend/components/FirstRun.tsx)

- 표정 4개(기본 · 배고파 · 찾았다 · 달리기)를 SVG 컴포넌트 하나로 그려서, 이미지 파일 없이 자리마다 크기만 바꿔 씁니다. 앱 아이콘과 링크 미리보기 그림도 같은 그림을 바탕으로 만들었습니다.
- 달리기는 엉덩이와 어깨를 축으로 팔다리를 CSS 애니메이션으로 흔듭니다. 처음에는 몸통의 기울기(SVG `transform` 속성)와 통통 뛰는 CSS 애니메이션을 한 `<g>`에 두었는데, 헤드리스 크롬으로 화면을 점검하다 몸통이 그려지지 않는 것을 발견해 두 요소로 나눴습니다.
- 휴대폰에서 '동작 줄이기'를 켠 사람에게는 모든 움직임을 멈춥니다(`prefers-reduced-motion`). 첫 화면은 세로 760px 이하 화면에서 글자 · 간격 · 식권을 줄여, 아이폰 SE 크기(375×667)에서도 시작 버튼이 첫 화면 안에 보이게 했습니다. 처음에는 식권을 아예 뺐는데, 노트북 브라우저에서 식권이가 안 보여서 작게 남기는 쪽으로 바꿨습니다.
- 첫 화면 7세그먼트 전광판의 숫자는 앱의 가격 한도 값에서 그려서, 한도가 바뀌어도 그림을 다시 만들 필요가 없습니다.

### 9. 하루 한도 카운터: DB 잠금에서 Redis로

[`menu/RedisDailyQuota.java`](backend/src/main/java/com/osakalunch/backend/menu/RedisDailyQuota.java) · [`menu/DbDailyQuota.java`](backend/src/main/java/com/osakalunch/backend/menu/DbDailyQuota.java) · [`loadtest/`](loadtest/README.md)

- **문제**: 동시에 들어온 요청이 한도를 넘지 않도록 그날의 줄을 `select … for update`로 잠그고 셌습니다. 숫자는 정확하지만, 요청이 몰리면 모두 같은 줄 앞에서 기다립니다.
- **해결**: 읽기 → 계산 → 더하기를 Lua 스크립트 하나로 묶어 Redis에서 한 번에 처리합니다. `DailyQuota` 인터페이스 뒤에 두 구현을 두고, 같은 테스트(스레드 8개로 요청 40개, 한도 10 → 정확히 10개만 통과)로 둘 다 확인합니다. Redis 주소가 없으면 DB로 셉니다.
- **결과**: k6로 같은 컴퓨터 · 같은 조건에서 번갈아 재서 처리량은 초당 1,366 → 2,419건(약 1.8배), p95는 61.4 → 31.8ms(약 절반)였습니다. 전후 비교용 숫자이고 운영 서버의 성능은 아닙니다. 지금 사용량에서는 체감 차이가 없습니다.
- **배운 것**: Redis에 연결하지 못하면 요금을 지키기 위해 막는 쪽으로 만들었습니다. 운영에 켠 날 접속 주소가 잘못돼 사진과 대표 메뉴가 모두 막혔고, 로그 한 줄로 원인을 찾아 고쳤습니다.

### 10. 알림 발송을 큐로: 실패를 놓치지 않기

[`push/PushQueue.java`](backend/src/main/java/com/osakalunch/backend/push/PushQueue.java) · [`worker/src/handler.ts`](worker/src/handler.ts) · [`infra/`](infra/README.md)

- **문제**: 서버가 직접 보낼 때는 계속 실패하는 알림이 있어도 로그를 보기 전에는 알 수 없었습니다.
- **해결**: 서버는 보낼 기록을 고르고 '보냄'으로 표시한 뒤 SQS에 번호만 넣습니다. Lambda가 하나씩 서버에 발송을 요청하고, 실패하면 6분 뒤 다시, 3번 실패하면 DLQ로 옮겨 메일로 알립니다.
- **커밋된 뒤에만 넣기**: 큐에 넣은 메시지는 롤백할 수 없습니다. 먼저 넣고 DB 저장이 실패하면 같은 알림이 두 번 갈 수 있어서, `@TransactionalEventListener`로 커밋된 뒤에만 넣습니다. 반대로 커밋 뒤 큐에 넣다가 실패하면 그 알림은 빠집니다. 앱을 열면 같은 질문이 나오기 때문에 두 번 보내는 것보다 낫다고 판단했습니다.
- **확인**: 운영에서 읽을 수 없는 메시지를 일부러 넣어, 3번 실패 → DLQ → 경보 메일까지 약 20분 만에 이어지는 것을 확인했습니다(12/22).
- 지금 규모에 꼭 필요한 구조는 아닙니다. 실패 처리 구조를 직접 만들고 검증해 보는 것이 목적이었습니다.

### 11. 서버 에러 자동 대응: 이슈부터 고침 PR까지

[`error/ErrorReporter.java`](backend/src/main/java/com/osakalunch/backend/error/ErrorReporter.java) · [`error-fix.yml`](.github/workflows/error-fix.yml) · [`verify-fix.sh`](.github/scripts/verify-fix.sh)

- **문제**: 서버에서 난 에러는 로그를 열어 보기 전에는 알 수 없었습니다.
- **해결**: 처리하지 못한 에러가 나면 서버가 GitHub 이슈를 만듭니다. 이슈가 열리면 워크플로가 Claude Code로 원인을 조사하고, 재현 테스트와 고침, 보고서를 담은 PR을 올립니다. 저는 메일을 받고 PR을 읽은 뒤 merge할지 정합니다.
- **AI의 보고를 그대로 믿지 않기**: 새 테스트가 고치기 전 코드에서 실패하고 고친 뒤에 전부 통과하는지를 AI가 아니라 스크립트가 확인합니다. 만족하지 못하면 PR 대신 조사 보고만 이슈에 남깁니다.
- **권한과 한도**: 조사하는 작업에는 저장소 쓰기 권한이 없고, PR은 AI를 쓰지 않는 다른 작업이 만듭니다. 같은 에러는 하루 한 번, 새 이슈는 하루 3건까지입니다. 공개 저장소라서 에러 메시지와 입력값은 이슈에 쓰지 않습니다.
- **확인**: 남아 있던 진짜 버그를 운영에서 일으켜, 에러에서 PR과 메일까지 3분 27초에 이어지는 것을 확인했습니다(12/29, [이슈 #181](https://github.com/bettsLee/osaka_lunch_app/issues/181) → [PR #182](https://github.com/bettsLee/osaka_lunch_app/pull/182)).
- **배운 것**: 첫 시험에서는 이슈가 올라오지 않았습니다. 건수를 세는 Redis에 연결되지 않아서였습니다. 로그를 보니 서버가 켜진 뒤 첫 연결이 7일 동안 5번 중 4번 실패했고, 그때 대표 메뉴를 연 사람은 메뉴를 못 봤습니다. CPU를 0.1개로 줄여 같은 실패를 재현해 보니, 첫 암호화 연결이 제한 시간 2초를 넘겼습니다. 서버가 켜질 때 뒤에서 미리 연결하게 고쳤고, 에러 신고는 Redis와 DB에 기대지 않고 GitHub에 있는 오늘 이슈로 세게 바꿨습니다([PR #183](https://github.com/bettsLee/osaka_lunch_app/pull/183)). 지켜보는 장치가 지켜보는 대상에 기대면 안 됩니다.

## 출시 후 숫자와 배운 것

2026년 11월 29일에 출시해 오사카 거주자 커뮤니티에 소개했습니다. 아래는 3주간(11/29~12/19)의 숫자입니다. 익명 로그인까지 된 사용자만 세고, 개발자 기기는 뺐습니다.

| 항목 | 사람 수 |
| --- | --- |
| 사용자 | 60명 (이 중 첫 주 45명) |
| 결과 카드를 본 사람 | 45명 |
| 룰렛을 돌린 사람 | 19명 |
| '여기 갈래요'를 누른 사람 | 6명 |
| 도착이 기록된 사람 | 0명 |

- **데이터로 고친 것**: 공개 3일째에 결과 화면의 절반 이상에 메뉴가 안 나오는 것을 보고, AI가 '모른다' 대신 대표 메뉴라도 답하도록 묻는 방식 등을 고쳤습니다([#161](https://github.com/bettsLee/osaka_lunch_app/pull/161)). 메뉴가 나온 비율은 44%에서 84%로 늘었고, 메뉴를 찾으러 구글 지도 등으로 앱을 나간 고객은 29%에서 0%가 됐습니다(결과를 본 21명 중 6명 → 25명 중 0명, 12월 30일까지).
- **아쉬운 것**: 글을 올린 날에만 사람이 왔고 다시 오는 사람이 적었습니다. 사용자가 원한 '무슨 메뉴를 얼마에'를 데이터와 약관의 한계로 확실하게 보여 주지 못했습니다.
- **판단**: 첫 주 숫자를 보고 홍보를 멈췄고, 기능을 늘리는 대신 기술 면을 다졌습니다.
- **다음에는**: 핵심 가치를 보여 줄 데이터를 충분히, 약관에 맞게 쓸 수 있는지 먼저 확인하고 시작합니다.

## 데이터와 보안

| 테이블 | 담는 것 | 접근 |
| --- | --- | --- |
| `shops` | 핫페퍼 가게 정보 (하루 2번 갱신) | 누구나 읽기, 쓰기는 배치만 |
| `shop_ai` | AI 정리 결과 (요일별 점심 영업, 가격, 근거 문구, 글 해시) | 누구나 읽기, 쓰기는 배치만 |
| `visits` | 여기 갈래요 · 도착 · 답 | 본인 것만 읽기, 쓰기는 서버 |
| `push_subscriptions` | 웹 푸시 구독 | 서버만 |
| `translations` | 언어별 앱 문구 번역 | 서버만 |
| `opinions` · `share_links` | 의견 · 추천 링크 | 서버만 |

- 모든 테이블에 RLS를 켜고, 정책이 없는 테이블은 브라우저에서 접근할 수 없습니다.
- 구글 지도 콘텐츠는 저장하는 테이블이 없습니다. 약관상 저장 제한의 예외인 장소 ID만 `shops`에 두고, 구글 지도 버튼이 그 가게 페이지를 바로 열 때 씁니다. 방문 기록에 남긴 핫페퍼 가게 이름은 24시간이 지나면 배치가 비웁니다.
- 로그에는 푸시 구독 주소 전체를 남기지 않습니다. 사용자를 식별할 수 있는 값이라 호스트 이름만 남깁니다.
- 비밀 값은 GitHub Secrets와 Vercel · Render 환경 변수에만 두고, 저장소에는 `.env.example`에 이름만 둡니다.

## 테스트와 CI

| 영역 | 도구 | 수 | 내용 |
| --- | --- | --- | --- |
| 백엔드 | JUnit, MockMvc | 103개 | CI에서 실제 PostgreSQL 16 · Redis 7 컨테이너로 실행. Gemini · 장소 API · GitHub 응답은 가짜로 바꿔 재시도 · 한도 · 시간 초과를 시험 |
| 프론트엔드 | node:test | 71개 | 가격 판정, 도착 판정(GPS 오차 100m 넘으면 판단 안 함), 서버 응답 검증, 방문 보관함, 오사카 밖 좌표 거르기, 근처 가게 종류, 고른 거리 |
| 알림 작업자 | Vitest | 8개 | 성공 · 재시도 · 건너뛰기 판단, 여러 개 중 실패한 메시지만 돌려주기 |
| 배치 | unittest | 33개 | 점심 시간 규칙, 실패한 가게 처리(대부분 실패하면 멈춤), 24시간 지난 가게 이름 비우기 |

- 프론트엔드 · 백엔드 CI가 따로 돌고, main에 머지되면 배포 확인이 이어서 돕니다. 배치와 알림 작업자 테스트는 아직 로컬에서만 돌립니다.
- Gemini 질문을 바꿀지 판단하는 실험은 실험 브랜치에 push하면 도는 워크플로로 실제 API를 불러 비교합니다. 공개 로그에는 숫자만 남기고, main에는 머지하지 않습니다.

## 폴더 구조

```
frontend/   Next.js 프론트엔드 (components/ 화면, lib/ 화면 밖 로직과 테스트)
backend/    Spring Boot API (visit · push · menu · i18n · share · opinion · error)
batch/      핫페퍼 수집, AI 정리, 정답지 채점, 실험 스크립트 (Python)
worker/     알림 작업자 (AWS Lambda, TypeScript)
infra/      알림 큐 AWS 구성 (CloudFormation)
loadtest/   k6 부하 테스트 시나리오와 결과
supabase/   DB 마이그레이션(001~018), 점검 쿼리
portfolio/  만든 과정 페이지의 글과 만드는 스크립트 (결과는 frontend/public/portfolio)
.github/    CI, 수집, 알림, 배포 확인, 에러 고침 워크플로
```

## 로컬 실행

각 폴더의 `.env.example`에 필요한 환경 변수 이름이 있습니다. 실제 값은 저장소에 올리지 않습니다.

```bash
# 프론트엔드
cd frontend
cp .env.example .env.local   # 값 입력
npm install
npm run dev

# 백엔드 (backend/.env.example의 값을 환경 변수로 설정한 뒤)
cd backend
./gradlew bootRun

# 수집 (조회만 하고 저장하지 않음)
python3 batch/collect.py --dry-run
```

## 테스트 실행

```bash
cd frontend && npm test
cd backend && ./gradlew test
cd worker && npm test
python3 -m unittest discover -s batch -p 'test_*.py'
```

## 작업 방식

- 모든 의사결정을 '선택한 것, 버린 것, 이유, 근거 데이터'로 기록합니다. (현재 130건 이상)
- 바꿀지 말지 애매한 것은 기준을 먼저 정하고 작은 실험으로 확인합니다.
- 기능마다 브랜치 → PR → CI → 배포 순서로 진행하고, 배포 후에는 프론트엔드와 백엔드가 새 버전으로 떴는지 자동으로 확인합니다.
- 무엇을 만들지, 합격 기준, 설계는 직접 정하고, 조사 · 안 비교 · 구현은 AI 도구(Claude Code)와 함께 합니다. 나온 결과는 직접 확인한 뒤 반영합니다. ([주고받는 순서 그림](https://osaka-lunch-app.vercel.app/portfolio?lang=ko#ai))

## 진행 상황

- [x] MVP, 가게 수집, AI 정리 (2026.10)
- [x] 결과 카드에 구글 지도 대표 메뉴 · 가격대 · 손님 사진, 가격 모르는 가게 보기 (2026.11)
- [x] 첫 화면 식권 발매기 · 마스코트 식권이 (2026.11.23)
- [x] 지인 베타 6명 (2026.11.20~26, 11.24 설문) → 설문 반영 뒤 출시 (2026.11.29)
- [x] 출시 뒤 숫자를 보고 대표 메뉴 빈칸 · 서버 깨우는 시간 개선 (2026.12)
- [x] Spring Boot 4.2, 부하 테스트, Redis 하루 한도, 알림 큐 · DLQ (2026.12)
- [x] 서버 에러 자동 대응, 만든 과정 페이지 (2026.12.29)

## 데이터 출처

- 가게 정보: [Powered by ホットペッパーグルメ Webサービス](http://webservice.recruit.co.jp/)
- 대표 메뉴 · 가격대 · 손님 사진: Google Maps (저장하지 않고, 앱에서 출처와 사진 올린 사람을 함께 표시)
- 지도: [OpenFreeMap](https://openfreemap.org) · © [OpenMapTiles](https://www.openmaptiles.org/) · © [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors

AI가 정리한 값은 앱에서 'AI'로 표시합니다.

---

만든 사람: 이상권 (기획, 개발, 운영)
