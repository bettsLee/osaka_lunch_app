package com.osakalunch.backend.menu;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.data.redis.connection.RedisConnectionCommands;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;

/**
 * 하루 한도를 Redis로 셈 (12/14, OL-102). SPRING_DATA_REDIS_URL이 있을 때 DailyQuotaConfig가 고름.
 * 열쇠 하나 = 종류 × 오사카 날짜 (예: quota:menu_hint:2026-12-14), 값 = 그날 쓴 수.
 * DB는 그날 줄을 잠가서(for update) 동시 요청을 줄 세움. Redis는 스크립트 하나를 통째로 실행하고
 * 그동안 다른 명령을 끼워 넣지 않아서, 읽기 → 계산 → 더하기를 잠금 없이 한 번에 할 수 있음
 */
public class RedisDailyQuota implements DailyQuota {

    private static final Logger log = LoggerFactory.getLogger(RedisDailyQuota.class);

    /** 지난 날짜 열쇠는 이틀 뒤 저절로 지워짐 (초) */
    static final long KEEP_SECONDS = 2 * 24 * 60 * 60;

    // DbDailyQuota.take와 같은 계산: 쓴 수를 읽고 → 남은 수 안에서 want까지 → 그만큼 더함
    // KEYS[1] = 열쇠, ARGV[1] = want, ARGV[2] = limit, ARGV[3] = 남겨 둘 시간(초)
    private static final RedisScript<Long> TAKE = RedisScript.of("""
            local used = tonumber(redis.call('GET', KEYS[1]) or '0')
            local n = math.max(0, math.min(tonumber(ARGV[1]), tonumber(ARGV[2]) - used))
            if n > 0 then redis.call('INCRBY', KEYS[1], n) end
            redis.call('EXPIRE', KEYS[1], ARGV[3])
            return n
            """, Long.class);

    // DbDailyQuota.giveBack과 같은 계산: 0 아래로는 내려가지 않음. 열쇠가 없으면(이미 지워짐) 아무것도 안 함
    private static final RedisScript<Long> GIVE_BACK = RedisScript.of("""
            local used = redis.call('GET', KEYS[1])
            if not used then return 0 end
            local left = math.max(0, tonumber(used) - tonumber(ARGV[1]))
            redis.call('SET', KEYS[1], left, 'KEEPTTL')
            return left
            """, Long.class);

    private final StringRedisTemplate redis;

    public RedisDailyQuota(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /**
     * 서버가 켜질 때 뒤에서 Redis에 미리 연결해 둠 (12/29, OL-110). 한 번 연결되면 계속 같은 연결을 씀.
     * 연결은 처음 쓸 때 맺는데, 무료 서버는 CPU가 0.1개라 그 첫 연결(클래스 읽기 + 암호화 연결)이 2초를 넘겨 끊겼음
     * → 서버가 켜진 뒤 처음 대표 메뉴를 연 사람은 메뉴를 못 봤음 (운영 기록 7일에서 5번 중 4번)
     */
    void connectInBackground() {
        Thread t = new Thread(() -> connect(5, Duration.ofSeconds(3)), "redis-connect");
        t.setDaemon(true);
        t.start();
    }

    /** 첫 번째는 느려서 끊기기 쉬움. 그사이 클래스를 읽어 둬서 다음 번에는 빨리 끝남 */
    boolean connect(int tries, Duration pause) {
        for (int i = 1; i <= tries; i++) {
            long started = System.nanoTime();
            try {
                redis.execute((RedisCallback<String>) RedisConnectionCommands::ping);
                log.info("Redis 연결됨 ({}번째, {}ms)", i, millisSince(started));
                return true;
            } catch (RuntimeException e) {
                log.warn("Redis에 미리 연결하지 못함 ({}번째, {}ms): {}", i, millisSince(started), reason(e));
            }
            try {
                Thread.sleep(pause.toMillis());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
        return false;
    }

    @Override
    public int take(LocalDate day, String kind, int want, int limit) {
        try {
            Long got = redis.execute(TAKE, List.of(key(day, kind)), String.valueOf(want), String.valueOf(limit), String.valueOf(KEEP_SECONDS));
            return got == null ? 0 : got.intValue();
        } catch (RuntimeException e) {
            log.warn("하루 한도를 세지 못해 막음 ({}): {}", kind, reason(e));
            return 0;
        }
    }

    @Override
    public void giveBack(LocalDate day, String kind, int n) {
        if (n <= 0) return;
        try {
            redis.execute(GIVE_BACK, List.of(key(day, kind)), String.valueOf(n));
        } catch (RuntimeException e) {
            log.warn("하루 한도를 돌려주지 못함 ({}): {}", kind, reason(e));
        }
    }

    private static String key(LocalDate day, String kind) {
        return "quota:" + kind + ":" + day;
    }

    private static long millisSince(long started) {
        return Duration.ofNanos(System.nanoTime() - started).toMillis();
    }

    /** 바깥 메시지는 늘 'Unable to connect to Redis'라서 가장 안쪽 이유를 남김 (연결 시간 초과인지, 주소 문제인지) */
    private static String reason(RuntimeException e) {
        return NestedExceptionUtils.getMostSpecificCause(e).getMessage();
    }
}
