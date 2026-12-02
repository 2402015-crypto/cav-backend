package mx.hotel.backend_cav.config;

import java.io.IOException;
import java.io.InputStream;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;

@Configuration
@Profile("prod")
class ProductionSslConfiguration {

    @Bean
    InitializingBean validateProductionKeystore(
            @Value("${server.ssl.enabled:true}") boolean sslEnabled,
            @Value("${server.ssl.key-store}") String location,
            @Value("${server.ssl.key-store-password}") String password,
            @Value("${server.ssl.key-store-type:PKCS12}") String type,
            @Value("${server.ssl.key-alias}") String alias,
            ResourceLoader resourceLoader) {
        return () -> validateKeystore(sslEnabled, location, password, type, alias, resourceLoader);
    }

    static void validateKeystore(boolean sslEnabled, String location, String password,
            String type, String alias, ResourceLoader resourceLoader) {
        if (!sslEnabled) {
            throw new IllegalStateException("TLS debe permanecer habilitado en el perfil prod");
        }
        if (isBlank(location) || isBlank(password) || isBlank(type) || isBlank(alias)) {
            throw new IllegalStateException("Falta la configuracion requerida del keystore TLS");
        }

        Resource resource = resourceLoader.getResource(location);
        if (!resource.exists()) {
            throw new IllegalStateException("No existe el keystore TLS configurado");
        }

        try (InputStream input = resource.getInputStream()) {
            KeyStore keyStore = KeyStore.getInstance(type);
            keyStore.load(input, password.toCharArray());
            if (!keyStore.isKeyEntry(alias)) {
                throw new IllegalStateException("El alias TLS no contiene una clave privada");
            }
            if (!(keyStore.getCertificate(alias) instanceof X509Certificate certificate)) {
                throw new IllegalStateException("El alias TLS no contiene un certificado X.509");
            }
            Certificate[] chain = keyStore.getCertificateChain(alias);
            if (chain == null || chain.length == 0) {
                throw new IllegalStateException("El certificado TLS no tiene cadena asociada");
            }
            if (!(keyStore.getKey(alias, password.toCharArray()) instanceof PrivateKey)) {
                throw new IllegalStateException("El alias TLS no contiene una clave privada");
            }
            certificate.checkValidity();
        } catch (IOException | GeneralSecurityException exception) {
            throw new IllegalStateException("No se pudo validar el keystore TLS configurado", exception);
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
