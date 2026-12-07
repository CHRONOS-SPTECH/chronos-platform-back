package chronos.tech;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

@SpringBootApplication
@EnableCaching
public class TechApplication {

	public static void main(String[] args) {
		loadDotEnv();
		SpringApplication.run(TechApplication.class, args);
	}

	private static void loadDotEnv() {
		Path workingDirectory = Path.of(System.getProperty("user.dir")).toAbsolutePath();
		Path envFile = workingDirectory.resolve(".env");
		if (!Files.isRegularFile(envFile) && Files.isRegularFile(workingDirectory.resolve("../.env"))) {
			envFile = workingDirectory.resolve("../.env").normalize();
		}

		if (!Files.isRegularFile(envFile)) {
			return;
		}

		try {
			for (String line : Files.readAllLines(envFile, StandardCharsets.UTF_8)) {
				String entry = line.trim();
				if (entry.startsWith("#") || !entry.contains("=")) {
					continue;
				}

				String[] parts = entry.split("=", 2);
				String key = parts[0].trim();
				String value = parts[1].trim();

				if (key.isEmpty()) {
					continue;
				}
				if ((value.startsWith("\"") && value.endsWith("\""))
						|| (value.startsWith("'") && value.endsWith("'"))) {
					value = value.substring(1, value.length() - 1);
				}

				if (System.getenv(key) == null && System.getProperty(key) == null) {
					System.setProperty(key, value);
				}
			}
		} catch (Exception exception) {
			throw new IllegalStateException("Não foi possível carregar o arquivo .env: " + envFile, exception);
		}
	}

}
