package com.ledgerly.auth;

import com.ledgerly.auth.dto.AuthResponse;
import com.ledgerly.auth.dto.LoginRequest;
import com.ledgerly.auth.dto.RegisterRequest;
import com.ledgerly.auth.dto.UserResponse;
import com.ledgerly.common.ConflictException;
import com.ledgerly.user.User;
import com.ledgerly.user.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final Clock clock;
    private final GoogleTokenVerifier google;
    /** Compared against when the email is unknown, so both login failure paths cost one BCrypt check. */
    private final String dummyHash;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder, JwtService jwtService, Clock clock,
                       GoogleTokenVerifier google) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.clock = clock;
        this.google = google;
        this.dummyHash = passwordEncoder.encode("ledgerly-timing-equalizer");
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        if (users.existsByEmail(email)) {
            throw new ConflictException("An account with this email already exists");
        }
        User user = new User(email, passwordEncoder.encode(request.password()),
                request.businessName().trim(), Instant.now(clock));
        try {
            user = users.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            // Two concurrent registrations with the same email: the unique constraint wins.
            throw new ConflictException("An account with this email already exists");
        }
        return toResponse(user);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String email = normalizeEmail(request.email());
        User user = users.findByEmail(email).orElse(null);
        // Google-only accounts have no password: still spend one BCrypt check, then fail.
        String hash = user != null && user.getPasswordHash() != null ? user.getPasswordHash() : dummyHash;
        boolean matches = passwordEncoder.matches(request.password(), hash);
        if (user == null || user.getPasswordHash() == null || !matches) {
            throw new InvalidCredentialsException();
        }
        return toResponse(user);
    }

    public boolean googleEnabled() {
        return google.enabled();
    }

    /**
     * Signs in with a verified Google identity: an existing linked account logs in; an existing account with
     * the same (Google-verified) email gets Google linked; otherwise a new password-less account is created.
     */
    @Transactional
    public AuthResponse google(String idToken) {
        GoogleIdentity identity = google.verify(idToken);
        if (identity.email() == null || !identity.emailVerified()) {
            throw new InvalidCredentialsException();
        }
        User user = users.findByFirebaseUid(identity.uid()).orElse(null);
        if (user == null) {
            String email = normalizeEmail(identity.email());
            user = users.findByEmail(email).orElse(null);
            if (user == null) {
                user = new User(email, null, businessName(identity), Instant.now(clock));
            } else if (user.getFirebaseUid() != null) {
                throw new ConflictException("This email is linked to a different Google account");
            }
            user.linkGoogle(identity.uid());
            user = users.saveAndFlush(user);
        }
        return toResponse(user);
    }

    private static String businessName(GoogleIdentity identity) {
        String name = identity.name() != null && !identity.name().isBlank()
                ? identity.name().trim() : identity.email().substring(0, identity.email().indexOf('@'));
        return name.length() > 120 ? name.substring(0, 120) : name;
    }

    @Transactional(readOnly = true)
    public UserResponse me(Long userId) {
        return users.findById(userId)
                .map(UserResponse::from)
                .orElseThrow(InvalidCredentialsException::new);
    }

    static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private AuthResponse toResponse(User user) {
        JwtService.IssuedToken token = jwtService.issue(user);
        return new AuthResponse(token.value(), "Bearer", token.expiresAt(), UserResponse.from(user));
    }
}
