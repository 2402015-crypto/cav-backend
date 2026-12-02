package mx.hotel.backend_cav.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.cors.CorsConfiguration;

class CorsConfigTest {

    @Test
    void allowsOnlyConfiguredOrigins() {
        CorsConfiguration configuration = configurationFor("http://localhost:5173");

        assertEquals(List.of("http://localhost:5173"), configuration.getAllowedOrigins());
        assertNull(configuration.checkOrigin("https://untrusted.example"));
    }

    @Test
    void deniesCrossOriginRequestsWhenNoOriginsAreConfigured() {
        CorsConfiguration configuration = configurationFor("");

        assertEquals(List.of(), configuration.getAllowedOrigins());
        assertNull(configuration.checkOrigin("https://untrusted.example"));
    }

    @Test
    void rejectsWildcardOrigins() {
        assertThrows(IllegalArgumentException.class, () -> configurationFor("https://*.example.com"));
    }

    private CorsConfiguration configurationFor(String origins) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/status");
        return new CorsConfig().corsConfigurationSource(origins).getCorsConfiguration(request);
    }
}
