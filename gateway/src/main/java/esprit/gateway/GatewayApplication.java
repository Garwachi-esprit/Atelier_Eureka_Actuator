package esprit.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * API Gateway: single entry point of the JobBoard microservices (port 8888).
 * Routes are declared in application.properties (Methode 2):
 *  - default profile : dynamic routes lb://service resolved through Eureka (Partie 3)
 *  - profile "static": fixed http://localhost:port routes, no Eureka needed  (Partie 2)
 */
@SpringBootApplication
@EnableDiscoveryClient
public class GatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
    }
}
