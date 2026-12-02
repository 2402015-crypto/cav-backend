package mx.hotel.backend_cav.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Base64;

import org.junit.jupiter.api.Test;

import mx.hotel.backend_cav.config.JwtProperties;

class JwtServiceTest {

    @Test
    void rejectsShortSigningSecretsAtStartup() {
        assertThrows(IllegalStateException.class,
                () -> new JwtService(new JwtProperties("short-secret", 480)));
    }

    @Test
    void acceptsBase64KeyWithAtLeastThirtyTwoBytes() {
        String secret = Base64.getEncoder().encodeToString(new byte[32]);

        assertDoesNotThrow(() -> new JwtService(new JwtProperties(secret, 480)));
    }
}
