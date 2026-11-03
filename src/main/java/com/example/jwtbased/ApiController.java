package com.example.jwtbased;

import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class ApiController {
    @GetMapping("/me")
    public Map<String, Object> me(@AuthenticationPrincipal Jwt jwt) {
        return Map.of("username", jwt.getSubject(), "scope", jwt.getClaimAsString("scope"));
    }

    @GetMapping("/admin")
    public Map<String, String> admin() {
        return Map.of("message", "Acesso administrativo autorizado");
    }
}
