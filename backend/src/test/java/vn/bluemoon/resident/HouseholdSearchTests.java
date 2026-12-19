package vn.bluemoon.resident;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.json.JsonMapper;
import vn.bluemoon.resident.entity.*;
import vn.bluemoon.resident.repository.*;
import static org.junit.jupiter.api.Assertions.*;
import static vn.bluemoon.resident.ApartmentTestSupport.send;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("apartments")
@TestPropertySource(properties = {
    "spring.datasource.url=${APARTMENTS_TEST_DB_URL:jdbc:h2:mem:apartments;MODE=MySQL;DB_CLOSE_DELAY=-1}",
    "spring.datasource.username=${APARTMENTS_TEST_DB_USERNAME:sa}",
    "spring.datasource.password=${APARTMENTS_TEST_DB_PASSWORD:}"
})
@Import(ApartmentTestSupport.class)
class HouseholdSearchTests {
    @LocalServerPort int port;
    @Autowired ApartmentRepository apartments;
    @Autowired HouseholdRepository households;
    @Autowired ResidentRepository residents;
    final JsonMapper json = JsonMapper.builder().build();

    @Test void filtersCombineWithCorrectCountsLiteralWildcardsAndStablePages() throws Exception {
        String prefix = "SEARCH-" + System.nanoTime();
        for (int i = 0; i < 3; i++) {
            var a = apartments.saveAndFlush(new Apartment(prefix + i, prefix + i, (short) 6, new BigDecimal("75.50")));
            var h = households.saveAndFlush(new Household(prefix + i, a.getId(), null));
            var r = residents.saveAndFlush(new Resident(h.getId(), "Nguyễn Văn Ánh", LocalDate.of(1990, 1, 1),
                    Resident.Gender.OTHER, null, Resident.Relationship.OTHER));
            assertEquals(200, send(port, "POST", "/api/households/" + h.getId() + "/activate",
                    "{\"headResidentId\":\"" + r.getId() + "\",\"startedOn\":\"2026-01-01\",\"version\":0}", "write").statusCode());
        }
        String base = "/api/households?code=" + prefix;
        for (String filter : new String[]{"", "&headName=" + URLEncoder.encode("Nguyễn", StandardCharsets.UTF_8),
                "&apartmentCode=" + prefix, "&status=ACTIVE"}) {
            var response = send(port, "GET", base + filter + "&size=2&page=1&sort=code,asc", null, "write");
            assertEquals(200, response.statusCode(), response.body());
            var page = json.readTree(response.body());
            assertEquals(3, page.get("totalElements").asInt());
            assertEquals(2, page.get("totalPages").asInt());
            assertEquals(1, page.get("items").size());
            assertEquals(prefix + "2", page.get("items").get(0).get("code").asString());
            assertEquals("Nguyễn Văn Ánh", page.get("items").get(0).get("headName").asString());
            assertFalse(response.body().contains("identityNumber"));
        }
        for (String filter : new String[]{"&headName=Nobody", "&status=DRAFT", "&headName=%25", "&apartmentCode=_"}) {
            assertEquals(0, json.readTree(send(port, "GET", base + filter, null, "write").body()).get("totalElements").asInt());
        }
        if (System.getenv("APARTMENTS_TEST_DB_URL") != null) {
            assertEquals(3, json.readTree(send(port, "GET", base + "&headName=nguyen%20van%20anh", null, "write").body()).get("totalElements").asInt());
        }
        for (String sort : List.of("headName,desc", "apartmentCode,desc")) {
            var sorted = send(port, "GET", base + "&sort=" + sort, null, "write");
            assertEquals(200, sorted.statusCode(), sorted.body());
            assertEquals(3, json.readTree(sorted.body()).get("totalElements").asInt());
        }

        String injection = URLEncoder.encode("%' OR 1=1 --", StandardCharsets.UTF_8);
        for (String field : List.of("code", "headName", "apartmentCode")) {
            var response = send(port, "GET", "/api/households?" + field + "=" + injection, null, "write");
            assertEquals(200, response.statusCode(), field + ": " + response.body());
            assertEquals(0, json.readTree(response.body()).get("totalElements").asInt(), field);
        }
    }

    @Test void rejectsInvalidAndRepeatedFiltersAndUnauthorizedQueries() throws Exception {
        for (String query : new String[]{"page=-1", "size=0", "size=101", "sort=note,asc", "page=x", "status=BAD", "code=A&code=B", "actorId=1", "headName=" + "a".repeat(121)})
            assertEquals(400, send(port, "GET", "/api/households?" + query, null, "write").statusCode(), query);
        assertEquals(403, send(port, "GET", "/api/households?headName=private", null, "viewer").statusCode());
        assertEquals(401, send(port, "GET", "/api/households?headName=private", null, null).statusCode());
    }
}
