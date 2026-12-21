package com.dreamoria.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
public class SingleUserAuthFilter extends OncePerRequestFilter {
    private final DreamoriaBridgeTokenService bridgeTokens;

    public SingleUserAuthFilter(DreamoriaBridgeTokenService bridgeTokens) { this.bridgeTokens = bridgeTokens; }
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) return true;
        String path = request.getRequestURI();
        return path.equals("/login.html")
                || path.startsWith("/api/auth/")
                || path.equals("/api/health")
                || path.equals("/api/manga/top")
                || path.equals("/api/manga/search")
                || path.equals("/favicon.ico");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String path = request.getRequestURI();
        if (path.startsWith("/api/pillu-bridge/")) {
            String header = request.getHeader("Authorization");
            String token = header != null && header.startsWith("Bearer ") ? header.substring(7).trim() : "";
            if (bridgeTokens.isValid(token)) { chain.doFilter(request, response); return; }
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json");
            response.getWriter().write("{\"error\":\"BRIDGE_TOKEN_REQUIRED\"}");
            return;
        }
        HttpSession session = request.getSession(false);
        boolean authenticated = session != null && Boolean.TRUE.equals(session.getAttribute("dreamoriaOwner"));
        if (authenticated) {
            chain.doFilter(request, response);
            return;
        }
        if (path.startsWith("/api/")) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json");
            response.getWriter().write("{\"error\":\"LOGIN_REQUIRED\"}");
            return;
        }
        response.sendRedirect("/login.html");
    }
}
