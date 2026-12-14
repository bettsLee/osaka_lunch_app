package com.osakalunch.backend.menu;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Redis로 세는 하루 한도 = SPRING_DATA_REDIS_URL이 있을 때.
 * 진짜 Redis가 있어야 해서 REDIS_TEST_URL이 있을 때만 돌림 (CI는 Redis를 같이 띄워서 늘 돌림)
 */
@EnabledIfEnvironmentVariable(named = "REDIS_TEST_URL", matches = ".+")
class RedisDailyQuotaTest extends DailyQuotaContract {

    private LettuceConnectionFactory connection;
    private DailyQuota quota;

    @BeforeEach
    void setUp() {
        connection = connect(System.getenv("REDIS_TEST_URL"));
        StringRedisTemplate redis = new StringRedisTemplate(connection);
        redis.getConnectionFactory().getConnection().serverCommands().flushDb();
        quota = new RedisDailyQuota(redis);
    }

    @AfterEach
    void tearDown() {
        connection.destroy();
    }

    @Override
    DailyQuota quota() {
        return quota;
    }

    @Test
    void 쓴_수는_이틀_뒤에_저절로_지워짐() {
        quota.take(DAY, "menu_hint", 1, 5);
        StringRedisTemplate redis = new StringRedisTemplate(connection);
        assertThat(redis.opsForValue().get("quota:menu_hint:2026-12-14")).isEqualTo("1");
        assertThat(redis.getExpire("quota:menu_hint:2026-12-14")).isBetween(172_000L, 172_800L);
    }

    @Test
    void Redis가_꺼져_있으면_잡지_않음() {
        LettuceConnectionFactory down = connect("redis://localhost:1");
        try {
            DailyQuota broken = new RedisDailyQuota(new StringRedisTemplate(down));
            assertThat(broken.take(DAY, "menu_hint", 1, 5)).isZero();
            broken.giveBack(DAY, "menu_hint", 1); // 오류를 던지지 않음
        } finally {
            down.destroy();
        }
    }

    private static LettuceConnectionFactory connect(String url) {
        LettuceConnectionFactory f = new LettuceConnectionFactory(LettuceConnectionFactory.createRedisConfiguration(url));
        f.afterPropertiesSet();
        f.start();
        return f;
    }
}
