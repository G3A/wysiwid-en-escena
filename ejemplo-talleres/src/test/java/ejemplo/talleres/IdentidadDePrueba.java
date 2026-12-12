package ejemplo.talleres;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.UUID;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;

/**
 * ADR 0015 y control 8.33. La identidad de las pruebas: una clave de firma que se genera al correr la suite (nunca está
 * en el repositorio) y tokens firmados con ella para personas sintéticas.
 */
@TestConfiguration(proxyBeanMethods = false)
public class IdentidadDePrueba {

    /** Clave HMAC de 256 bits, nueva en cada corrida. */
    public static final byte[] CLAVE = aleatoria();

    /** La persona a la que el arranque le otorga «administrar-permisos». */
    public static final UUID ADMINISTRADOR = UUID.randomUUID();

    @Bean
    DynamicPropertyRegistrar propiedadesDeIdentidadDePrueba() {
        return registro -> {
            registro.add("talleres.identidad.clave-hmac", () -> Base64.getEncoder().encodeToString(CLAVE));
            registro.add("talleres.identidad.administrador-inicial", ADMINISTRADOR::toString);
        };
    }

    /** Un token vigente por una hora para {@code persona}. */
    public static String token(UUID persona) {
        return firmar(persona, Instant.now().plus(Duration.ofHours(1)), CLAVE);
    }

    /** Un token que ya venció. */
    public static String tokenVencido(UUID persona) {
        return firmar(persona, Instant.now().minus(Duration.ofHours(1)), CLAVE);
    }

    /** Un token bien formado, pero firmado con otra clave: como si lo hubiera fabricado un tercero. */
    public static String tokenFalsificado(UUID persona) {
        return firmar(persona, Instant.now().plus(Duration.ofHours(1)), aleatoria());
    }

    private static String firmar(UUID persona, Instant vence, byte[] clave) {
        var reclamos = new JWTClaimsSet.Builder()
                .subject(persona.toString())
                .issueTime(Date.from(Instant.now().minus(Duration.ofHours(2))))
                .expirationTime(Date.from(vence))
                .build();
        var jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), reclamos);
        try {
            jwt.sign(new MACSigner(clave));
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
        return jwt.serialize();
    }

    private static byte[] aleatoria() {
        byte[] b = new byte[32];
        new SecureRandom().nextBytes(b);
        return b;
    }
}
