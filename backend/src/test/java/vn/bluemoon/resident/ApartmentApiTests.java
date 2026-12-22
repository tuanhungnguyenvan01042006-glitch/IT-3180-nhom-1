package vn.bluemoon.resident;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;
import static vn.bluemoon.resident.ApartmentTestSupport.send;
import java.util.concurrent.*;
import java.util.List;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
    "spring.datasource.url=${APARTMENTS_TEST_DB_URL:jdbc:h2:mem:apartments;MODE=MySQL;DB_CLOSE_DELAY=-1}",
    "spring.datasource.username=${APARTMENTS_TEST_DB_USERNAME:sa}",
    "spring.datasource.password=${APARTMENTS_TEST_DB_PASSWORD:}",
    "spring.flyway.locations=classpath:db/migration,classpath:db/apartments",
    "bluemoon.apartments.data-enabled=true", "bluemoon.apartments.api-enabled=true",
    "spring.jpa.properties.hibernate.jdbc.time_zone=UTC"
})
@Import(ApartmentTestSupport.class)
class ApartmentApiTests {
    @LocalServerPort int port;
    private final JsonMapper json = JsonMapper.builder().build();

    @Test void apartmentDetailsAreImmutableAndMaintenanceCanBeReopened() throws Exception {
        var create = send(port,"POST","/api/apartments","{\"apartmentNumber\":\" api-01 \",\"floor\":6,\"area\":\"75.50\"}","write");
        assertEquals(201,create.statusCode(),create.body());
        var value = json.readTree(create.body());
        String path = "/api/apartments/" + value.get("id").asString();
        assertEquals(path,create.headers().firstValue("location").orElseThrow());
        assertEquals("API-01",value.get("apartmentNumber").asString());
        assertEquals("75.50",value.get("area").asString());
        assertEquals(200,send(port,"GET",path,null,"read").statusCode());
        var update = send(port,"PUT",path,"{\"apartmentNumber\":\"API-01\",\"floor\":7,\"area\":\"80.25\",\"version\":0}","write");
        assertEquals(409,update.statusCode(),update.body());
        assertEquals(409,send(port,"PUT",path,"{\"apartmentNumber\":\"API-01\",\"floor\":8,\"area\":\"81\",\"version\":0}","write").statusCode());
        assertEquals(200,send(port,"POST",path+"/maintenance?expectedVersion=0",null,"write").statusCode());
        var after = send(port,"GET",path,null,"read");
        assertEquals("MAINTENANCE",json.readTree(after.body()).get("status").asString());
        assertEquals(200,send(port,"POST",path+"/reopen?expectedVersion=1",null,"write").statusCode());
        assertEquals("AVAILABLE",json.readTree(send(port,"GET",path,null,"read").body()).get("status").asString());
        assertEquals(409,send(port,"POST","/api/apartments","{\"apartmentNumber\":\"API-01\",\"floor\":6,\"area\":\"40\"}","write").statusCode());
    }
    @Test void permissionChecksPrecedeValidationAndLookup() throws Exception {
        assertEquals(401,send(port,"POST","/api/apartments","invalid json",null).statusCode());
        for (String mode : new String[]{"viewer"})
            assertEquals(403,send(port,"POST","/api/apartments","{}",mode).statusCode());
        for (String mode : new String[]{"locked", "pending"})
            assertEquals(401,send(port,"POST","/api/apartments","{}",mode).statusCode());
        assertEquals(401,send(port,"GET","/api/apartments/9223372036854775807",null,null).statusCode());
        assertEquals(401,send(port,"GET","/api/apartments",null,"locked").statusCode());
        assertEquals(404,send(port,"GET","/api/apartments/9223372036854775807",null,"read").statusCode());
    }
    @Test void summaryAndStatusFiltersUseAllApartments() throws Exception {
        var created = send(port,"POST","/api/apartments","{\"apartmentNumber\":\"API-REF\",\"floor\":6,\"area\":\"40\"}","write");
        long id = Long.parseLong(json.readTree(created.body()).get("id").asString());
        var before = json.readTree(send(port,"GET","/api/apartments/summary",null,"read").body());
        assertTrue(before.get("available").asLong() >= 1);
        assertEquals(200, send(port,"POST","/api/apartments/"+id+"/maintenance?expectedVersion=0",null,"write").statusCode());
        var after = json.readTree(send(port,"GET","/api/apartments/summary",null,"read").body());
        assertEquals(before.get("maintenance").asLong()+1,after.get("maintenance").asLong());
        assertEquals(before.get("available").asLong()-1,after.get("available").asLong());
        assertEquals(200,send(port,"GET","/api/apartments?status=MAINTENANCE",null,"read").statusCode());
    }
    @Test void listAndMalformedRequestsUseContract() throws Exception {
        var list = send(port,"GET","/api/apartments?page=0&size=1&sort=code,asc",null,"read");
        assertEquals(200,list.statusCode()); assertTrue(list.body().contains("totalElements"));
        assertEquals(400,send(port,"GET","/api/apartments?size=0",null,"read").statusCode());
        assertEquals(400,send(port,"GET","/api/apartments?sort=password,asc",null,"read").statusCode());
        assertEquals(400,send(port,"POST","/api/apartments","{}","write").statusCode());
    }
    @Test void invalidWritesDoNotChangePersistedData() throws Exception {
        var before = json.readTree(send(port,"GET","/api/apartments",null,"read").body()).get("totalElements").asLong();
        for (String body : List.of("{\"code\":\"BAD\",\"floor\":0,\"area\":\"1\"}",
                "{\"code\":\"BAD\",\"floor\":1,\"area\":\"1.001\"}",
                "{\"code\":\"BAD\",\"floor\":1,\"area\":1}",
                "{\"code\":\"BAD\",\"floor\":1,\"area\":\"1\",\"role\":\"ADMIN\"}")) {
            var response = send(port,"POST","/api/apartments",body,"write");
            assertEquals(400,response.statusCode(),response.body()); assertTrue(response.body().contains("fieldErrors"));
        }
        assertEquals(before,json.readTree(send(port,"GET","/api/apartments",null,"read").body()).get("totalElements").asLong());
        var created = send(port,"POST","/api/apartments","{\"apartmentNumber\":\"IMMUTABLE\",\"floor\":6,\"area\":\"40\"}","write");
        String path = "/api/apartments/" + json.readTree(created.body()).get("id").asString();
        assertEquals(400,send(port,"PUT",path,"{\"code\":\"FORGED\",\"apartmentNumber\":\"IMMUTABLE\",\"floor\":7,\"area\":\"41\",\"version\":0}","write").statusCode());
        assertEquals("IMMUTABLE",json.readTree(send(port,"GET",path,null,"read").body()).get("apartmentNumber").asString());
    }
    @Test void concurrentDuplicateCreatesCommitExactlyOnce() throws Exception {
        var gate = new CountDownLatch(1);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            Callable<Integer> action = () -> { gate.await(); return send(port,"POST","/api/apartments","{\"apartmentNumber\":\"race-01\",\"floor\":6,\"area\":\"40\"}","write").statusCode(); };
            var first = executor.submit(action); var second = executor.submit(action); gate.countDown();
            assertEquals(List.of(201,409),java.util.stream.Stream.of(first.get(20,TimeUnit.SECONDS),second.get(20,TimeUnit.SECONDS)).sorted().toList());
        }
    }
    @Test void concurrentUpdatesRejectStaleVersion() throws Exception {
        var created = send(port,"POST","/api/apartments","{\"apartmentNumber\":\"RACE-UPDATE\",\"floor\":6,\"area\":\"40\"}","write");
        String path = "/api/apartments/" + json.readTree(created.body()).get("id").asString();
        var gate = new CountDownLatch(1);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            Callable<Integer> action = () -> { gate.await(); return send(port,"PUT",path,"{\"apartmentNumber\":\"RACE-UPDATE\",\"floor\":7,\"area\":\"41\",\"version\":0}","write").statusCode(); };
            var first = executor.submit(action); var second = executor.submit(action); gate.countDown();
            assertEquals(List.of(409,409),java.util.stream.Stream.of(first.get(20,TimeUnit.SECONDS),second.get(20,TimeUnit.SECONDS)).sorted().toList());
        }
        assertEquals(0,json.readTree(send(port,"GET",path,null,"read").body()).get("version").asLong());
    }
}
