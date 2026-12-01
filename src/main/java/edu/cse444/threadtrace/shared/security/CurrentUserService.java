package edu.cse444.threadtrace.shared.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
public class CurrentUserService {

    public AudienceRole resolveAudienceRole() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return AudienceRole.PUBLIC;
        }
        Set<String> authorities = auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toSet());

        if (authorities.contains("ROLE_ADMIN")) return AudienceRole.ADMIN;
        if (authorities.contains("ROLE_AUDITOR")) return AudienceRole.AUDITOR;
        if (authorities.contains("ROLE_FACTORY")) return AudienceRole.FACTORY;
        if (authorities.contains("ROLE_BRAND")) return AudienceRole.BRAND;
        return AudienceRole.PUBLIC;
    }

    public Optional<UUID> currentBrandId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof Jwt jwt) {
            String brandId = jwt.getClaimAsString("brandId");
            if (brandId != null && !brandId.isBlank()) {
                return Optional.of(UUID.fromString(brandId));
            }
        }
        return Optional.empty();
    }

    public String currentUsername() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null ? auth.getName() : "anonymous";
    }
}
