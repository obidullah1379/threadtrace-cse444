package edu.cse444.threadtrace.shared.security;

import edu.cse444.threadtrace.shared.config.ThreadTraceProperties;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class JwtService {

    private final JwtEncoder jwtEncoder;
    private final ThreadTraceProperties properties;

    public JwtService(JwtEncoder jwtEncoder, ThreadTraceProperties properties) {
        this.jwtEncoder = jwtEncoder;
        this.properties = properties;
    }

    public String generateToken(String username, List<String> roles, UUID brandId) {
        Instant now = Instant.now();
        long expirySeconds = properties.security().jwtExpirationSeconds();

        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(properties.security().jwtIssuer())
                .issuedAt(now)
                .expiresAt(now.plusSeconds(expirySeconds))
                .subject(username)
                .claim("roles", roles);

        if (brandId != null) {
            claims.claim("brandId", brandId.toString());
        }

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
    }

    public long getExpirationSeconds() {
        return properties.security().jwtExpirationSeconds();
    }
}
