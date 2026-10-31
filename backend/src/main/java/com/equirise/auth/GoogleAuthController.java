package com.equirise.auth;

import static com.equirise.auth.SessionCookies.PKCE;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class GoogleAuthController {

    private static final SecureRandom RNG = new SecureRandom();

    private final SupabaseAuthClient supabase;
    private final SessionCookies cookies;
    private final String publicUrl;

    public GoogleAuthController(SupabaseAuthClient supabase, SessionCookies cookies,
                                @Value("${app.public-url}") String publicUrl) {
        this.supabase = supabase;
        this.cookies = cookies;
        this.publicUrl = publicUrl.replaceAll("/+$", "");
    }

    @GetMapping("/google")
    public void start(HttpServletResponse res) throws IOException {
        byte[] bytes = new byte[48];
        RNG.nextBytes(bytes);
        String verifier = b64(bytes);

        cookies.set(res, PKCE, verifier, Duration.ofMinutes(10));
        res.sendRedirect(supabase.googleAuthorizeUrl(publicUrl + "/api/auth/callback", challenge(verifier)));
    }

    @GetMapping("/callback")
    public void callback(@RequestParam(required = false) String code,
                         @CookieValue(name = PKCE, required = false) String verifier,
                         HttpServletResponse res) throws IOException {
        cookies.clear(res, PKCE); // one use only

        if (code == null || verifier == null) {
            res.sendRedirect(publicUrl + "/sign-in?error=google");
            return;
        }
        var tokens = supabase.exchangeCode(code, verifier);
        if (tokens.isEmpty()) {
            res.sendRedirect(publicUrl + "/sign-in?error=google");
            return;
        }
        cookies.write(res, tokens.get());
        res.sendRedirect(publicUrl + "/");
    }

    private static String challenge(String verifier) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII));
            return b64(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String b64(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}