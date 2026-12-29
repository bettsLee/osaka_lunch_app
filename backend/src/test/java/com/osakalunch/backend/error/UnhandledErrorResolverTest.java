package com.osakalunch.backend.error;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(UnhandledErrorResolverTest.Broken.class)
class UnhandledErrorResolverTest {

    /** 테스트에만 있는 주소 */
    @RestController
    static class Broken {
        @GetMapping("/test-only/bug/{id}")
        String bug(@PathVariable String id) {
            throw new IllegalStateException(id);
        }

        @GetMapping("/test-only/not-found/{id}")
        String notFound(@PathVariable String id) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    @Autowired MockMvc mvc;
    @MockitoBean ErrorReporter reporter;

    @Test
    void 처리하지_못한_에러는_주소의_모양만_신고하고_응답은_그대로() {
        assertThatThrownBy(() -> mvc.perform(get("/test-only/bug/34.6937").with(jwt()))) // 서버에서는 500
                .hasRootCauseInstanceOf(IllegalStateException.class);
        verify(reporter).report(isA(IllegalStateException.class), eq("GET"), eq("/test-only/bug/{id}"), any());
    }

    @Test
    void 일부러_돌려준_404와_입력_오류_400은_신고하지_않음() throws Exception {
        mvc.perform(get("/test-only/not-found/1").with(jwt())).andExpect(status().isNotFound());
        mvc.perform(get("/no-such-address").with(jwt())).andExpect(status().isNotFound());
        mvc.perform(post("/api/opinions").with(jwt()).contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/visits/pending")).andExpect(status().isUnauthorized());
        verify(reporter, never()).report(any(), any(), any(), any());
    }
}
