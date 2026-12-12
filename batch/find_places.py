#!/usr/bin/env python3
"""
장소 ID 배치: 아직 찾아보지 않은 가게마다 구글 장소 ID를 한 번 찾아 shops에 저장 (12/12)

화면의 '구글 지도' 버튼이 좌표로만 열어서 핀만 뜨고 가게 정보(리뷰 · 메뉴)를 못 봤음 (지인 피드백, 12/12).
장소 ID가 있으면 버튼이 그 가게의 구글 지도 페이지를 바로 엶.

찾는 방법
  - Places API Text Search (New)에 가게 이름으로 묻고, 핫페퍼 좌표 둘레 BOX_M 안으로만 찾게 함
  - 받는 칸은 장소 ID 하나뿐 (Text Search Essentials IDs Only: 무료). 이름 · 주소 같은 구글 콘텐츠는 받지도 저장하지도 않음
  - 구글 약관: 장소 ID는 저장 제한의 예외라 계속 저장해도 됨
  - 못 찾은 가게는 google_place_id를 비운 채 찾아본 시각만 남김 → 다시 묻지 않음. 화면은 예전처럼 좌표로 엶
  - 요청이 실패한 가게는 시각을 남기지 않음 → 다음 실행에 다시

환경 변수 (값은 저장소에 올리지 않기)
  SUPABASE_URL                 https://프로젝트.supabase.co
  SUPABASE_SERVICE_ROLE_KEY    배치 전용 키
  GOOGLE_PLACES_API_KEY        구글 Places API 키. 없으면 아무것도 하지 않고 끝냄

사용법
  python3 batch/find_places.py --dry-run     # 찾을 가게 수만 보기
  python3 batch/find_places.py --limit 30    # 30곳만 (시험용)
  python3 batch/find_places.py               # 찾을 가게 전부
"""
import argparse
import concurrent.futures
import datetime
import json
import math
import os
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from structure_shops import read_all, supabase, too_many_failures  # noqa: E402

SEARCH = "https://places.googleapis.com/v1/places:searchText"
FIELD_MASK = "places.id"  # 장소 ID만 (IDs Only SKU). 다른 칸을 더하면 유료 SKU가 됨
BOX_M = 100               # 핫페퍼 좌표에서 동서남북으로 이만큼 안에서만 찾음
RETRY_CODES = (429, 500, 502, 503)


def box(lat, lng, m=BOX_M):
    """좌표 둘레 m미터 사각형 (Text Search의 locationRestriction은 사각형만 받음)"""
    dlat = m / 111_320
    dlng = m / (111_320 * math.cos(math.radians(lat)))
    return {"rectangle": {"low": {"latitude": lat - dlat, "longitude": lng - dlng},
                          "high": {"latitude": lat + dlat, "longitude": lng + dlng}}}


def request_body(shop):
    return {"textQuery": shop["name"], "languageCode": "ja", "regionCode": "JP", "pageSize": 1,
            "locationRestriction": box(shop["lat"], shop["lng"])}


def first_place_id(body):
    """응답에서 첫 번째 장소 ID. 범위 안에 없으면 None"""
    places = (body or {}).get("places") or []
    place_id = places[0].get("id") if places else None
    return place_id or None


def search(shop, key):
    data = json.dumps(request_body(shop), ensure_ascii=False).encode("utf-8")
    headers = {"Content-Type": "application/json", "X-Goog-Api-Key": key, "X-Goog-FieldMask": FIELD_MASK}
    for attempt in range(3):
        req = urllib.request.Request(SEARCH, data=data, method="POST", headers=headers)
        try:
            with urllib.request.urlopen(req, timeout=20) as r:
                text = r.read().decode("utf-8")
            return first_place_id(json.loads(text) if text else None)
        except urllib.error.HTTPError as e:
            if e.code in RETRY_CODES and attempt < 2:
                time.sleep(2 * 2 ** attempt)  # 한도에 걸리면 2초 · 4초 쉬고 다시
                continue
            raise RuntimeError(f"HTTP {e.code} {e.read().decode('utf-8')[:200]}") from None


def work(shop, key):
    """찾고 바로 저장. 실패하면 저장하지 않고 이유만 돌려줌 (다음 실행에 다시)"""
    try:
        place_id = search(shop, key)
    except Exception as e:  # 한 곳이 실패해도 나머지는 계속
        return shop, None, f"{type(e).__name__}: {e}"
    now = datetime.datetime.now(datetime.timezone.utc).isoformat()
    supabase("PATCH", "shops?id=eq." + urllib.parse.quote(shop["id"]),
             {"google_place_id": place_id, "place_checked_at": now}, prefer="return=minimal")
    return shop, place_id, None


def main():
    ap = argparse.ArgumentParser(description="장소 ID 배치")
    ap.add_argument("--dry-run", action="store_true", help="찾을 가게 수만 보기")
    ap.add_argument("--limit", type=int, default=0, help="이번에 찾을 최대 가게 수 (0이면 전부)")
    ap.add_argument("--workers", type=int, default=4, help="동시에 부를 개수")
    ap.add_argument("--max-minutes", type=float, default=15, help="이 시간이 지나면 새로 시작하지 않음 (남은 건 다음 실행에)")
    args = ap.parse_args()

    key = os.environ.get("GOOGLE_PLACES_API_KEY")
    if not key and not args.dry_run:
        print("GOOGLE_PLACES_API_KEY가 없어서 장소 ID 찾기를 건너뛰어요")
        return

    shops = read_all("shops", "id,name,lat,lng,place_checked_at", "id")
    todo = [s for s in shops if s["place_checked_at"] is None and s["lat"] is not None and s["lng"] is not None]
    print(f"가게 {len(shops)}곳 · 장소 ID를 찾을 가게 {len(todo)}곳")
    if args.limit:
        todo = todo[:args.limit]
    if args.dry_run or not todo:
        return

    deadline = time.monotonic() + args.max_minutes * 60
    processed = found = failed = 0
    errors = []
    with concurrent.futures.ThreadPoolExecutor(args.workers) as pool:
        queue, pending = iter(todo), set()

        def submit_next():
            shop = next(queue, None) if time.monotonic() < deadline else None
            if shop is not None:
                pending.add(pool.submit(work, shop, key))

        for _ in range(args.workers):
            submit_next()
        while pending:
            finished, _ = concurrent.futures.wait(pending, return_when=concurrent.futures.FIRST_COMPLETED)
            for f in finished:
                pending.discard(f)
                _, place_id, error = f.result()
                processed += 1
                found += place_id is not None
                if error:
                    failed += 1
                    errors.append(error)
                if processed % 500 == 0:
                    print(f"  {processed}/{len(todo)}곳 처리", flush=True)
                if too_many_failures(failed, processed) and processed >= 20:
                    queue = iter(())  # 키 · 권한 문제로 보고 새로 시작하지 않음
                submit_next()

    left = len(todo) - processed
    summary = (f"찾아본 가게 {processed}곳 · 장소 ID 찾음 {found}곳 · 범위 안에 없음 {processed - found - failed}곳 · "
               f"실패 {failed}곳 · 이번에 못 한 곳 {left}곳 (다음 실행에)")
    print(summary)
    if errors:
        print("실패 예: " + errors[0])
    if os.environ.get("GITHUB_ACTIONS"):
        print(f"::notice title=장소 ID::{summary}")
    if too_many_failures(failed, processed):
        sys.exit(f"실패가 너무 많아요({failed}/{processed}). 키 · Places API (New) 사용 설정 · 키 제한을 확인해 주세요.")


if __name__ == "__main__":
    main()
