package com.equirise.auth;

import static com.equirise.auth.SessionCookies.*;

import com.equirise.auth.Dtos.*;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final SupabaseAuthClient supabase;
    private final SessionCookies cookies;

    public AuthController(SupabaseAuthClient supabase, SessionCookies cookies) {
        this.supabase = supabase;
        this.cookies = cookies;
    }

    @PostMapping("/login")
    public UserDto login(@Valid @RequestBody LoginRequest req, HttpServletResponse res) {
        TokenResponse t = supabase.signIn(req.email().trim().toLowerCase(), req.password());
        cookies.write(res, t);
        return t.user();
    }

    @GetMapping("/session")
    public SessionResponse session(
            @CookieValue(name = ACCESS, required = false) String access,
            @CookieValue(name = REFRESH, required = false) String refresh,
            @CookieValue(name = SEEN, required = false) String seen,
            HttpServletResponse res) {

        if (access != null) {
            var user = supabase.getUser(access);
            if (user.isPresent()) return new SessionResponse("SIGNED_IN", user.get());
        }
        if (refresh != null) {
            var renewed = supabase.refresh(refresh);
            if (renewed.isPresent()) {
                cookies.write(res, renewed.get());
                return new SessionResponse("SIGNED_IN", renewed.get().user());
            }
            cookies.clearSession(res);
        }
        return new SessionResponse(seen != null ? "EXPIRED" : "NEW", null);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@CookieValue(name = ACCESS, required = false) String access,
                       HttpServletResponse res) {
        if (access != null) supabase.signOut(access);
        cookies.clearSession(res);
    }

    @PostMapping("/forgot-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void forgotPassword(@Valid @RequestBody ForgotPasswordRequest req) {
        supabase.recover(req.email().trim().toLowerCase());
    }
}