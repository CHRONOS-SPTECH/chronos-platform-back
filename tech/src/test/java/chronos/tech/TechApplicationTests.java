package chronos.tech;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest
@Import(TestCacheConfiguration.class)
class TechApplicationTests {

	@Test
	void contextLoads() {
	}

}
