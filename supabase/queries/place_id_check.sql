-- 장소 ID 확인 (12/12, 018 · batch/find_places.py 다음)
-- 1) 몇 곳이나 찾았나
select count(*) filter (where google_place_id is not null) as found,
       count(*) filter (where place_checked_at is not null and google_place_id is null) as not_found,
       count(*) filter (where place_checked_at is null) as not_checked,
       count(*) as total
from public.shops;

-- 2) 맞는 가게가 뜨나: 앱에 나오는 가게 중 장소 ID를 찾은 곳에서 무작위 30곳
--    link를 열어 구글 지도의 가게 이름 · 위치가 name과 같은 가게인지 O/X로 적기 (결과는 숫자만 남김)
select s.name, s.address,
       'https://www.google.com/maps/search/?api=1&query=' || replace(s.name, ' ', '%20') || '&query_place_id=' || s.google_place_id as link
from public.shops s
join public.shop_ai a on a.shop_id = s.id and a.error is null
where s.google_place_id is not null
order by random()
limit 30;
