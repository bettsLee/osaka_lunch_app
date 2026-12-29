package com.osakalunch.backend.error;

import com.osakalunch.backend.menu.DailyQuota;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** 가짜 GitHub(내 컴퓨터의 작은 서버)로 실제 HTTP 요청까지 확인 */
class ErrorReporterTest {

    record Sent(String method, String path, String auth, String body) {
    }

    final ObjectMapper json = new ObjectMapper();
    final List<Sent> sent = new ArrayList<>();
    final Map<String, Integer> used = new HashMap<>();
    String openIssues = "[]";
    int createStatus = 201;
    HttpServer github;

    /** 메모리에 세는 하루 한도 (계산은 DbDailyQuota와 같음) */
    final DailyQuota quota = new DailyQuota() {
        @Override
        public int take(LocalDate day, String kind, int want, int limit) {
            int n = Math.max(0, Math.min(want, limit - used.getOrDefault(day + kind, 0)));
            used.merge(day + kind, n, Integer::sum);
            return n;
        }

        @Override
        public void giveBack(LocalDate day, String kind, int n) {
            used.merge(day + kind, -n, Integer::sum);
        }
    };

    @BeforeEach
    void start() throws IOException {
        github = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        github.createContext("/", ex -> {
            String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            sent.add(new Sent(ex.getRequestMethod(), ex.getRequestURI().toString(), ex.getRequestHeaders().getFirst("Authorization"), body));
            boolean read = ex.getRequestMethod().equals("GET");
            byte[] out = (read ? openIssues : "{\"number\":7}").getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(read ? 200 : createStatus, out.length);
            ex.getResponseBody().write(out);
            ex.close();
        });
        github.start();
    }

    @AfterEach
    void stop() {
        github.stop(0);
    }

    ErrorReporter reporter(String token, String now) {
        return new ErrorReporter(json, quota, token, "http://localhost:" + github.getAddress().getPort(), "someone/app", 3,
                Runnable::run, Clock.fixed(Instant.parse(now), ZoneId.of("Asia/Tokyo")));
    }

    void report(ErrorReporter reporter, String route) {
        reporter.report(new IllegalStateException("비밀"), "GET", route, "abc1234");
    }

    List<Sent> posts() {
        return sent.stream().filter(s -> s.method().equals("POST")).toList();
    }

    @Test
    void 이슈를_만들고_같은_에러는_하루_한_번만() {
        ErrorReporter r = reporter("t0ken", "2026-12-29T03:00:00Z");
        report(r, "/a");
        report(r, "/a");
        assertThat(sent.get(0).path()).isEqualTo("/repos/someone/app/issues?state=open&per_page=100&creator=someone");
        assertThat(posts()).hasSize(1);
        Sent made = posts().get(0);
        assertThat(made.path()).isEqualTo("/repos/someone/app/issues");
        assertThat(made.auth()).isEqualTo("Bearer t0ken");
        JsonNode body = json.readTree(made.body());
        assertThat(body.path("title").asString()).startsWith(ErrorReport.TITLE_PREFIX + "IllegalStateException");
        assertThat(body.path("body").asString()).contains("GET /a").doesNotContain("비밀");
    }

    @Test
    void 아직_열린_이슈가_있으면_다음_날에는_댓글만() {
        report(reporter("t", "2026-12-29T03:00:00Z"), "/a");
        String title = json.readTree(posts().get(0).body()).path("title").asString();
        openIssues = json.writeValueAsString(List.of(Map.of("number", 7, "title", title)));
        report(reporter("t", "2026-12-30T03:00:00Z"), "/a");
        assertThat(posts()).hasSize(2);
        assertThat(posts().get(1).path()).isEqualTo("/repos/someone/app/issues/7/comments");
        assertThat(used).doesNotContainKey("2026-12-30" + ErrorReporter.TOTAL); // 댓글은 AI를 돌리지 않아서 한도에 안 셈
    }

    @Test
    void 새_이슈는_하루_세_건까지() {
        ErrorReporter r = reporter("t", "2026-12-29T03:00:00Z");
        for (String route : List.of("/a", "/b", "/c", "/d", "/e")) report(r, route);
        assertThat(posts()).hasSize(3);
    }

    @Test
    void 토큰이_없으면_아무것도_보내지_않음() {
        report(reporter(" ", "2026-12-29T03:00:00Z"), "/a");
        assertThat(sent).isEmpty();
    }

    @Test
    void 올리지_못하면_서버는_그대로이고_다음에_다시_시도() {
        ErrorReporter r = reporter("t", "2026-12-29T03:00:00Z");
        createStatus = 503;
        report(r, "/a");
        createStatus = 201;
        report(r, "/a");
        assertThat(posts()).hasSize(2);
    }
}
