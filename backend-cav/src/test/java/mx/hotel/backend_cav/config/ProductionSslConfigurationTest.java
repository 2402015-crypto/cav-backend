package mx.hotel.backend_cav.config;

import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.DefaultResourceLoader;

class ProductionSslConfigurationTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void rejectsMissingKeystoreBeforeApplicationStartup() {
        Path missingKeystore = temporaryDirectory.resolve("missing.p12");

        assertThrows(IllegalStateException.class, () -> ProductionSslConfiguration.validateKeystore(
                true, missingKeystore.toUri().toString(), "password", "PKCS12", "cav",
                new DefaultResourceLoader()));
    }

    @Test
    void rejectsDisabledTlsInProduction() {
        assertThrows(IllegalStateException.class, () -> ProductionSslConfiguration.validateKeystore(
                false, "file:/missing.p12", "password", "PKCS12", "cav",
                new DefaultResourceLoader()));
    }
}
