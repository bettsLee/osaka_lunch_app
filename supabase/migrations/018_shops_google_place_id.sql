-- 가게마다 구글 장소 ID 저장 (12/12)
-- 길찾기 버튼이 좌표로만 구글 지도를 열어서 핀만 뜨고 가게 정보(리뷰 · 메뉴)를 못 봄 (지인 피드백, 12/12)
-- 장소 ID가 있으면 버튼이 그 가게의 구글 지도 페이지를 바로 엶. 길찾기는 그 페이지의 '경로' 버튼으로
-- 구글 약관: 장소 ID는 저장 제한의 예외라 계속 저장해도 됨 (다른 구글 콘텐츠는 저장하지 않음)
-- batch/find_places.py가 채움. collect.py는 이 두 칸을 보내지 않아서 갱신해도 그대로 남음
-- Supabase 대시보드 > SQL Editor에서 한 번 실행. 다시 실행해도 됨

alter table public.shops add column if not exists google_place_id  text;        -- 못 찾았으면 null
alter table public.shops add column if not exists place_checked_at timestamptz; -- 찾아본 시각 (null이면 아직 안 찾아봄)

-- 확인: select count(*) filter (where google_place_id is not null) as found, count(*) filter (where place_checked_at is not null) as checked, count(*) from public.shops;
