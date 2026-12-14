-- 부하 테스트용 내 컴퓨터 DB (12/14). 운영 Supabase가 아니라 로컬 Postgres에만 실행
-- 서버가 이번 시나리오에서 읽고 쓰는 표만 만듦 (supabase/migrations의 001 · 005 · 016과 같은 칸)
create table if not exists shops (
  id text primary key, name text not null, address text, lat double precision, lng double precision,
  genre_name text, genre_catch text, catch text, budget_name text, budget_average text, budget_memo text,
  open_text text, close_text text, shop_detail_memo text, other_memo text, photo_url text, hotpepper_url text,
  middle_area_code text, text_hash text not null, fetched_at timestamptz not null,
  google_place_id text, place_checked_at timestamptz
);
create table if not exists translations (
  id text primary key, lang text not null, version text not null, messages text not null,
  model text not null, created_at timestamptz not null default now()
);
create table if not exists daily_usage (
  day date not null, kind text not null, used integer not null default 0, primary key (day, kind)
);

-- 가짜 가게 하나 (좌표가 있어야 한도 카운터까지 감)
insert into shops (id, name, lat, lng, text_hash, fetched_at)
values ('LOADTEST0001', '부하 테스트 가게', 34.7025, 135.4959, 'loadtest', now())
on conflict (id) do nothing;
