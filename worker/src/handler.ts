// '다녀왔어요?' 알림 작업자 (Lambda, 12/14)
// 서버가 보낼 알림을 SQS에 넣으면, 이 함수가 하나씩 꺼내 서버에 "이 기록 알림 보내 줘"라고 부름.
// 서버가 잠들었거나(무료 Render) 바쁘면 실패로 돌려줘서 SQS가 나중에 다시 주고,
// 정해진 횟수(maxReceiveCount)를 넘으면 DLQ로 옮겨져 메일 알림이 옴 (infra/template.yaml).
import type { SQSBatchResponse, SQSEvent } from "aws-lambda";

export type Deps = {
  apiBaseUrl: string; // 서버 주소 (예: https://osaka-lunch-api.onrender.com)
  secret: string; // 서버와 같은 PUSH_CRON_SECRET
  timeoutMs: number; // 서버가 깨어나는 데 30초 넘게 걸릴 수 있어서 넉넉히
  fetch: typeof fetch;
};

const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

/** 메시지 하나 처리. true = 끝남(지워도 됨), false = 다시 시도 */
async function deliver(body: string, d: Deps): Promise<boolean> {
  let visitId: unknown;
  try {
    visitId = JSON.parse(body)?.visitId;
  } catch {
    console.error("메시지가 JSON이 아님");
    return false; // 몇 번 다시 받아도 실패 → DLQ에서 사람이 확인
  }
  if (typeof visitId !== "string" || !UUID.test(visitId)) {
    console.error("visitId 모양이 아님");
    return false;
  }

  const url = new URL(`internal/push/visits/${visitId}/send`, d.apiBaseUrl.endsWith("/") ? d.apiBaseUrl : d.apiBaseUrl + "/");
  try {
    const res = await d.fetch(url.toString(), {
      method: "POST",
      headers: { "X-Cron-Secret": d.secret },
      signal: AbortSignal.timeout(d.timeoutMs),
    });
    if (res.ok) return true;
    if (res.status === 404) {
      console.warn(`기록이 없어서 건너뜀 ${visitId}`); // 다시 보내도 같은 결과
      return true;
    }
    console.warn(`서버 응답 ${res.status} ${visitId}`);
    return false;
  } catch (e) {
    console.warn(`서버를 부르지 못함 ${visitId}: ${(e as Error).name}`);
    return false;
  }
}

/** 실패한 메시지만 돌려줌 (ReportBatchItemFailures) → 성공한 건 다시 보내지 않음 */
export async function handle(event: SQSEvent, d: Deps): Promise<SQSBatchResponse> {
  const batchItemFailures: SQSBatchResponse["batchItemFailures"] = [];
  for (const r of event.Records) {
    if (!(await deliver(r.body, d))) batchItemFailures.push({ itemIdentifier: r.messageId });
  }
  return { batchItemFailures };
}

/** Lambda가 부르는 입구. 설정은 환경 변수에서 */
export const handler = (event: SQSEvent): Promise<SQSBatchResponse> => {
  const apiBaseUrl = process.env.API_BASE_URL;
  const secret = process.env.PUSH_CRON_SECRET;
  if (!apiBaseUrl || !secret) throw new Error("API_BASE_URL · PUSH_CRON_SECRET이 없어요"); // 전부 다시 시도 → 설정을 고치면 이어서 처리
  return handle(event, { apiBaseUrl, secret, timeoutMs: Number(process.env.TIMEOUT_MS ?? 50_000), fetch });
};
