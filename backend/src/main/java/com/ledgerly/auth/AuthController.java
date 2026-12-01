package com.ledgerly.auth;

import com.ledgerly.auth.dto.AuthResponse;
import com.ledgerly.auth.dto.GoogleSignInRequest;
import com.ledgerly.auth.dto.LoginRequest;
import com.ledgerly.auth.dto.RegisterRequest;
import com.ledgerly.auth.dto.UserResponse;
import com.ledgerly.common.OpenApiConfig;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Auth", description = "Registration, login and the current user")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create an account", description = "Creates a user and returns an access token.")
    @ApiResponse(responseCode = "201", description = "Account created")
    @ApiResponse(responseCode = "400", description = "Invalid input")
    @ApiResponse(responseCode = "409", description = "Email already registered")
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/login")
    @Operation(summary = "Log in", description = "Exchanges email and password for an access token.")
    @ApiResponse(responseCode = "200", description = "Logged in")
    @ApiResponse(responseCode = "401", description = "Invalid email or password")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/google")
    @Operation(summary = "Sign in with Google",
            description = "Exchanges a Firebase Auth ID token from a Google sign-in for a Ledgerly access token. "
                    + "Creates the account on first sign-in, or links Google to an account with the same verified "
                    + "email.")
    @ApiResponse(responseCode = "200", description = "Signed in")
    @ApiResponse(responseCode = "401", description = "Invalid or expired Google token")
    public AuthResponse google(@Valid @RequestBody GoogleSignInRequest request) {
        return authService.google(request.idToken());
    }

    @GetMapping("/providers")
    @Operation(summary = "Which sign-in methods are enabled on this server")
    public java.util.Map<String, Boolean> providers() {
        return java.util.Map.of("email", true, "google", authService.googleEnabled());
    }

    @GetMapping("/me")
    @Operation(summary = "Get the current user", security = @SecurityRequirement(name = OpenApiConfig.BEARER))
    @ApiResponse(responseCode = "200", description = "Current user")
    @ApiResponse(responseCode = "401", description = "Missing or invalid token")
    public UserResponse me(@AuthenticationPrincipal Jwt jwt) {
        return authService.me(CurrentUser.id(jwt));
    }
}
