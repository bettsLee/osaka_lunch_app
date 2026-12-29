package com.osakalunch.backend.error;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.SQLException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * GitHub 이슈에 올릴 에러 하나 (12/29, OL-109).
 * 저장소가 공개라서 에러 메시지 · 실제 주소 · 입력값은 담지 않음 (사용자 ID · 위치 · 키가 섞일 수 있음).
 * 코드에서 나온 것만 씀: 에러 종류, 지나간 코드의 자리, 주소의 모양(/api/visits/{id}), 배포 커밋.
 * 사용자가 보낸 글이 하나도 안 들어가서, 이슈를 읽는 AI에게 엉뚱한 지시가 섞여 들어갈 길도 없음
 */
record ErrorReport(String fingerprint, String title, String body) {

    /** 서버가 만든 이슈의 표시. 워크플로(error-fix.yml)가 이 제목으로 시작하는 이슈만 봄 */
    static final String TITLE_PREFIX = "[에러] ";

    private static final String OUR_CODE = "com.osakalunch.";
    private static final int MAX_OUR_FRAMES = 15;
    private static final int MAX_ROOT_FRAMES = 8;
    private static final int MAX_CAUSES = 8;
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.of("Asia/Tokyo"));

    static ErrorReport of(Throwable error, String method, String route, String commit, Instant when) {
        List<Throwable> causes = causes(error);
        Throwable root = causes.get(causes.size() - 1);
        List<StackTraceElement> ours = ourFrames(causes);
        String place = ours.isEmpty() ? "우리 코드 밖" : simpleName(ours.get(0).getClassName()) + "." + ours.get(0).getMethodName();
        // 줄 번호는 배포마다 밀려서 지문에 넣지 않음 → 고치기 전까지 같은 에러는 같은 지문
        String fingerprint = sha256(root.getClass().getName() + "|" + place + "|" + method + " " + route).substring(0, 10);
        String title = TITLE_PREFIX + root.getClass().getSimpleName() + " · " + place + " · " + fingerprint;

        StringBuilder body = new StringBuilder("""
                서버가 처리하지 못한 에러를 자동으로 올린 이슈예요. 이 이슈가 열리면 Claude Code가 원인을 조사합니다.
                공개 저장소라서 에러 메시지와 입력값은 적지 않았어요.

                - 지문: `%s`
                - 난 때: %s (일본 시간)
                - 요청: `%s %s`
                - 서버 버전: `%s`

                ### 에러 종류 (바깥 → 가장 안쪽 원인)
                """.formatted(fingerprint, WHEN.format(when), method, route, commit));
        for (int i = 0; i < causes.size(); i++) {
            Throwable cause = causes.get(i);
            body.append(i + 1).append(". `").append(cause.getClass().getName()).append('`');
            // SQLState는 정해진 코드라서 사용자 정보가 아님 (예: 23505 = 같은 값이 이미 있음)
            if (cause instanceof SQLException sql && sql.getSQLState() != null) body.append(" (SQLState ").append(sql.getSQLState()).append(')');
            body.append('\n');
        }
        body.append("\n### 우리 코드에서 지나간 자리\n").append(block(ours));
        body.append("\n### 가장 안쪽 원인이 난 자리\n").append(block(Arrays.stream(root.getStackTrace()).limit(MAX_ROOT_FRAMES).toList()));
        return new ErrorReport(fingerprint, title, body.toString());
    }

    /** 바깥 에러부터 가장 안쪽 원인까지. 원인이 서로를 가리켜도 한 번씩만 */
    private static List<Throwable> causes(Throwable error) {
        List<Throwable> out = new ArrayList<>();
        for (Throwable t = error; t != null && !out.contains(t) && out.size() < MAX_CAUSES; t = t.getCause()) out.add(t);
        return out;
    }

    /** 안쪽 원인에 가까운 자리부터. 스프링이 만든 대리 클래스($$)는 뺌 */
    private static List<StackTraceElement> ourFrames(List<Throwable> causes) {
        Set<StackTraceElement> out = new LinkedHashSet<>();
        for (int i = causes.size() - 1; i >= 0; i--) {
            for (StackTraceElement frame : causes.get(i).getStackTrace()) {
                if (frame.getClassName().startsWith(OUR_CODE) && !frame.getClassName().contains("$$")) out.add(frame);
            }
        }
        return out.stream().limit(MAX_OUR_FRAMES).toList();
    }

    private static String block(List<StackTraceElement> frames) {
        StringBuilder sb = new StringBuilder("```\n");
        if (frames.isEmpty()) sb.append("(없음)\n");
        frames.forEach(f -> sb.append(f).append('\n'));
        return sb.append("```\n").toString();
    }

    private static String simpleName(String className) {
        return className.substring(className.lastIndexOf('.') + 1);
    }

    private static String sha256(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e); // 모든 Java에 있음
        }
    }
}
