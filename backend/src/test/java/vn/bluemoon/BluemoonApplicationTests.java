package vn.bluemoon;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.TestPropertySource;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
	"spring.datasource.url=${TEST_DB_URL:jdbc:h2:mem:bluemoon;MODE=MySQL;DB_CLOSE_DELAY=-1}",
	"spring.datasource.username=${TEST_DB_USERNAME:sa}",
	"spring.datasource.password=${TEST_DB_PASSWORD:}"
})
class BluemoonApplicationTests {
	@LocalServerPort
	int port;

	@Test
	void contextLoads() {
	}

	@Test
	void apartmentApiIsNotRegisteredByDefault() throws Exception {
		var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/v3/api-docs")).build();
		var response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
		assertEquals(200, response.statusCode());
		assertTrue(!response.body().contains("\"/api/apartments\""));
	}

	@Test
	void openApiIsAvailable() throws Exception {
		var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/v3/api-docs")).build();
		var response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
		assertEquals(200, response.statusCode());
		assertTrue(response.body().contains("openapi"));
	}
}
