// 부하 테스트용 로그인 토큰 (HS256). 내 컴퓨터에서 띄운 서버만 받아 줌:
// 서버를 SUPABASE_JWT_SECRET=<아래 SECRET> · SUPABASE_URL=<아래 ISSUER의 앞부분>으로 띄우기 (loadtest/README.md)
import crypto from "k6/crypto";
import encoding from "k6/encoding";

const b64 = (obj) => encoding.b64encode(JSON.stringify(obj), "rawurl");

export function token(secret, supabaseUrl, userId) {
  const now = Math.floor(Date.now() / 1000);
  const head = b64({ alg: "HS256", typ: "JWT" });
  const body = b64({
    iss: `${supabaseUrl.replace(/\/+$/, "")}/auth/v1`,
    aud: "authenticated",
    role: "authenticated",
    sub: userId,
    iat: now,
    exp: now + 3600,
  });
  const sig = crypto.hmac("sha256", secret, `${head}.${body}`, "base64rawurl");
  return `${head}.${body}.${sig}`;
}
