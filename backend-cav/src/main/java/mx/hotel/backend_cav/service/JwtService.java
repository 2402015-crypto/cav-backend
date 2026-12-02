package mx.hotel.backend_cav.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Date;

import javax.crypto.SecretKey;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import mx.hotel.backend_cav.config.JwtProperties;
import mx.hotel.backend_cav.entity.Usuario;

@Service
public class JwtService {

    private final JwtProperties properties;
    private final SecretKey signingKey;

    public JwtService(JwtProperties properties) {
        this.properties = properties;
        if (properties.expirationMinutes() <= 0) {
            throw new IllegalStateException("JWT_EXPIRATION_MINUTES debe ser mayor que cero");
        }
        this.signingKey = createSigningKey(properties.secret());
    }

    public String generateToken(Usuario usuario) {
        Date issuedAt = new Date();
        Date expiration = new Date(issuedAt.getTime() + properties.expirationMinutes() * 60_000L);

        return Jwts.builder()
                .subject(usuario.getUsuario())
                .claim("id", usuario.getId())
                .claim("nombre", usuario.getNombreCompleto())
                .claim("rol", usuario.getRol().getNombre())
                .issuedAt(issuedAt)
                .expiration(expiration)
                .signWith(signingKey())
                .compact();
    }

    public String extractUsername(String token) {
        return parseClaims(token).getSubject();
    }

    public boolean isTokenValid(String token, UserDetails userDetails) {
        Claims claims = parseClaims(token);
        return claims.getSubject().equalsIgnoreCase(userDetails.getUsername())
                && claims.getExpiration().after(new Date());
    }

    private Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(signingKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    private SecretKey signingKey() {
        return signingKey;
    }

    private SecretKey createSigningKey(String secret) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("JWT_SECRET debe estar configurado");
        }

        // Se acepta Base64 cuando contiene al menos 32 bytes; las claves textuales conservan la derivacion anterior.
        try {
            byte[] decoded = Decoders.BASE64.decode(secret);
            if (decoded.length >= 32) {
                return Keys.hmacShaKeyFor(decoded);
            }
        } catch (RuntimeException exception) {
            // A non-Base64 secret is interpreted as UTF-8 below.
        }
        if (secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("JWT_SECRET debe contener al menos 32 bytes");
        }
        return Keys.hmacShaKeyFor(sha256(secret));
    }

    private byte[] sha256(String secret) {
        try {
            return MessageDigest.getInstance("SHA-256")
                    .digest(secret.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 no está disponible", exception);
        }
    }
}