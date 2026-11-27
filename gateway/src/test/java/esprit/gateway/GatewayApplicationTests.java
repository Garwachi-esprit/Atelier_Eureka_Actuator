package esprit.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.route.RouteLocator;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = "eureka.client.enabled=false") // no Eureka server needed for tests
class GatewayApplicationTests {

    @Autowired
    private RouteLocator routeLocator;

    @Test
    void dynamicRoutesUseTheLoadBalancer() {
        var routes = routeLocator.getRoutes().collectList().block();
        assertThat(routes).extracting(r -> r.getId())
                .contains("CANDIDAT", "JOB", "CANDIDATURE", "MEETING", "NOTIFICATION");
        assertThat(routes).allSatisfy(r -> assertThat(r.getUri().getScheme()).isEqualTo("lb"));
    }
}
