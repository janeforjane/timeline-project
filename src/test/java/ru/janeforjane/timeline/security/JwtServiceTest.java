package ru.janeforjane.timeline.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    private static final String SECRET = "test-secret-key-1234567890-0123456789-abcdef";

    private JwtService service() {
        return new JwtService(new JwtProperties(SECRET, Duration.ofHours(1)));
    }

    @Test
    void should_generate_and_parse_token_when_user_id_provided() {
        JwtService service = service();

        String token = service.generateToken(42L);

        assertEquals(42L, service.parseUserId(token));
    }

    @Test
    void should_sign_with_hs256_algorithm() {
        JwtService service = service();

        String token = service.generateToken(42L);

        String header = decodeHeader(token);
        assertTrue(
                header.contains("\"alg\":\"HS256\""),
                "Ожидался заголовок с alg=HS256, был: " + header);
    }

    private String decodeHeader(String token) {
        String encodedHeader = token.substring(0, token.indexOf('.'));
        return new String(Base64.getUrlDecoder().decode(encodedHeader), StandardCharsets.UTF_8);
    }
}
