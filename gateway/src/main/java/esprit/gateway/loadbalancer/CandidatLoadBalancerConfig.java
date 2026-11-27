package esprit.gateway.loadbalancer;

import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.loadbalancer.core.RandomLoadBalancer;
import org.springframework.cloud.loadbalancer.core.ReactorLoadBalancer;
import org.springframework.cloud.loadbalancer.core.ServiceInstanceListSupplier;
import org.springframework.cloud.loadbalancer.support.LoadBalancerClientFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;

/**
 * Partie 3 - Question 3 : algorithme Random pour le seul service "candidat".
 *
 * Volontairement SANS @Configuration : Spring Cloud LoadBalancer cree un petit contexte
 * par service. Cette classe n'est chargee que dans le contexte de "candidat" (voir
 * LoadBalancerConfig). Annotee @Configuration, elle serait scannee dans le contexte
 * principal et le bean s'appliquerait a tous les services.
 */
public class CandidatLoadBalancerConfig {

    @Bean
    public ReactorLoadBalancer<ServiceInstance> randomLoadBalancer(Environment environment,
                                                                   LoadBalancerClientFactory factory) {
        // name = "candidat" : nom du contexte LoadBalancer courant
        String name = environment.getProperty(LoadBalancerClientFactory.PROPERTY_NAME);
        return new RandomLoadBalancer(
                factory.getLazyProvider(name, ServiceInstanceListSupplier.class), name);
    }
}
