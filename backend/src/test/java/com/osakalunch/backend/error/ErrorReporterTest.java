package com.osakalunch.backend.error;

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
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** 가짜 GitHub(내 컴퓨터의 작은 서버)로 실제 HTTP 요청까지 확인. 이슈를 기억하고, 열린 것과 전부를 가려서 돌려줌 */
class ErrorReporterTest {

    record Sent(String method, String path, String auth, String body) {
    }

    static final String DAY1 = "2026-12-29T03:00:00Z"; // 오사카 12/29 낮 12시
    static final String DAY2 = "2026-12-30T03:00:00Z";

    final ObjectMapper json = new ObjectMapper();
    final List<Sent> sent = new ArrayList<>();
    final List<Map<String, Object>> issues = new ArrayList<>();
    String githubNow = DAY1;
    int createStatus = 201;
    HttpServer github;

    @BeforeEach
    void start() throws IOException {
        github = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        github.createContext("/", ex -> {
            String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            String path = ex.getRequestURI().toString();
            sent.add(new Sent(ex.getRequestMethod(), path, ex.getRequestHeaders().getFirst("Authorization"), body));
            int status = 200;
            Object answer;
            if (ex.getRequestMethod().equals("GET")) {
                answer = path.contains("state=open") ? issues.stream().filter(i -> i.get("state").equals("open")).toList() : issues;
            } else {
                status = createStatus;
                answer = Map.of("number", issues.size() + 1);
                if (status == 201 && path.endsWith("/issues")) addIssue(json.readTree(body).path("title").asString(), githubNow);
            }
            byte[] out = json.writeValueAsBytes(answer);
            ex.sendResponseHeaders(status, out.length);
            ex.getResponseBody().write(out);
            ex.close();
        });
        github.start();
    }

    @AfterEach
    void stop() {
        github.stop(0);
    }

    Map<String, Object> addIssue(String title, String createdAt) {
        Map<String, Object> issue = new HashMap<>(Map.of("number", issues.size() + 1, "title", title, "state", "open", "created_at", createdAt));
        issues.add(issue);
        return issue;
    }

    /** 새로 만들 때마다 서버가 다시 켜진 것과 같음 (기억하는 것이 없음) */
    ErrorReporter reporter(String token, String now) {
        githubNow = now;
        return new ErrorReporter(json, token, "http://localhost:" + github.getAddress().getPort(), "someone/app", 3,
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
        ErrorReporter r = reporter("t0ken", DAY1);
        report(r, "/a");
        report(r, "/a");
        assertThat(sent.stream().filter(s -> s.method().equals("GET")).map(Sent::path)).containsExactly(
                "/repos/someone/app/issues?state=open&creator=someone&per_page=100",
                "/repos/someone/app/issues?state=all&since=2026-12-28T15:00:00Z&creator=someone&per_page=100"); // 오사카 0시부터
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
        report(reporter("t", DAY1), "/a");
        report(reporter("t", DAY2), "/a");
        assertThat(issues).hasSize(1);
        assertThat(posts()).hasSize(2);
        assertThat(posts().get(1).path()).isEqualTo("/repos/someone/app/issues/1/comments");
    }

    @Test
    void 새_이슈는_하루_세_건까지이고_서버가_다시_켜져도_이어서_셈() {
        ErrorReporter before = reporter("t", DAY1);
        for (String route : List.of("/a", "/b")) report(before, route);
        ErrorReporter after = reporter("t", DAY1);
        for (String route : List.of("/c", "/d", "/e")) report(after, route);
        assertThat(issues).hasSize(3);

        report(reporter("t", DAY2), "/f"); // 날이 바뀌면 다시 0부터
        assertThat(issues).hasSize(4);
    }

    @Test
    void 에러가_아닌_이슈와_PR은_세지_않음() {
        addIssue("메뉴 화면 아이디어", DAY1);
        addIssue("[에러 #1] 고침", DAY1).put("pull_request", Map.of());
        addIssue("[에러] 어제 것 · 0000000000", "2026-12-28T14:59:59Z").put("state", "closed"); // 오사카 12/28 23:59
        ErrorReporter r = reporter("t", DAY1);
        for (String route : List.of("/a", "/b", "/c", "/d")) report(r, route);
        assertThat(issues).hasSize(3 + 3);
    }

    @Test
    void 오늘_올리고_닫은_에러는_고침이_배포되기_전이라_또_올리지_않음() {
        report(reporter("t", DAY1), "/a");
        issues.get(0).put("state", "closed");
        report(reporter("t", DAY1), "/a");
        assertThat(issues).hasSize(1);

        report(reporter("t", DAY2), "/a"); // 다음 날에도 나면 덜 고쳐진 것
        assertThat(issues).hasSize(2);
    }

    @Test
    void 토큰이_없으면_아무것도_보내지_않음() {
        report(reporter(" ", DAY1), "/a");
        assertThat(sent).isEmpty();
    }

    @Test
    void 올리지_못하면_서버는_그대로이고_다음에_다시_시도() {
        ErrorReporter r = reporter("t", DAY1);
        createStatus = 503;
        report(r, "/a");
        createStatus = 201;
        report(r, "/a");
        assertThat(posts()).hasSize(2);
        assertThat(issues).hasSize(1);
    }
}
