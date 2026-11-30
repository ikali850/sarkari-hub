package com.sarkarihub.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Limits POST requests per IP per minute on public forms and on the login. In-memory; use a gateway limiter when running several servers. */
@Component
public class RateLimitFilter extends OncePerRequestFilter {
    private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();
    private final AppProperties props;

    public RateLimitFilter(AppProperties props) { this.props = props; }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest r) {
        String uri = r.getRequestURI();
        if (!"POST".equals(r.getMethod())) return true;
        return uri.startsWith("/admin") && !uri.equals("/admin/login");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        long now = System.currentTimeMillis();
        String key = req.getRemoteAddr() + "|" + (req.getRequestURI().startsWith("/admin") ? "login" : "public");
        Deque<Long> q = hits.computeIfAbsent(key, k -> new ArrayDeque<>());
        boolean blocked;
        synchronized (q) {
            while (!q.isEmpty() && now - q.peekFirst() > 60_000) q.pollFirst();
            blocked = q.size() >= props.getSecurity().getRateLimitPerMinute();
            if (!blocked) q.addLast(now);
        }
        if (hits.size() > 5000) hits.entrySet().removeIf(e -> e.getValue().isEmpty());
        if (blocked) { res.sendError(429, "Too many requests"); return; }
        chain.doFilter(req, res);
    }
}
