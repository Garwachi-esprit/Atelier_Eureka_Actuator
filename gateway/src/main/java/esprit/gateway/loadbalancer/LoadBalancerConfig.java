package esprit.gateway.loadbalancer;

import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClient;
import org.springframework.context.annotation.Configuration;

/**
 * Applique CandidatLoadBalancerConfig (Random) uniquement au service "candidat".
 * Les autres services (job, meeting, notification...) gardent l'algorithme par defaut.
 */
@Configuration
@LoadBalancerClient(name = "candidat", configuration = CandidatLoadBalancerConfig.class)
public class LoadBalancerConfig {
}
