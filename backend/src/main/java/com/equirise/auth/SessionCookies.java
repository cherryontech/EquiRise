package com.equirise.auth;

import com.equirise.auth.Dtos.TokenResponse;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/** All cookie handling in one place. */
@Component
public class SessionCookies {

    public static final String ACCESS = "eq_access";   // Supabase JWT, lives as long as the JWT
    public static final String REFRESH = "eq_refresh"; // renewed on every session check = idle timeout
    public static final String SEEN = "eq_seen";       // "signed in before" flag for this device
    public static final String PKCE = "eq_pkce";       // Google sign-in verifier, 10 minutes

    private final boolean secure;
    private final Duration seenTtl;
    private final Duration idleTtl;

    public SessionCookies(@Value("${app.cookie-secure}") boolean secure,
                          @Value("${app.signed-in-before-days}") long seenDays,
                          @Value("${app.idle-timeout-days}") long idleDays) {
        this.secure = secure;
        this.seenTtl = Duration.ofDays(seenDays);
        this.idleTtl = Duration.ofDays(idleDays);
    }

    public void write(HttpServletResponse res, TokenResponse t) {
        set(res, ACCESS, t.accessToken(), Duration.ofSeconds(t.expiresIn()));
        set(res, REFRESH, t.refreshToken(), idleTtl);
        set(res, SEEN, "1", seenTtl);
    }

    /** Ends the session but keeps SEEN, so the next visit shows "Welcome back". */
    public void clearSession(HttpServletResponse res) {
        clear(res, ACCESS);
        clear(res, REFRESH);
    }

    public void clear(HttpServletResponse res, String name) {
        set(res, name, "", Duration.ZERO);
    }

    public void set(HttpServletResponse res, String name, String value, Duration maxAge) {
        ResponseCookie cookie = ResponseCookie.from(name, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Lax") // Lax is required: the Google callback is a top-level redirect
                .path("/")
                .maxAge(maxAge)
                .build();
        res.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}