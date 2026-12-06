package chronos.tech;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.cache.CacheManager;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.Bean;

@TestConfiguration
public class TestCacheConfiguration {
    @Bean
    CacheManager testCacheManager() {
        return new ConcurrentMapCacheManager("aulas", "aulas-detalhadas");
    }
}
