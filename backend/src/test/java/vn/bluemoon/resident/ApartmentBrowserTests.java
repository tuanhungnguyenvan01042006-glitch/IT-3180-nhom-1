package vn.bluemoon.resident;

import java.nio.file.Path;
import java.nio.file.Files;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "APARTMENTS_UI_DIST", matches = ".+")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
    "spring.datasource.url=${APARTMENTS_TEST_DB_URL:jdbc:h2:mem:apartments;MODE=MySQL;DB_CLOSE_DELAY=-1}",
    "spring.datasource.username=${APARTMENTS_TEST_DB_USERNAME:sa}",
    "spring.datasource.password=${APARTMENTS_TEST_DB_PASSWORD:}",
    "spring.flyway.locations=classpath:db/migration,classpath:db/sprint1-fixture,classpath:db/apartments",
    "bluemoon.apartments.data-enabled=true", "bluemoon.apartments.api-enabled=true",
    "spring.jpa.properties.hibernate.jdbc.time_zone=UTC"
})
@Import(ApartmentTestSupport.class)
class ApartmentBrowserTests {
    @LocalServerPort int port;
    @Test void browserCrudAgainstRealBackendAndDatabase() throws Exception {
        Path log = Path.of("target/us05-browser/browser.log");
        Files.createDirectories(log.getParent());
        var process = new ProcessBuilder("node", "../frontend/tests/browser-smoke.mjs", "http://127.0.0.1:"+port,
                System.getenv("APARTMENTS_UI_DIST"),Path.of("target/us05-browser").toAbsolutePath().toString())
                .redirectErrorStream(true).redirectOutput(log.toFile()).start();
        int reviewSeconds = Integer.parseInt(System.getenv().getOrDefault("APARTMENTS_MANUAL_REVIEW_SECONDS","0"));
        try { assertTrue(process.waitFor(90 + Math.min(600,Math.max(0,reviewSeconds)),TimeUnit.SECONDS),"Browser test timeout"); assertEquals(0,process.exitValue(),Files.readString(log)); }
        finally { if (process.isAlive()) process.destroyForcibly(); }
    }
}
