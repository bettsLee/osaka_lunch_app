// 테스트를 먼저 씀 (12/14). 진짜 서버 · AWS 없이, 서버 응답을 흉내 내는 fetch를 넣어서 확인
import { describe, expect, it, vi } from "vitest";
import type { SQSEvent, SQSRecord } from "aws-lambda";
import { handle, type Deps } from "./handler.js";

const VISIT = "7b0f5a52-3b1c-4d3e-9a51-1f2e3d4c5b6a";

function record(messageId: string, body: string): SQSRecord {
  return { messageId, body } as SQSRecord;
}

function event(...records: SQSRecord[]): SQSEvent {
  return { Records: records };
}

function deps(respond: (url: string, init: RequestInit) => Promise<Response>): Deps {
  return {
    apiBaseUrl: "https://api.example.com/",
    secret: "s3cret",
    timeoutMs: 1000,
    fetch: vi.fn(respond) as unknown as typeof fetch,
  };
}

describe("알림 작업자", () => {
  it("서버가 보냈다고 하면(2xx) 메시지를 지움 = 실패 목록에 넣지 않음", async () => {
    const d = deps(async () => new Response(null, { status: 204 }));
    const res = await handle(event(record("m1", JSON.stringify({ visitId: VISIT }))), d);
    expect(res.batchItemFailures).toEqual([]);
  });

  it("방문 기록 하나만 보내라고 서버를 부름: 주소 · 방법 · 비밀 값", async () => {
    const d = deps(async () => new Response(null, { status: 204 }));
    await handle(event(record("m1", JSON.stringify({ visitId: VISIT }))), d);
    const [url, init] = (d.fetch as unknown as ReturnType<typeof vi.fn>).mock.calls[0];
    expect(url).toBe(`https://api.example.com/internal/push/visits/${VISIT}/send`);
    expect(init.method).toBe("POST");
    expect(new Headers(init.headers).get("X-Cron-Secret")).toBe("s3cret");
  });

  it("서버가 잠들었거나 바쁘면(5xx) 실패로 돌려줌 → SQS가 나중에 다시 줌", async () => {
    const d = deps(async () => new Response(null, { status: 503 }));
    const res = await handle(event(record("m1", JSON.stringify({ visitId: VISIT }))), d);
    expect(res.batchItemFailures).toEqual([{ itemIdentifier: "m1" }]);
  });

  it("연결이 안 되거나 시간이 넘으면 실패로 돌려줌", async () => {
    const d = deps(async () => {
      throw new TypeError("fetch failed");
    });
    const res = await handle(event(record("m1", JSON.stringify({ visitId: VISIT }))), d);
    expect(res.batchItemFailures).toEqual([{ itemIdentifier: "m1" }]);
  });

  it("기록이 이미 없으면(404) 다시 보내도 소용없어서 지움", async () => {
    const d = deps(async () => new Response(null, { status: 404 }));
    const res = await handle(event(record("m1", JSON.stringify({ visitId: VISIT }))), d);
    expect(res.batchItemFailures).toEqual([]);
  });

  it("비밀 값이 틀리면(403) 실패로 남겨서 DLQ에서 보이게", async () => {
    const d = deps(async () => new Response(null, { status: 403 }));
    const res = await handle(event(record("m1", JSON.stringify({ visitId: VISIT }))), d);
    expect(res.batchItemFailures).toEqual([{ itemIdentifier: "m1" }]);
  });

  it("메시지 모양이 틀리면 서버를 부르지 않고 실패로 남김 (DLQ에서 확인)", async () => {
    const d = deps(async () => new Response(null, { status: 204 }));
    const res = await handle(event(record("m1", "not json"), record("m2", JSON.stringify({ visitId: "../etc" }))), d);
    expect(res.batchItemFailures).toEqual([{ itemIdentifier: "m1" }, { itemIdentifier: "m2" }]);
    expect(d.fetch).not.toHaveBeenCalled();
  });

  it("여러 개 중 실패한 것만 돌려줌 (성공한 건 다시 보내지 않음)", async () => {
    const ok = "11111111-1111-4111-8111-111111111111";
    const bad = "22222222-2222-4222-8222-222222222222";
    const d = deps(async (url) => new Response(null, { status: url.includes(bad) ? 502 : 204 }));
    const res = await handle(
      event(record("m1", JSON.stringify({ visitId: ok })), record("m2", JSON.stringify({ visitId: bad }))),
      d,
    );
    expect(res.batchItemFailures).toEqual([{ itemIdentifier: "m2" }]);
  });
});
