package com.example.jwtbased;

import java.net.URI;
import java.net.http.*;
import java.time.Instant;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AuthenticationTests {
    @Value("${local.server.port}") int port;
    @Autowired JwtEncoder encoder;
    private final HttpClient client = HttpClient.newHttpClient();

    HttpResponse<String> get(String path, String token) throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
        if (token != null) builder.header("Authorization", "Bearer " + token);
        return client.send(builder.GET().build(), HttpResponse.BodyHandlers.ofString());
    }
    HttpResponse<String> login(String user, String password) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/auth/login"))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString("{\"username\":\"" + user + "\",\"password\":\"" + password + "\"}"))
            .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }
    String token(String user, String password) throws Exception {
        var response = login(user, password);
        assertEquals(200, response.statusCode());
        assertTrue(response.headers().allValues("set-cookie").isEmpty());
        assertEquals("no-store", response.headers().firstValue("cache-control").orElseThrow());
        var matcher = Pattern.compile("\"access_token\":\"([^\"]+)\"").matcher(response.body());
        assertTrue(matcher.find()); return matcher.group(1);
    }
    String signed(String issuer, String audience, Instant expiration) {
        var claims = JwtClaimsSet.builder().issuer(issuer).subject("aluno").audience(List.of(audience))
            .issuedAt(Instant.now().minusSeconds(600)).expiresAt(expiration).claim("scope", "read").build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(SignatureAlgorithm.RS256).build(), claims)).getTokenValue();
    }
    @Test void anonymousAndInvalidTokenAreRejected() throws Exception {
        assertEquals(401, get("/api/me", null).statusCode());
        assertEquals(401, get("/api/me", "invalido").statusCode());
    }
    @Test void wrongCredentialsAndInvalidInput() throws Exception {
        assertEquals(401, login("aluno", "errada").statusCode());
        assertEquals(401, login("inexistente", "errada").statusCode());
        assertEquals(400, login("", "").statusCode());
    }
    @Test void studentCanReadButCannotAdminister() throws Exception {
        var token = token("aluno", "aluno123");
        var response = get("/api/me", token);
        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("aluno"));
        assertTrue(response.headers().allValues("set-cookie").isEmpty());
        assertEquals(403, get("/api/admin", token).statusCode());
    }
    @Test void administratorCanAccessAdminRoute() throws Exception {
        assertEquals(200, get("/api/admin", token("admin", "admin123")).statusCode());
    }
    @Test void modifiedPayloadIsRejected() throws Exception {
        var parts = token("aluno", "aluno123").split("\\.");
        var payload = new String(java.util.Base64.getUrlDecoder().decode(parts[1]), java.nio.charset.StandardCharsets.UTF_8);
        parts[1] = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(
            payload.replace("aluno", "invasor").getBytes(java.nio.charset.StandardCharsets.UTF_8));
        assertEquals(401, get("/api/me", String.join(".", parts)).statusCode());
    }
    @Test void expiredTokenIsRejected() throws Exception {
        assertEquals(401, get("/api/me", signed("http://localhost:8081", "jwt-based-api", Instant.now().minusSeconds(120))).statusCode());
    }
    @Test void wrongIssuerIsRejected() throws Exception {
        assertEquals(401, get("/api/me", signed("https://outro-emissor.example", "jwt-based-api", Instant.now().plusSeconds(300))).statusCode());
    }
    @Test void wrongAudienceIsRejected() throws Exception {
        assertEquals(401, get("/api/me", signed("http://localhost:8081", "outra-api", Instant.now().plusSeconds(300))).statusCode());
    }
}
