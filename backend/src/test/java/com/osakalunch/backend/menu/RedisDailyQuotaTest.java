package com.osakalunch.backend.menu;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.redis.connection.lettuce.LettuceClientConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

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

    // 12/29 OL-110: 운영에서 서버가 켜진 뒤 첫 연결이 늦어서 끊겼음 → 그날 처음 대표 메뉴를 연 사람은 메뉴를 못 봄
    @Test
    void 첫_연결은_끊기기_쉬워서_미리_연결해_둬야_첫_손님도_잡음() throws IOException {
        try (SlowFirstRedis slow = new SlowFirstRedis()) {
            assertThat(slow.quota().take(DAY, "menu_hint", 1, 5)).as("미리 연결하지 않으면 못 잡음").isZero();
        }
        try (SlowFirstRedis slow = new SlowFirstRedis()) {
            RedisDailyQuota ahead = slow.quota();
            assertThat(ahead.connect(5, Duration.ofMillis(10))).isTrue();
            assertThat(slow.connections.get()).as("첫 번째는 끊기고 다시 연결함").isGreaterThan(1);
            assertThat(ahead.take(DAY, "menu_hint", 1, 5)).isEqualTo(1);
        }
    }

    @Test
    void 끝내_연결하지_못하면_그만둠() {
        LettuceConnectionFactory down = connect("redis://localhost:1", Duration.ofSeconds(1));
        try {
            assertThat(new RedisDailyQuota(new StringRedisTemplate(down)).connect(2, Duration.ofMillis(10))).isFalse();
        } finally {
            down.destroy();
        }
    }

    /** 첫 연결은 받기만 하고 답하지 않는 Redis (느려서 끊기는 첫 연결과 같음). 다음 연결부터는 진짜 Redis로 이어 줌 */
    static class SlowFirstRedis implements AutoCloseable {

        final AtomicInteger connections = new AtomicInteger();
        private final ServerSocket server = new ServerSocket(0);
        private final List<Socket> sockets = new CopyOnWriteArrayList<>();
        private final LettuceConnectionFactory client = connect("redis://localhost:" + server.getLocalPort(), Duration.ofSeconds(1));

        SlowFirstRedis() throws IOException {
            run(() -> {
                while (true) {
                    Socket in = open(server.accept());
                    if (connections.incrementAndGet() == 1) continue;
                    URI real = URI.create(System.getenv("REDIS_TEST_URL"));
                    Socket out = open(new Socket(real.getHost(), real.getPort()));
                    run(() -> in.getInputStream().transferTo(out.getOutputStream()));
                    run(() -> out.getInputStream().transferTo(in.getOutputStream()));
                }
            });
        }

        RedisDailyQuota quota() {
            return new RedisDailyQuota(new StringRedisTemplate(client));
        }

        private Socket open(Socket s) {
            sockets.add(s);
            return s;
        }

        interface Io {
            void run() throws IOException;
        }

        private static void run(Io io) {
            Thread t = new Thread(() -> {
                try {
                    io.run();
                } catch (IOException closed) {
                    // 시험이 끝나서 닫음
                }
            });
            t.setDaemon(true);
            t.start();
        }

        @Override
        public void close() throws IOException {
            client.destroy();
            server.close();
            for (Socket s : sockets) s.close();
        }
    }

    private static LettuceConnectionFactory connect(String url) {
        return connect(url, Duration.ofSeconds(60));
    }

    private static LettuceConnectionFactory connect(String url, Duration timeout) {
        LettuceConnectionFactory f = new LettuceConnectionFactory(LettuceConnectionFactory.createRedisConfiguration(url),
                LettuceClientConfiguration.builder().commandTimeout(timeout).build());
        f.afterPropertiesSet();
        f.start();
        return f;
    }
}
