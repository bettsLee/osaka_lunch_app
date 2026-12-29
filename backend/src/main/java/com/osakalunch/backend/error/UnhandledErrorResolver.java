package com.osakalunch.backend.error;

import com.osakalunch.backend.controller.HealthController;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.ModelAndView;

/**
 * 아무도 처리하지 못한 에러(500)만 신고 (12/29, OL-109).
 * 순서가 맨 뒤라서 400 · 404 · 409처럼 일부러 돌려준 응답은 앞에서 처리되고 여기까지 오지 않음.
 * 늘 null을 돌려줘서 사용자가 받는 응답은 그대로
 */
@Component
@Order(Ordered.LOWEST_PRECEDENCE)
class UnhandledErrorResolver implements HandlerExceptionResolver {

    private final ErrorReporter reporter;

    UnhandledErrorResolver(ErrorReporter reporter) {
        this.reporter = reporter;
    }

    @Override
    public ModelAndView resolveException(HttpServletRequest request, HttpServletResponse response, Object handler, Exception error) {
        if (isBug(error)) {
            Object route = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
            reporter.report(error, request.getMethod(), route == null ? "(모름)" : route.toString(), HealthController.COMMIT);
        }
        return null;
    }

    /** 로그인 · 권한은 보안 필터가 401 · 403으로 바꾸고, 사용자가 중간에 화면을 닫은 것은 고칠 일이 아님 */
    private static boolean isBug(Exception error) {
        return !(error instanceof AuthenticationException || error instanceof AccessDeniedException)
                && !error.getClass().getSimpleName().equals("ClientAbortException");
    }
}
