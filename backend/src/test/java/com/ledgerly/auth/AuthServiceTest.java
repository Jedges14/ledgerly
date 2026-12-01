package com.ledgerly.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ledgerly.auth.dto.AuthResponse;
import com.ledgerly.auth.dto.LoginRequest;
import com.ledgerly.auth.dto.RegisterRequest;
import com.ledgerly.common.ConflictException;
import com.ledgerly.user.User;
import com.ledgerly.user.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

class AuthServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-29T20:00:00Z");

    private UserRepository users;
    private JwtService jwtService;
    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4); // low cost keeps tests fast
    private AuthService service;
    private GoogleTokenVerifier google;

    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        jwtService = mock(JwtService.class);
        when(jwtService.issue(any())).thenReturn(new JwtService.IssuedToken("token", NOW.plusSeconds(3600)));
        google = mock(GoogleTokenVerifier.class);
        service = new AuthService(users, encoder, jwtService, Clock.fixed(NOW, ZoneOffset.UTC), google);
    }

    private static User withId(User user, long id) {
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    @Test
    void registerNormalizesEmailAndStoresOnlyABcryptHash() {
        when(users.existsByEmail("owner@example.com")).thenReturn(false);
        when(users.saveAndFlush(any())).thenAnswer(inv -> withId(inv.getArgument(0), 7L));

        AuthResponse response = service.register(
                new RegisterRequest("  Owner@Example.COM ", "password123", " Acme "));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(users).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getEmail()).isEqualTo("owner@example.com");
        assertThat(saved.getValue().getBusinessName()).isEqualTo("Acme");
        assertThat(saved.getValue().getPasswordHash()).startsWith("$2").doesNotContain("password123");
        assertThat(encoder.matches("password123", saved.getValue().getPasswordHash())).isTrue();
        assertThat(response.accessToken()).isEqualTo("token");
        assertThat(response.user().id()).isEqualTo(7L);
    }

    @Test
    void registerRejectsDuplicateEmail() {
        when(users.existsByEmail("owner@example.com")).thenReturn(true);

        assertThatThrownBy(() -> service.register(new RegisterRequest("owner@example.com", "password123", "A")))
                .isInstanceOf(ConflictException.class);
        verify(users, never()).saveAndFlush(any());
    }

    @Test
    void loginSucceedsWithCorrectPassword() {
        User user = withId(new User("owner@example.com", encoder.encode("password123"), "A", NOW), 3L);
        when(users.findByEmail("owner@example.com")).thenReturn(Optional.of(user));

        AuthResponse response = service.login(new LoginRequest("OWNER@example.com", "password123"));

        assertThat(response.user().email()).isEqualTo("owner@example.com");
    }

    @Test
    void loginFailsWithWrongPassword() {
        User user = withId(new User("owner@example.com", encoder.encode("password123"), "A", NOW), 3L);
        when(users.findByEmail("owner@example.com")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> service.login(new LoginRequest("owner@example.com", "wrong-password")))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("Invalid email or password");
    }

    @Test
    void loginFailsWithUnknownEmailUsingTheSameMessage() {
        when(users.findByEmail(any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.login(new LoginRequest("nobody@example.com", "password123")))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("Invalid email or password");
    }

    @Test
    void googleSignInCreatesAPasswordlessAccountOnFirstUse() {
        when(google.verify("tok")).thenReturn(new GoogleIdentity("uid-1", "New.Person@Gmail.com", true, "New Person"));
        when(users.findByFirebaseUid("uid-1")).thenReturn(Optional.empty());
        when(users.findByEmail("new.person@gmail.com")).thenReturn(Optional.empty());
        when(users.saveAndFlush(any())).thenAnswer(inv -> withId(inv.getArgument(0), 9L));

        AuthResponse response = service.google("tok");

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(users).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getEmail()).isEqualTo("new.person@gmail.com");
        assertThat(saved.getValue().getPasswordHash()).isNull();
        assertThat(saved.getValue().getFirebaseUid()).isEqualTo("uid-1");
        assertThat(saved.getValue().getBusinessName()).isEqualTo("New Person");
        assertThat(response.user().id()).isEqualTo(9L);
    }

    @Test
    void googleSignInLinksAnExistingEmailAccount() {
        User existing = withId(new User("owner@example.com", encoder.encode("password123"), "A", NOW), 3L);
        when(google.verify("tok")).thenReturn(new GoogleIdentity("uid-2", "owner@example.com", true, null));
        when(users.findByFirebaseUid("uid-2")).thenReturn(Optional.empty());
        when(users.findByEmail("owner@example.com")).thenReturn(Optional.of(existing));
        when(users.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        service.google("tok");

        assertThat(existing.getFirebaseUid()).isEqualTo("uid-2");
        assertThat(existing.getPasswordHash()).isNotNull();
    }

    @Test
    void googleSignInRejectsUnverifiedEmails() {
        when(google.verify("tok")).thenReturn(new GoogleIdentity("uid-3", "x@example.com", false, null));

        assertThatThrownBy(() -> service.google("tok")).isInstanceOf(InvalidCredentialsException.class);
        verify(users, never()).saveAndFlush(any());
    }

    @Test
    void passwordLoginFailsForGoogleOnlyAccounts() {
        User googleOnly = withId(new User("g@example.com", null, "G", NOW), 4L);
        when(users.findByEmail("g@example.com")).thenReturn(Optional.of(googleOnly));

        assertThatThrownBy(() -> service.login(new LoginRequest("g@example.com", "anything123")))
                .isInstanceOf(InvalidCredentialsException.class);
    }
}
