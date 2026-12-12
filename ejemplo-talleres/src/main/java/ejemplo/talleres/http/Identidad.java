package ejemplo.talleres.http;

import java.util.Base64;
import java.util.UUID;

import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;

/**
 * ADR 0015. Quién hace el pedido: el sujeto de un token JWT firmado con la clave del ambiente y todavía vigente. El
 * cliente no puede declararlo de otra forma. El token se verifica aquí y no sigue viaje: ni el concepto Web ni el
 * registro del motor lo ven.
 */
@Component
class Identidad {

    /** El resultado de leer la cabecera Authorization. */
    sealed interface Resultado {
        record Anonimo() implements Resultado {}
        record Titular(UUID sujeto) implements Resultado {}
        record Invalida() implements Resultado {}
    }

    private static final String PORTADOR = "Bearer ";
    private static final int BITS_MINIMOS = 256;

    private final JwtDecoder decodificador;

    Identidad(@Value("${talleres.identidad.clave-hmac}") String claveEnBase64) {
        byte[] clave = Base64.getDecoder().decode(claveEnBase64);
        if (clave.length * 8 < BITS_MINIMOS) {
            // Falla cerrada: sin una clave suficiente la aplicación no arranca.
            throw new IllegalStateException("talleres.identidad.clave-hmac debe tener al menos 256 bits");
        }
        this.decodificador = NimbusJwtDecoder.withSecretKey(new SecretKeySpec(clave, "HmacSHA256"))
                .macAlgorithm(MacAlgorithm.HS256)
                .build();   // valida firma, algoritmo y vigencia (exp, nbf)
    }

    Resultado de(String autorizacion) {
        if (autorizacion == null) {
            return new Resultado.Anonimo();
        }
        if (!autorizacion.startsWith(PORTADOR)) {
            return new Resultado.Invalida();
        }
        try {
            String sujeto = decodificador.decode(autorizacion.substring(PORTADOR.length())).getSubject();
            return sujeto == null ? new Resultado.Invalida() : new Resultado.Titular(UUID.fromString(sujeto));
        } catch (JwtException | IllegalArgumentException e) {
            return new Resultado.Invalida();
        }
    }
}
