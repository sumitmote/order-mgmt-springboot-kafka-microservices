package dev.sumitmote.auth.filter;

import java.io.IOException;
import java.util.Set;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingRequestWrapper;

/**
 * Logs every login and registration attempt with the username and the outcome.
 * Passwords are never read into the log line; only the username field is extracted.
 */
@Component
public class AuthAttemptLoggingFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(AuthAttemptLoggingFilter.class);
    private static final Set<String> TRACKED_PATHS = Set.of("/api/auth/login", "/api/auth/register");
    private static final int MAX_LOGGED_LENGTH = 50;

    private final ObjectMapper objectMapper;

    public AuthAttemptLoggingFilter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"POST".equalsIgnoreCase(request.getMethod()) || !TRACKED_PATHS.contains(request.getRequestURI());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        ContentCachingRequestWrapper wrapped = new ContentCachingRequestWrapper(request);
        String operation = request.getRequestURI().endsWith("/register") ? "register" : "login";
        try {
            chain.doFilter(wrapped, response);
        } finally {
            // The controller has read the body by now, so the cached copy holds the JSON.
            String username = extractUsername(wrapped.getContentAsByteArray());
            log.info("auth.{} username={} ip={} status={}",
                    operation, username, request.getRemoteAddr(), response.getStatus());
        }
    }

    private String extractUsername(byte[] body) {
        if (body == null || body.length == 0) {
            return "unknown";
        }
        try {
            JsonNode username = objectMapper.readTree(body).get("username");
            if (username == null || username.isNull()) {
                return "unknown";
            }
            String clean = username.asText().replaceAll("[\\r\\n\\t]", "_");
            return clean.length() > MAX_LOGGED_LENGTH ? clean.substring(0, MAX_LOGGED_LENGTH) : clean;
        } catch (IOException e) {
            return "unparseable-body";
        }
    }
}
