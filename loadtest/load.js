// 1월 기술 과제 ② 부하 테스트 (12/14). 지금 서버가 얼마나 버티는지 재는 기준 숫자
//   k6 run -e SCENARIO=health   load.js
//   k6 run -e SCENARIO=i18n     load.js   (번역 1건을 DB에서 읽어 돌려줌)
//   k6 run -e SCENARIO=quota    load.js   (하루 한도 카운터: 대표 메뉴 한도를 0으로 둬서 Gemini는 부르지 않고 DB 줄 잠금만 지남)
// 결과는 results/<SCENARIO>-<LABEL>.json 에 남김 (LABEL로 고치기 전 · 후를 나눔)
import http from "k6/http";
import { check } from "k6";
import { token } from "./token.js";

const BASE = __ENV.BASE_URL || "http://localhost:8080";
const SCENARIO = __ENV.SCENARIO || "health";
const LABEL = __ENV.LABEL || "before";
const SHOP = __ENV.SHOP_ID || "LOADTEST0001";
const LANG = __ENV.LANG || "ja";

// 동시 사용자를 1 → 10 → 30 → 50명으로 늘리며 30초씩 (모두 2분 40초)
export const options = {
  scenarios: {
    ramp: {
      executor: "ramping-vus",
      startVUs: 1,
      stages: [
        { duration: "10s", target: 10 },
        { duration: "30s", target: 10 },
        { duration: "10s", target: 30 },
        { duration: "30s", target: 30 },
        { duration: "10s", target: 50 },
        { duration: "30s", target: 50 },
        { duration: "10s", target: 0 },
      ],
      gracefulRampDown: "5s",
    },
  },
  // 기준: 95%가 0.5초 안, 실패 1% 미만. 넘어도 테스트는 끝까지 돌고 표시만 함
  thresholds: {
    http_req_duration: ["p(95)<500"],
    http_req_failed: ["rate<0.01"],
  },
  summaryTrendStats: ["avg", "med", "p(90)", "p(95)", "p(99)", "max"],
};

// 사용자마다 다른 토큰 (같은 사람만 부르는 테스트가 되지 않게)
function auth() {
  const secret = __ENV.JWT_SECRET;
  if (!secret) throw new Error("JWT_SECRET이 필요해요 (서버의 SUPABASE_JWT_SECRET과 같은 값)");
  const user = `00000000-0000-4000-8000-${String(__VU).padStart(12, "0")}`;
  return { Authorization: `Bearer ${token(secret, __ENV.SUPABASE_URL || "http://localhost:54321", user)}` };
}

export default function () {
  let res;
  if (SCENARIO === "health") {
    res = http.get(`${BASE}/health`, { tags: { name: "health" } });
  } else if (SCENARIO === "i18n") {
    res = http.get(`${BASE}/api/i18n/${LANG}`, { tags: { name: "i18n" } });
  } else if (SCENARIO === "quota") {
    res = http.get(`${BASE}/api/shops/${SHOP}/menu-hint`, { headers: auth(), tags: { name: "quota" } });
  } else {
    throw new Error(`모르는 SCENARIO: ${SCENARIO}`);
  }
  check(res, { "200": (r) => r.status === 200 });
}

// 사람이 읽는 요약 + 비교용 JSON
export function handleSummary(data) {
  const d = data.metrics.http_req_duration.values;
  const line = `${SCENARIO}/${LABEL}: 요청 ${data.metrics.http_reqs.values.count}건 · 초당 ${data.metrics.http_reqs.values.rate.toFixed(1)}건 · ` +
    `p95 ${d["p(95)"].toFixed(1)}ms · p99 ${d["p(99)"].toFixed(1)}ms · 실패 ${(data.metrics.http_req_failed.values.rate * 100).toFixed(2)}%\n`;
  return {
    stdout: line,
    [`results/${SCENARIO}-${LABEL}.json`]: JSON.stringify(data, null, 2),
  };
}
