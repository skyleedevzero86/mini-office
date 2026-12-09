package com.sleekydz86.contentmeta.global.security;

import com.sleekydz86.contentmeta.global.config.AppProperties;
import com.sleekydz86.contentmeta.operation.application.OperatorTokenService;
import com.sleekydz86.contentmeta.operation.presentation.OperatorTokenController;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class AdminTokenInterceptor implements HandlerInterceptor {

    public static final String HEADER = "X-Admin-Token";

    private final AppProperties properties;
    private final OperatorTokenService operatorTokens;

    public AdminTokenInterceptor(AppProperties properties, OperatorTokenService operatorTokens) {
        this.properties = properties;
        this.operatorTokens = operatorTokens;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws IOException {

        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String given = request.getHeader(HEADER);
        if (matches(properties.adminToken(), given)) {
            return true;
        }
        if (!request.getRequestURI().startsWith(OperatorTokenController.PATH) && operatorTokens.authenticate(given)) {
            return true;
        }
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"code\":\"C401\",\"message\":\"운영 API 토큰이 없거나 맞지 않습니다.\",\"detail\":null}");
        return false;
    }

    public static boolean matches(String expected, String given) {
        return expected != null && !expected.isBlank() && given != null
                && MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), given.getBytes(StandardCharsets.UTF_8));
    }
}
