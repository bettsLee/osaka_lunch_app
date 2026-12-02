-- 서버 깨우기 시간을 7:00~24:00으로 늘리기 (12/2, OL-98)
-- 출시 3일(11/30~12/2) 숫자: 결과 카드 55번 중 23번(42%)이 10~18시 밖(밤 · 새벽 · 아침)이었고,
-- 대표 메뉴 '못 받음' 6번 중 5번이 서버가 잠든 시간(015의 10:00~17:50 밖)이었음
-- 시간: UTC 22:00~14:50 = 일본 · 한국 7:00~23:50 (pg_cron 시간은 UTC). 하루 17시간이라 Render 무료(월 750시간) 안
-- 015와 같은 이름이라 실행하면 예약이 이 내용으로 바뀜. 다시 실행해도 됨

select cron.schedule(
  'keep-api-awake',
  '*/10 0-14,22-23 * * *',
  $$ select net.http_get(url := 'https://osaka-lunch-api.onrender.com/health', timeout_milliseconds := 90000); $$
);
-- 확인: select schedule from cron.job where jobname = 'keep-api-awake';
