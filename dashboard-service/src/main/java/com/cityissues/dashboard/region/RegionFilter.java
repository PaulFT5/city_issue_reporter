package com.cityissues.dashboard.region;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * For every /api request: waits the simulated network delay of this region, tags the response
 * with the region that served it (X-Served-By) and logs it, so the demo can prove which copy answered.
 */
@Component
class RegionFilter extends OncePerRequestFilter {
    private static final Logger log = LoggerFactory.getLogger(RegionFilter.class);

    private final RegionSettings settings;

    RegionFilter(RegionSettings settings) {
        this.settings = settings;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        int delay = settings.delayMs();
        if (delay > 0) {
            try {
                Thread.sleep(delay);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        response.setHeader("X-Served-By", settings.region());
        response.setHeader("Access-Control-Expose-Headers", "X-Served-By");
        log.info("[{}] served {} {} (+{} ms simulated distance)",
                settings.region(), request.getMethod(), request.getRequestURI(), delay);
        chain.doFilter(request, response);
    }
}
