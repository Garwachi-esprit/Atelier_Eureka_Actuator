package esprit.canditature;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "eureka.client.enabled=false") // no Eureka server needed for tests
class CanditatureApplicationTests {

	@Test
	void contextLoads() {
	}

}
