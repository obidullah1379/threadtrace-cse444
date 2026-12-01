package edu.cse444.threadtrace.shared.security;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Issues JWT Bearer tokens for demo/test personas (Admin, Factory, Brand A, Brand B, Auditor).
 * Supports per-brand tenant isolation verification (FR8, QA3).
 */
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentication", description = "JWT Bearer token issuance for ThreadTrace roles")
public class AuthController {

    public static final UUID BRAND_NORDIC_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    public static final UUID BRAND_VERDE_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

    private record DemoUser(String password, List<String> roles, UUID brandId) {}

    private static final Map<String, DemoUser> DEMO_USERS = Map.of(
            "admin", new DemoUser("admin123", List.of("ADMIN", "FACTORY", "AUDITOR"), null),
            "factory", new DemoUser("factory123", List.of("FACTORY"), null),
            "brand_nordic", new DemoUser("nordic123", List.of("BRAND"), BRAND_NORDIC_ID),
            "brand_verde", new DemoUser("verde123", List.of("BRAND"), BRAND_VERDE_ID),
            "auditor", new DemoUser("auditor123", List.of("AUDITOR"), null)
    );

    private final JwtService jwtService;

    public AuthController(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    public record TokenRequest(
            @NotBlank String username,
            @NotBlank String password
    ) {}

    public record TokenResponse(
            String accessToken,
            String tokenType,
            long expiresIn,
            String username,
            List<String> roles,
            UUID brandId
    ) {}

    @PostMapping("/token")
    @Operation(summary = "Authenticate and obtain a JWT Bearer token")
    public TokenResponse issueToken(@Valid @RequestBody TokenRequest request) {
        DemoUser user = DEMO_USERS.get(request.username());
        if (user == null || !user.password().equals(request.password())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid username or password");
        }
        String token = jwtService.generateToken(request.username(), user.roles(), user.brandId());
        return new TokenResponse(
                token,
                "Bearer",
                jwtService.getExpirationSeconds(),
                request.username(),
                user.roles(),
                user.brandId()
        );
    }
}
