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

Redis로 셀 때(OL-102)는 서버를 `SPRING_DATA_REDIS_URL=redis://localhost:6379`를 더해 띄우고 `quota`만 다시 잽니다 (시작 로그에 `하루 한도: Redis로 셈`).
k6가 사용 통계를 보내지 않게 하려면 `K6_NO_USAGE_REPORT=true`.

## 결과 (12/14)

환경: 2코어 · 7GB 한 대에 k6 v1.5.0 · 서버(Spring Boot 4.2, JDK 21) · Postgres 19 · Redis 6.2를 같이 띄움. DB가 같은 컴퓨터라 네트워크 지연이 없음 → 운영(원격 DB · 연결 3개)과 절대 숫자는 다르고, **전후 차이**만 봅니다.

| 시나리오 | 조건 | 요청 수 | 초당 처리 | 중앙값 | p95 | p99 | 실패 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| health | 기준 | 1,195,955 | 9,199.6 | 2.3ms | 7.8ms | 12.4ms | 0% |
| i18n | 기준 | 168,774 | 1,298.3 | 13.6ms | 61.9ms | 87.4ms | 0% |
| quota | DB (1회) | 152,051 | 1,169.6 | 16.3ms | 66.1ms | 98.4ms | 0% |
| quota | DB (2회) | 161,877 | 1,245.2 | 13.3ms | 66.6ms | 101.7ms | 0% |
| quota | **Redis (2회)** | 298,407 | **2,295.4** | 8.2ms | **33.2ms** | 47.3ms | 0% |
| quota | DB (3회) | 193,309 | 1,487.0 | 11.0ms | 56.1ms | 85.5ms | 0% |
| quota | **Redis (3회)** | 330,455 | **2,541.9** | 7.3ms | **30.4ms** | 43.1ms | 0% |

- 하루 한도(quota)는 두 서버가 모두 데워진 뒤 **DB → Redis → DB → Redis 번갈아** 잼. Redis가 초당 처리 **약 1.8배** (평균 1,366 → 2,419), p95 **약 절반** (61.4 → 31.8ms).
- 왜 빨라지나: DB는 요청마다 트랜잭션을 열고 그날 줄을 잠근 뒤(`select … for update`) 셈 → 동시 요청이 같은 줄 앞에 줄을 서고 DB 연결도 씀. Redis는 Lua 스크립트 한 번으로 끝나고 잠금이 없음.
- Redis 1회(초당 978.2 · p95 81.8ms)는 **표에서 뺌**: 막 켠 서버(JIT 전)였고, 같은 시간에 이 컴퓨터에서 백엔드 시험(Gradle)이 돌아 CPU를 나눠 씀.
- 운영에서의 의미: 대표 메뉴는 하루 최대 150회라 지금 사용량에선 체감 차이가 없음. 요청이 몰릴 때 DB 줄 잠금을 없애는 구조를 직접 재 본 것.
