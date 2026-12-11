package ejemplo.talleres;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@EnableAsync
@SpringBootApplication
public class TalleresApplication {

    public static void main(String[] args) {
        SpringApplication.run(TalleresApplication.class, args);
    }
}
