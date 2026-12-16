package ru.janeforjane.timeline.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import ru.janeforjane.timeline.security.JwtProperties;
import ru.janeforjane.timeline.security.JwtService;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityErrorPathIntegrationTest {

    @Autowired private MockMvc mockMvc;

    @Autowired private JwtService jwtService;

    @Autowired private JwtProperties jwtProperties;

    @Test
    void should_return_401_when_token_invalid() throws Exception {
        mockMvc.perform(get("/api/decisions").header("Authorization", "Bearer not.a.valid.token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void should_return_401_when_token_expired() throws Exception {
        mockMvc.perform(get("/api/decisions").header("Authorization", "Bearer " + expiredToken()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void should_return_401_when_token_missing() throws Exception {
        mockMvc.perform(get("/api/decisions")).andExpect(status().isUnauthorized());
    }

    @Test
    void should_return_404_when_decision_id_not_found() throws Exception {
        String token = jwtService.generateToken(1L);

        mockMvc.perform(get("/api/decisions/999999999").header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    private String expiredToken() {
        SecretKey key = Keys.hmacShaKeyFor(jwtProperties.secret().getBytes(StandardCharsets.UTF_8));
        Instant now = Instant.now();
        return Jwts.builder()
                .subject("1")
                .issuedAt(Date.from(now.minusSeconds(7200)))
                .expiration(Date.from(now.minusSeconds(3600)))
                .signWith(key)
                .compact();
    }
}
