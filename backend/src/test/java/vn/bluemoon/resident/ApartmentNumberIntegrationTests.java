package vn.bluemoon.resident;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;
import static vn.bluemoon.resident.ApartmentTestSupport.send;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
    "spring.datasource.url=${APARTMENTS_TEST_DB_URL:jdbc:h2:mem:apartment_number;MODE=MySQL;DB_CLOSE_DELAY=-1}",
    "spring.datasource.username=${APARTMENTS_TEST_DB_USERNAME:sa}", "spring.datasource.password=${APARTMENTS_TEST_DB_PASSWORD:}",
    "spring.flyway.locations=classpath:db/migration,classpath:db/apartments",
    "bluemoon.apartments.data-enabled=true", "bluemoon.apartments.api-enabled=true"
})
@Import(ApartmentTestSupport.class)
class ApartmentNumberIntegrationTests {
    @LocalServerPort int port;
    private final JsonMapper json = JsonMapper.builder().build();

    @Test void numbersLimitsSearchAndPermissions() throws Exception {
        var created = send(port, "POST", "/api/apartments", "{\"apartmentNumber\":\" 601 \" ,\"floor\":6,\"area\":\"40.00\"}", "write");
        assertEquals(201, created.statusCode(), created.body());
        var item = json.readTree(created.body());
        assertEquals("601", item.get("apartmentNumber").asString());
        assertNotEquals("601", item.get("code").asString());
        var duplicate = send(port, "POST", "/api/apartments", "{\"apartmentNumber\":\"601\",\"floor\":6,\"area\":\"40\"}", "write");
        assertEquals(409, duplicate.statusCode());
        for (String body : new String[]{"{\"apartmentNumber\":\"X\",\"floor\":5,\"area\":\"40\"}", "{\"apartmentNumber\":\"X\",\"floor\":31,\"area\":\"40\"}", "{\"apartmentNumber\":\"X\",\"floor\":6,\"area\":\"39.99\"}", "{\"apartmentNumber\":\"X\",\"floor\":6,\"area\":\"350.01\"}"}) assertEquals(400, send(port, "POST", "/api/apartments", body, "write").statusCode());
        assertEquals(201, send(port, "POST", "/api/apartments", "{\"apartmentNumber\":\"3001\",\"floor\":30,\"area\":\"350\"}", "write").statusCode());
        var results = send(port, "GET", "/api/apartments?apartmentNumber=601&floor=6&minArea=40&maxArea=40&status=ACTIVE", null, "read");
        assertEquals(200, results.statusCode(), results.body());
        assertEquals(1, json.readTree(results.body()).get("totalElements").asInt());
        assertEquals(403, send(port, "GET", "/api/apartments?floor=6", null, "accountant").statusCode());
        assertEquals(400, send(port, "GET", "/api/apartments?minArea=200&maxArea=40", null, "read").statusCode());
    }
}
