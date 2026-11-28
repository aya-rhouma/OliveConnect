package isims.oliveconnect;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class OliveConnectApplication {

    public static void main(String[] args) {
        SpringApplication.run(OliveConnectApplication.class, args);
    }

}
