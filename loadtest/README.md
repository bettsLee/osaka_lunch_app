# loadtest — 부하 테스트 (k6)

1월 기술 과제 ② (12/14). 서버가 지금 얼마나 버티는지 기준 숫자를 재고, 고친 뒤 같은 방법으로 다시 재서 비교합니다.

- 운영 서버가 아니라 **내 컴퓨터에 띄운 서버**를 잽니다. 운영은 무료라 잠들고 약해서 숫자가 흔들리고, 운영 데이터와 비용(Gemini · 구글)을 건드리지 않기 위해서예요.
- 고치기 전과 후는 **같은 컴퓨터 · 같은 시나리오**로 잽니다. 절대 숫자보다 전후 차이가 중요해요.

## 시나리오

| SCENARIO | 부르는 곳 | 재는 것 |
| --- | --- | --- |
| `health` | `GET /health` | 서버 자체의 기본 처리량 (DB 없음) |
| `i18n` | `GET /api/i18n/ja` | 번역 한 건을 DB에서 읽어 JSON으로 돌려주기 |
| `quota` | `GET /api/shops/{id}/menu-hint` | 하루 한도 카운터. 한도를 0으로 둬서 Gemini는 부르지 않고 DB 줄 잠금(`select … for update`)만 지남 |

동시 사용자 1 → 10 → 30 → 50명, 단계마다 30초 (모두 2분 40초). 기준: 95%가 0.5초 안, 실패 1% 미만.

## 준비 (한 번)

1. 로컬 Postgres에 DB 만들기 → `psql "$DATABASE_URL" -f loadtest/local-db.sql` → `DATABASE_URL=... loadtest/seed-i18n.sh`
2. 원문 문구를 서버가 읽을 수 있게: `cd frontend/public && python3 -m http.server 3001`
3. 서버 띄우기 (`backend`에서). 키는 가짜 값이라 운영과 상관없음

```
DATABASE_URL=jdbc:postgresql://localhost:5432/ol_load DATABASE_USERNAME=... DATABASE_PASSWORD=... \
SUPABASE_URL=http://localhost:54321 SUPABASE_JWT_SECRET=loadtest-secret-at-least-32-characters \
APP_WEB_ORIGIN=http://localhost:3001 GEMINI_API_KEY=loadtest-dummy MENU_HINT_DAILY_LIMIT=0 \
./gradlew bootRun
```

## 실행

```
cd loadtest
k6 run -e SCENARIO=health load.js
k6 run -e SCENARIO=i18n load.js
k6 run -e SCENARIO=quota -e JWT_SECRET=loadtest-secret-at-least-32-characters load.js
```

고친 뒤에는 `-e LABEL=after`를 붙여서 다시. 결과는 `results/<SCENARIO>-<LABEL>.json`, 요약 한 줄은 화면에.

## 결과

| 날짜 | 시나리오 | 조건 | 초당 처리 | p95 | p99 | 실패 |
| --- | --- | --- | --- | --- | --- | --- |
| | | | | | | |
