package ru.janeforjane.timeline.security;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    @Test
    void should_generate_and_parse_token_when_user_id_provided() {
        JwtService service =
                new JwtService(
                        new JwtProperties(
                                "test-secret-key-1234567890-0123456789-abcdef",
                                Duration.ofHours(1)));

        String token = service.generateToken(42L);

        assertEquals(42L, service.parseUserId(token));
    }
}
