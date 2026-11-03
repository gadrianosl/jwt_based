package com.example.jwtbased;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;

@Service
public class TokenService {
    private final JwtEncoder encoder;
    private final String issuer;
    private final String audience;
    private final Duration ttl;

    public TokenService(JwtEncoder encoder, @Value("${app.jwt.issuer}") String issuer,
                        @Value("${app.jwt.audience}") String audience,
                        @Value("${app.jwt.ttl}") Duration ttl) {
        if (ttl.isNegative() || ttl.isZero()) throw new IllegalArgumentException("TTL deve ser positivo");
        this.encoder = encoder; this.issuer = issuer; this.audience = audience; this.ttl = ttl;
    }

    public TokenResponse issue(Authentication authentication) {
        var now = Instant.now();
        var scope = authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority)
            .collect(Collectors.joining(" "));
        var claims = JwtClaimsSet.builder().issuer(issuer).subject(authentication.getName())
            .audience(List.of(audience)).issuedAt(now).expiresAt(now.plus(ttl))
            .claim("scope", scope).build();
        var header = JwsHeader.with(SignatureAlgorithm.RS256).build();
        String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new TokenResponse(token, "Bearer", ttl.toSeconds());
    }

    public record TokenResponse(String access_token, String token_type, long expires_in) {}
}
