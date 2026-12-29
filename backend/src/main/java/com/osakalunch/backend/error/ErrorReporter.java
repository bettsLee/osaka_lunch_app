package com.osakalunch.backend.error;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * 처리하지 못한 서버 에러를 GitHub 이슈로 올림 (12/29, OL-109). 이슈가 열리면 워크플로(error-fix.yml)가 이어받음
 * - 같은 에러는 하루 한 번, 새 이슈는 하루 dailyLimit건까지 (이슈 하나마다 AI가 돌아서)
 * - 오늘 몇 건인지는 GitHub에 이미 있는 이슈로 셈. Redis나 DB에 세면 그쪽이 멈췄을 때, 곧 신고가 가장 필요한 때에 신고도 멈춤
 *   (OL-110: 운영 첫 시험에서 Redis 연결이 실패해 신고가 올라가지 않았음)
 * - 아직 열린 이슈가 있으면 새로 만들지 않고 '또 났어요' 댓글만
 * - 사용자 응답을 기다리게 하지 않게 뒤에서 보내고, 신고가 실패해도 서버에는 영향이 없음
 * - 토큰은 Render 환경 변수에만 둠 (이 저장소의 이슈만 쓸 수 있는 것). 비어 있으면 꺼짐
 */
@Component
public class ErrorReporter {

    private static final Logger log = LoggerFactory.getLogger(ErrorReporter.class);
    private static final ZoneId OSAKA = ZoneId.of("Asia/Tokyo");

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final ObjectMapper json;
    private final String token;
    private final String issuesUrl;
    private final String owner;
    private final int dailyLimit;
    private final Executor background;
    private final Clock clock;

    /** 이 서버가 오늘 이미 처리한 에러. 같은 에러가 쏟아져도 GitHub를 한 번만 부르게 (날이 바뀌면 비움) */
    private final Set<String> done = new HashSet<>();
    private LocalDate doneDay;

    @Autowired
    public ErrorReporter(ObjectMapper json,
                         @Value("${error-report.github-token:}") String token,
                         @Value("${error-report.repository}") String repository,
                         @Value("${error-report.daily-limit:3}") int dailyLimit) {
        this(json, token, "https://api.github.com", repository, dailyLimit, oneThread(), Clock.system(OSAKA));
    }

    ErrorReporter(ObjectMapper json, String token, String api, String repository, int dailyLimit,
                  Executor background, Clock clock) {
        this.json = json;
        this.token = token.trim();
        this.issuesUrl = api + "/repos/" + repository + "/issues";
        this.owner = repository.split("/")[0];
        this.dailyLimit = dailyLimit;
        this.background = background;
        this.clock = clock;
    }

    /** 스레드 하나, 밀리면 20건까지만 기다림 (에러가 쏟아져도 메모리가 늘지 않게) */
    private static Executor oneThread() {
        ThreadPoolExecutor pool = new ThreadPoolExecutor(1, 1, 30, TimeUnit.SECONDS, new ArrayBlockingQueue<>(20), r -> {
            Thread t = new Thread(r, "error-report");
            t.setDaemon(true);
            return t;
        });
        pool.allowCoreThreadTimeOut(true);
        return pool;
    }

    /** route는 실제 주소가 아니라 주소의 모양 (/api/visits/{id}) */
    public void report(Throwable error, String method, String route, String commit) {
        if (token.isBlank()) return;
        try {
            background.execute(() -> send(ErrorReport.of(error, method, route, commit, clock.instant())));
        } catch (RejectedExecutionException e) {
            log.warn("에러 신고가 밀려서 건너뜀");
        }
    }

    private synchronized void send(ErrorReport report) {
        LocalDate today = LocalDate.now(clock);
        if (!today.equals(doneDay)) {
            doneDay = today;
            done.clear();
        }
        if (!done.add(report.fingerprint())) return; // 같은 에러는 하루 한 번
        try {
            Optional<JsonNode> open = errorIssues("state=open").stream().filter(i -> same(i, report)).findFirst();
            if (open.isPresent()) {
                int number = open.get().path("number").asInt();
                post(issuesUrl + "/" + number + "/comments", Map.of("body", "오늘(" + today + ") 같은 에러가 또 났어요."));
                log.info("에러 신고: 열린 이슈 #{}에 댓글 ({})", number, report.fingerprint());
                return;
            }
            List<JsonNode> todays = todaysErrorIssues(today);
            if (todays.stream().anyMatch(i -> same(i, report))) return; // 오늘 올렸고 벌써 닫힘 = 고침이 아직 배포되기 전
            if (todays.size() >= dailyLimit) {
                log.warn("오늘 에러 신고 {}건을 다 써서 올리지 않음: {}", dailyLimit, report.title());
                return;
            }
            JsonNode made = post(issuesUrl, Map.of("title", report.title(), "body", report.body()));
            log.info("에러 신고: 이슈 #{} ({})", made.path("number").asInt(), report.fingerprint());
        } catch (IOException | JacksonException e) { // Jackson 3: JSON 오류는 IOException이 아님
            done.remove(report.fingerprint()); // 올리지 못했으면 다음에 또 났을 때 다시 시도
            log.warn("에러 신고를 올리지 못함 ({}): {}", report.fingerprint(), e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static boolean same(JsonNode issue, ErrorReport report) {
        return issue.path("title").asString("").contains(report.fingerprint());
    }

    /** 오늘(오사카 날짜) 만든 에러 이슈. since는 '고쳐진 때' 기준이라 만든 때로 한 번 더 거름 */
    private List<JsonNode> todaysErrorIssues(LocalDate today) throws IOException, InterruptedException {
        Instant start = today.atStartOfDay(OSAKA).toInstant();
        return errorIssues("state=all&since=" + start).stream()
                .filter(i -> !Instant.parse(i.path("created_at").asString()).isBefore(start)).toList();
    }

    /** 저장소 주인이 만든 에러 이슈만. 공개 저장소라 남이 만든 이슈는 보지 않음 */
    private List<JsonNode> errorIssues(String query) throws IOException, InterruptedException {
        List<JsonNode> found = new ArrayList<>();
        for (JsonNode issue : call(request(issuesUrl + "?" + query + "&creator=" + owner + "&per_page=100").GET().build())) {
            if (!issue.has("pull_request") && issue.path("title").asString("").startsWith(ErrorReport.TITLE_PREFIX)) found.add(issue);
        }
        return found;
    }

    private JsonNode post(String url, Map<String, String> body) throws IOException, InterruptedException {
        return call(request(url).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofByteArray(json.writeValueAsBytes(body))).build());
    }

    private HttpRequest.Builder request(String url) {
        return HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(10))
                .header("Authorization", "Bearer " + token)
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28");
    }

    private JsonNode call(HttpRequest request) throws IOException, InterruptedException {
        HttpResponse<String> res = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() / 100 != 2) throw new IOException("GitHub 응답 " + res.statusCode());
        return json.readTree(res.body());
    }
}
