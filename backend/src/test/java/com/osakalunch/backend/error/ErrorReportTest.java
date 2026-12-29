package com.osakalunch.backend.error;

import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class ErrorReportTest {

    static final Instant WHEN = Instant.parse("2026-12-29T06:10:00Z");

    static ErrorReport report(Throwable error) {
        return ErrorReport.of(error, "POST", "/api/visits/{id}/arrive", "abc1234", WHEN);
    }

    /** 자리가 다른 두 에러 */
    static RuntimeException here(String message) {
        return new IllegalStateException(message);
    }

    static RuntimeException there(String message) {
        return new IllegalStateException(message);
    }

    @Test
    void 에러_메시지는_어디에도_담지_않음() {
        String secret = "user 11111111-1111-1111-1111-111111111111 at 34.6937,135.5023 key=sk-123";
        ErrorReport r = report(new RuntimeException(secret, new SQLException(secret, "23505")));
        assertThat(r.title() + r.body())
                .doesNotContain("11111111", "34.6937", "sk-123")
                .contains("java.lang.RuntimeException", "java.sql.SQLException", "SQLState 23505");
    }

    @Test
    void 조사에_필요한_것이_담김() {
        ErrorReport r = report(here("x"));
        assertThat(r.title()).startsWith("[에러] IllegalStateException · ErrorReportTest.here · ").endsWith(r.fingerprint());
        assertThat(r.body()).contains("2026-12-29 15:10 (일본 시간)", "POST /api/visits/{id}/arrive", "abc1234", "ErrorReportTest.here(ErrorReportTest.java:");
    }

    @Test
    void 같은_자리면_메시지가_달라도_같은_지문_다른_자리면_다른_지문() {
        assertThat(report(here("a")).fingerprint()).isEqualTo(report(here("b")).fingerprint()).hasSize(10);
        assertThat(report(here("a")).fingerprint()).isNotEqualTo(report(there("a")).fingerprint());
    }

    @Test
    void 원인이_서로를_가리켜도_끝남() {
        RuntimeException a = new RuntimeException("a");
        a.initCause(new RuntimeException("b", a));
        assertThat(report(a).body()).contains("1. `java.lang.RuntimeException`\n2. `java.lang.RuntimeException`\n\n");
    }
}
