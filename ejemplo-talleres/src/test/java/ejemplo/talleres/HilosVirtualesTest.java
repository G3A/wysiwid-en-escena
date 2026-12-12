package ejemplo.talleres;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import ejemplo.talleres.cupo.Cupos;
import ejemplo.talleres.motor.CompletacionRegistrada;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * ADR 0011. Todo el trabajo de la aplicación corre en hilos virtuales: las solicitudes HTTP (Tomcat real, no MockMvc)
 * y la evaluación asíncrona de las reglas. Y el código no crea hilos ni pools de plataforma.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({ PostgresDePrueba.class, HilosVirtualesTest.Sondas.class })
class HilosVirtualesTest {

    @LocalServerPort int puerto;
    @Autowired Cupos cupos;
    @Autowired ejemplo.talleres.motor.Motor motor;
    @Autowired Sondas.SondaDeRegla sondaDeRegla;

    @Test
    void lasSolicitudesHttpCorrenEnHilosVirtuales() throws Exception {
        try (HttpClient cliente = HttpClient.newHttpClient()) {
            HttpResponse<String> respuesta = cliente.send(
                    HttpRequest.newBuilder(URI.create("http://localhost:" + puerto + "/sonda/hilo")).build(),
                    HttpResponse.BodyHandlers.ofString());
            assertThat(respuesta.body()).isEqualTo("virtual");
        }
    }

    @Test
    void lasReglasAsincronasCorrenEnHilosVirtuales() throws Exception {
        motor.ejecutar(UUID.randomUUID(), "Cupo", "definir", java.util.Map.of("recurso", UUID.randomUUID(), "capacidad", 1));

        assertThat(sondaDeRegla.hilo().get(10, java.util.concurrent.TimeUnit.SECONDS)).isEqualTo("virtual");
    }

    @Test
    void elCodigoNoCreaHilosNiPoolsDePlataforma() throws IOException {
        Pattern prohibido = Pattern.compile(
                "new Thread\\(|Thread\\.ofPlatform|newFixedThreadPool|newCachedThreadPool|newScheduledThreadPool"
                        + "|newSingleThreadExecutor|newWorkStealingPool|ThreadPoolTaskExecutor|ForkJoinPool");
        List<String> hallazgos;
        try (Stream<Path> archivos = Files.walk(Path.of("src/main/java"))) {
            hallazgos = archivos.filter(p -> p.toString().endsWith(".java"))
                    .flatMap(p -> {
                        try {
                            return Files.readAllLines(p).stream()
                                    .filter(l -> prohibido.matcher(l).find())
                                    .map(l -> p.getFileName() + ": " + l.strip());
                        } catch (IOException e) {
                            throw new java.io.UncheckedIOException(e);
                        }
                    })
                    .toList();
        }
        assertThat(hallazgos).isEmpty();
    }

    /** Sondas solo de prueba: informan en qué tipo de hilo corren. */
    @TestConfiguration(proxyBeanMethods = false)
    static class Sondas {

        /** Se registra por escaneo de componentes (está en el paquete de la aplicación), solo en el classpath de prueba. */
        @RestController
        static class SondaHttp {
            @GetMapping("/sonda/hilo")
            String hilo() {
                return tipo();
            }
        }

        /** Queda envuelta en un proxy (la regla es asíncrona y transaccional): se lee por método, no por campo. */
        static class SondaDeRegla {
            private final CompletableFuture<String> hilo = new CompletableFuture<>();

            CompletableFuture<String> hilo() {
                return hilo;
            }

            @ApplicationModuleListener
            void cuando(CompletacionRegistrada e) {
                hilo.complete(tipo());
            }
        }

        @Bean SondaDeRegla sondaDeRegla() { return new SondaDeRegla(); }

        static String tipo() {
            return Thread.currentThread().isVirtual() ? "virtual" : "plataforma:" + Thread.currentThread().getName();
        }
    }
}
