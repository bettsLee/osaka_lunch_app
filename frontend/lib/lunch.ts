// 홈 화면 규칙: 거리 · 오늘 점심 영업 · 반경 넓히기 · 보여줄 가격 (화면과 떨어진 순수 함수라 테스트하기 쉬움)
// 화면에 보일 글은 문구 키로 만들고, 휴대폰 언어의 문구(t)는 화면이 넘겨 줌
import type { T } from "./i18n";

const yen = (n: number) => n.toLocaleString("ja-JP");

export const DAYS = ["mon", "tue", "wed", "thu", "fri", "sat", "sun"] as const;
export type Day = (typeof DAYS)[number];

export type LunchWindow = { start: string; end: string; last_order: string | null };

export type LunchShop = {
  id: string;
  name: string;
  genre: string;
  lat: number;
  lng: number;
  photoUrl: string | null;
  hotpepperUrl: string | null;
  areaCode: string | null;
  lunchDays: string; // 월~일 7글자 O / X / ?
  lunchWindow: Partial<Record<Day, LunchWindow | null>>;
  priceMin: number | null;
  priceMax: number | null;
  typicalPrice: number | null;
  priceEvidence: string | null; // AI가 가격을 판단한 원문 (결과 카드 가격 아래 한 줄, 11/18)
  catchText: string | null; // 가게 소개 한 줄 (핫페퍼 원문 그대로. 가게 설명은 번역하지 않음)
  placeId: string | null; // 구글 장소 ID (batch/find_places.py가 찾음. 못 찾았으면 null, 12/12)
};

export type Point = { lat: number; lng: number };

// 반경은 1km에서 시작해 가게가 이보다 적으면 넓힘 (10/21 결정: 20곳 유지)
export const RADII_KM = [1, 1.5, 2];
export const MIN_SHOPS = 20;
// 거리 직접 고르기 (11/28 베타 설문 "검색 범위 지정"): 고르면 그 거리만 보고 넓히지 않음
export const PICK_RADII_KM = [0.5, 1, 2] as const;

// 가격 단계 (PRD: 790 / 990 / 1,190엔, 기본 990엔). 2km 안에 5곳이 안 되는 단계는 잠김
export const PRICE_TIERS = [790, 990, 1190] as const;
export const DEFAULT_LIMIT = 990;
export const MIN_TIER_SHOPS = 5;

// 상한 이하인 가게: 대표 메뉴 가격이 있으면 그걸로, 없으면 적힌 점심 최고가로 (10/21 결정 A)
// AI가 뽑은 가격 숫자로 계산하는 규칙. 990엔에서 AI 판정과 2,758곳 모두 같음을 확인
// 점심 가격을 모르는 가게: 대표 메뉴 가격 · 점심 최고가가 둘 다 없음 (11/17, '가격 모르는 가게도 보기')
export function priceUnknown(shop: LunchShop): boolean {
  return shop.typicalPrice === null && shop.priceMax === null;
}

export function underLimit(shop: LunchShop, limit: number): boolean {
  if (shop.typicalPrice !== null) return shop.typicalPrice <= limit;
  return shop.priceMax !== null && shop.priceMax <= limit;
}

// 걸어서 n분: 직선거리에 길 돌아가는 만큼(1.3배)을 더해 분속 80m로 나눔 (일본 부동산 표기 기준 속도)
const DETOUR = 1.3;
const WALK_M_PER_MIN = 80;

// 핫페퍼 중지역 → 화면에 보여줄 동네 이름 (문구 키 area.코드)
// Y329(오사카시 기타)는 여기저기 흩어져 있어서 '지금 위치 근처' 이름 · 동네 골라서 보기에서는 뺌
const AREA_CODES = new Set(["Y300", "Y301", "Y305", "Y310", "Y315", "Y866", "Y360", "Y325", "Y326", "Y327", "Y328"]);

// 핫페퍼 장르 → 문구 키 (가게 글이 아니라 분류 이름이라 휴대폰 언어로 바꿔 보여 줌)
const GENRE_KEYS: Record<string, string> = {
  "居酒屋": "izakaya",
  "ダイニングバー・バル": "diningBar",
  "創作料理": "creative",
  "和食": "japanese",
  "洋食": "western",
  "イタリアン・フレンチ": "italianFrench",
  "中華": "chinese",
  "焼肉・ホルモン": "yakiniku",
  "韓国料理": "korean",
  "アジア・エスニック料理": "asianEthnic",
  "各国料理": "international",
  "カラオケ・パーティ": "karaoke",
  "バー・カクテル": "bar",
  "ラーメン": "ramen",
  "お好み焼き・もんじゃ": "okonomiyaki",
  "カフェ・スイーツ": "cafe",
  "その他グルメ": "other",
};

export function genreLabel(genre: string, t: T): string {
  return GENRE_KEYS[genre] ? t(`genre.${GENRE_KEYS[genre]}`) : genre;
}

// 지도 핀의 종류 그림 (11/28 베타 설문 "메뉴 확인이 간단해지면": 지도에서는 무슨 가게인지 몰랐음). 그림이라 휴대폰 언어와 상관없음
const GENRE_ICONS: Record<string, string> = {
  izakaya: "🏮",
  diningBar: "🍷",
  creative: "🍽️",
  japanese: "🍱",
  western: "🍳",
  italianFrench: "🍝",
  chinese: "🥟",
  yakiniku: "🥩",
  korean: "🍲",
  asianEthnic: "🍛",
  international: "🌏",
  karaoke: "🎤",
  bar: "🍸",
  ramen: "🍜",
  okonomiyaki: "🥞",
  cafe: "☕",
  other: "🍽️",
};

export function genreIcon(genre: string): string {
  return GENRE_ICONS[GENRE_KEYS[genre]] ?? "";
}

// 가게 종류로 고르기 (11/28 베타 설문): 근처 가게에 있는 종류만, 가게가 많은 종류부터. 종류가 비어 있는 가게는 뺌
export function genresNearby(shops: { genre: string }[]): string[] {
  const counts = new Map<string, number>();
  for (const s of shops) if (s.genre) counts.set(s.genre, (counts.get(s.genre) ?? 0) + 1);
  return [...counts.entries()].sort((a, b) => b[1] - a[1]).map(([genre]) => genre);
}

// 오사카 범위 (11/23 출시 전 점검 ⑥): 핫페퍼 데이터에 주소는 오사카인데 좌표가 도쿄로 들어간 가게가 있었음.
// 근처 목록에는 안 나오지만 '동네 골라서 보기'의 동네 가운데(좌표 평균)를 크게 밀어서, 이 범위 밖 가게는 화면에 싣지 않음 (데이터는 고치지 않음)
export function inOsaka(p: Point): boolean {
  return p.lat >= 34.4 && p.lat <= 34.9 && p.lng >= 135.2 && p.lng <= 135.7;
}

export function distanceKm(a: Point, b: Point): number {
  const r = (d: number) => (d * Math.PI) / 180;
  const h =
    Math.sin(r(b.lat - a.lat) / 2) ** 2 +
    Math.cos(r(a.lat)) * Math.cos(r(b.lat)) * Math.sin(r(b.lng - a.lng) / 2) ** 2;
  return 6371 * 2 * Math.asin(Math.sqrt(h));
}

export function walkMinutes(km: number): number {
  return Math.max(1, Math.ceil((km * 1000 * DETOUR) / WALK_M_PER_MIN));
}

// 오사카 시간 기준 오늘 요일과 지금 시각(분)
export function osakaNow(date: Date): { day: Day; minutes: number } {
  const parts = new Intl.DateTimeFormat("en-US", {
    timeZone: "Asia/Tokyo",
    weekday: "short",
    hour: "2-digit",
    minute: "2-digit",
    hourCycle: "h23",
  }).formatToParts(date);
  const get = (type: string) => parts.find((p) => p.type === type)?.value ?? "";
  const day = get("weekday").toLowerCase().slice(0, 3) as Day;
  return { day, minutes: Number(get("hour")) * 60 + Number(get("minute")) };
}

export function toMinutes(hhmm: string): number | null {
  const m = /^(\d{1,2}):(\d{2})$/.exec(hhmm);
  return m ? Number(m[1]) * 60 + Number(m[2]) : null;
}

export function lunchOpenOn(shop: LunchShop, day: Day): boolean {
  return shop.lunchDays[DAYS.indexOf(day)] === "O";
}

export function windowOn(shop: LunchShop, day: Day): LunchWindow | null {
  return shop.lunchWindow[day] ?? null;
}

// 지금 점심 영업 시간 안인지 (시간을 모르면 false)
export function openNow(shop: LunchShop, day: Day, minutes: number): boolean {
  const w = windowOn(shop, day);
  if (!lunchOpenOn(shop, day) || !w) return false;
  const start = toMinutes(w.start);
  const end = toMinutes(w.end);
  return start !== null && end !== null && start <= minutes && minutes < end;
}

export type NearbyShop = LunchShop & { km: number; walk: number };

// 오늘 점심 영업하는 가게를 가까운 반경부터 보고, 20곳이 되는 첫 반경을 고름. 2km에서도 모자라면 2km 안 전부
// extra(가격 모르는 가게, 11/17)는 같은 반경 안이면 함께 보여 주되 반경을 정하는 20곳에는 세지 않음
// → 스위치를 켜도 가격이 확인된 가게가 반경이 좁아져 빠지는 일이 없음
// radii: 거리를 직접 고르면 [그 거리] 하나만 (11/28)
export function pickNearby(
  shops: LunchShop[],
  here: Point,
  day: Day,
  extra: LunchShop[] = [],
  radii: readonly number[] = RADII_KM,
): { radiusKm: number; widened: boolean; shops: NearbyShop[] } {
  const near = (list: LunchShop[]) =>
    list
      .filter((s) => lunchOpenOn(s, day))
      .map((s) => {
        const km = distanceKm(here, s);
        return { ...s, km, walk: walkMinutes(km) };
      });
  const today = near(shops);
  const others = near(extra);
  for (const radiusKm of radii) {
    const inside = today.filter((s) => s.km <= radiusKm);
    const last = radiusKm === radii[radii.length - 1];
    if (inside.length >= MIN_SHOPS || last) {
      return { radiusKm, widened: radiusKm !== radii[0], shops: [...inside, ...others.filter((s) => s.km <= radiusKm)] };
    }
  }
  return { radiusKm: radii[0], widened: false, shops: [] }; // 도달하지 않음 (타입용)
}

// 가격 단계 시트: 단계마다 오늘 보여줄 가게 수 · 반경, 2km 안 5곳 미만이면 잠김
export type TierInfo = { limit: number; count: number; radiusKm: number; locked: boolean };
export function tierInfo(shops: LunchShop[], here: Point, day: Day, radii: readonly number[] = RADII_KM): TierInfo[] {
  return PRICE_TIERS.map((limit) => {
    const near = pickNearby(shops.filter((s) => underLimit(s, limit)), here, day, [], radii);
    // 2km 전에 멈췄으면 20곳 이상이라 충분. 2km까지 넓혔는데 5곳이 안 되면 잠금 (거리를 고르면 그 거리 안에서)
    const locked = near.radiusKm === radii[radii.length - 1] && near.shops.length < MIN_TIER_SHOPS;
    return { limit, count: near.shops.length, radiusKm: near.radiusKm, locked };
  });
}

// 핀 · 목록에 보여줄 한 가지 가격: 대표 메뉴 가격 → 점심 최고가 → 최저가(~)
export function displayPrice(shop: LunchShop): { yen: number; from: boolean } | null {
  if (shop.typicalPrice !== null) return { yen: shop.typicalPrice, from: false };
  if (shop.priceMax !== null) return { yen: shop.priceMax, from: false };
  if (shop.priceMin !== null) return { yen: shop.priceMin, from: true };
  return null;
}

export function priceLabel(shop: LunchShop, t: T): string {
  const p = displayPrice(shop);
  return p ? t(p.from ? "price.from" : "price.yen", { n: yen(p.yen) }) : t("price.unknown");
}

// 동네 골라서 보기 (10/22 결정: 위치를 못 쓰거나 근처에 가게가 없을 때). 동네마다 가게들의 가운데, 가게 많은 순
export function areaCenters(shops: LunchShop[]): { code: string; point: Point; count: number }[] {
  const sums = new Map<string, { lat: number; lng: number; count: number }>();
  for (const s of shops) {
    if (!s.areaCode || !AREA_CODES.has(s.areaCode)) continue;
    const a = sums.get(s.areaCode) ?? { lat: 0, lng: 0, count: 0 };
    sums.set(s.areaCode, { lat: a.lat + s.lat, lng: a.lng + s.lng, count: a.count + 1 });
  }
  return [...sums.entries()]
    .map(([code, a]) => ({ code, point: { lat: a.lat / a.count, lng: a.lng / a.count }, count: a.count }))
    .sort((a, b) => b.count - a.count);
}

// 점심이 다 끝난 뒤: 다음에 점심을 여는 날(며칠 뒤)과 그날 가장 이른 시작 시각. 모르면 null
export function nextLunch(shops: LunchShop[], today: Day): { days: number; day: Day; start: string } | null {
  const from = DAYS.indexOf(today);
  for (let days = 1; days <= 7; days += 1) {
    const day = DAYS[(from + days) % 7];
    let best: string | null = null;
    for (const s of shops) {
      const w = windowOn(s, day);
      if (!lunchOpenOn(s, day) || !w) continue;
      const m = toMinutes(w.start);
      if (m !== null && (best === null || m < (toMinutes(best) ?? Infinity))) best = w.start;
    }
    if (best) return { days, day, start: best };
  }
  return null;
}

// ---------------------------------------------------------------- 룰렛 · 결과 카드

// 오늘 주문할 수 있는 마지막 시각(분): 라스트오더가 있으면 그것, 없으면 점심 영업 끝. 모르면 null
export function orderCutoff(shop: LunchShop, day: Day): number | null {
  const w = windowOn(shop, day);
  if (!w) return null;
  const lastOrder = w.last_order ? toMinutes(w.last_order) : null;
  return lastOrder ?? toMinutes(w.end);
}

// 룰렛 후보: 오늘 아직 주문할 수 있는 가게 (시간을 모르는 가게는 넣음)
export function rouletteCandidates<T extends LunchShop>(shops: T[], day: Day, minutes: number): T[] {
  return shops.filter((s) => {
    const cutoff = orderCutoff(s, day);
    return cutoff === null || minutes < cutoff;
  });
}

// 무작위로 한 곳. 다시 돌리면 직전 결과는 뺌 (후보가 한 곳뿐이면 그대로)
export function pickShop<T extends { id: string }>(pool: T[], previousId: string | null, rand = Math.random): T | null {
  const options = pool.length > 1 ? pool.filter((s) => s.id !== previousId) : pool;
  return options.length ? options[Math.floor(rand() * options.length)] : null;
}

// 룰렛 연출: 핀을 차례로 깜빡이다 점점 느려지며 결과에서 멈춤. 각 단계 = [깜빡일 가게, 다음 단계까지 ms]
export const SPIN_STEPS = 12;
export function spinSteps(pool: { id: string }[], winnerId: string, rand = Math.random): { id: string; ms: number }[] {
  const steps: { id: string; ms: number }[] = [];
  for (let i = 0; i < SPIN_STEPS - 1; i++) {
    let id = pool[Math.floor(rand() * pool.length)].id;
    if (pool.length > 1 && id === steps[i - 1]?.id) id = pool[(pool.findIndex((s) => s.id === id) + 1) % pool.length].id;
    steps.push({ id, ms: Math.round(50 + 200 * (i / (SPIN_STEPS - 2)) ** 2) }); // 50ms → 250ms
  }
  steps.push({ id: winnerId, ms: 0 });
  return steps;
}

export function formatDuration(min: number, t: T): string {
  const h = Math.floor(min / 60);
  const m = min % 60;
  return t(h && m ? "time.hm" : h ? "time.h" : "time.m", { h, m });
}

export const CLOSING_SOON_MIN = 30; // 이보다 적게 남으면 '곧 마감'으로 강조

// 결과 카드의 오늘 점심 시간 한 줄
export function lunchTimeText(shop: LunchShop, day: Day, minutes: number, t: T): { text: string; soon: boolean } {
  const w = windowOn(shop, day);
  const start = w ? toMinutes(w.start) : null;
  const cutoff = orderCutoff(shop, day);
  if (!w || start === null || cutoff === null) return { text: t("lunch.unknown"), soon: false };
  const range = w.last_order
    ? t("lunch.rangeLastOrder", { start: w.start, end: w.end, lastOrder: w.last_order })
    : t("lunch.range", { start: w.start, end: w.end });
  if (minutes < start) return { text: t("lunch.opensAt", { range, start: w.start }), soon: false };
  if (minutes >= cutoff) return { text: t("lunch.ordersOver", { range }), soon: false };
  const left = cutoff - minutes;
  return {
    text: t(w.last_order ? "lunch.untilLastOrder" : "lunch.untilClose", { range, left: formatDuration(left, t) }),
    soon: left <= CLOSING_SOON_MIN,
  };
}

// 결과 카드용 짧은 점심 시간 (11/17 상권: "정보가 너무 많이 적혀있어"). 주문 마감이 영업 끝과 같으면 한 번만
// 예) 점심 15:00까지 (1시간 남음) / 점심 14:30까지 · 주문 14:00까지 (40분 남음)
export function lunchTimeShort(shop: LunchShop, day: Day, minutes: number, t: T): { text: string; soon: boolean } {
  const w = windowOn(shop, day);
  const start = w ? toMinutes(w.start) : null;
  const cutoff = orderCutoff(shop, day);
  if (!w || start === null || cutoff === null) return { text: t("lunch.unknown"), soon: false };
  if (minutes < start) return { text: t("lunchShort.before", { start: w.start, end: w.end }), soon: false };
  if (minutes >= cutoff) return { text: t("lunchShort.over"), soon: false };
  const left = cutoff - minutes;
  const order = w.last_order && w.last_order !== w.end;
  return {
    text: order
      ? t("lunchShort.untilOrder", { end: w.end, lastOrder: w.last_order as string, left: formatDuration(left, t) })
      : t("lunchShort.until", { end: w.end, left: formatDuration(left, t) }),
    soon: left <= CLOSING_SOON_MIN,
  };
}

// 결과 카드의 점심 가격: 적힌 범위 그대로, 없으면 대표 메뉴 가격
export function priceRange(shop: LunchShop, t: T): string {
  const { priceMin: lo, priceMax: hi, typicalPrice: typical } = shop;
  if (lo !== null && hi !== null) return lo === hi ? t("price.yen", { n: yen(lo) }) : t("price.range", { lo: yen(lo), hi: yen(hi) });
  if (hi !== null) return t("price.yen", { n: yen(hi) });
  if (lo !== null) return t("price.from", { n: yen(lo) });
  if (typical !== null) return t("price.yen", { n: yen(typical) });
  return t("price.unknown");
}

// 배지: 적힌 점심 가격이 전부 상한 이하면 '가격 확인됨', 대표 메뉴 단서로 AI가 판단했으면 'AI 판단', 점심 가격이 없으면 'unknown'
export function priceBadge(shop: LunchShop, limit = 990): "confirmed" | "ai" | "unknown" {
  if (priceUnknown(shop)) return "unknown";
  return shop.priceMax !== null && shop.priceMax <= limit ? "confirmed" : "ai";
}

// 구글 지도에서 그 가게 페이지 (리뷰 · 메뉴 · 경로 버튼). 장소 ID로 찾고, 못 찾으면 이름으로 (12/12)
export function placeUrl(name: string, placeId: string): string {
  return `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(name)}&query_place_id=${encodeURIComponent(placeId)}`;
}

// 구글 지도 버튼 (12/12 지인 피드백: 좌표로만 열면 핀만 뜨고 가게 정보를 못 봄)
// 장소 ID가 있으면 가게 페이지, 없으면 예전처럼 좌표로 길찾기
export function mapsUrl(p: Point & { name: string; placeId?: string | null }): string {
  if (p.placeId) return placeUrl(p.name, p.placeId);
  return `https://www.google.com/maps/dir/?api=1&destination=${p.lat},${p.lng}&travelmode=walking`;
}
