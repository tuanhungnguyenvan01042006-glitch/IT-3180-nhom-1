package vn.bluemoon.resident;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import vn.bluemoon.resident.dto.ApartmentRequests;
import vn.bluemoon.resident.service.ApartmentException;
import static org.junit.jupiter.api.Assertions.*;

class ApartmentValidationTests {
    static Stream<Map<String,Object>> invalidInputs() {
        var cases = new ArrayList<Map<String,Object>>();
        for (String code : List.of(""," ","A_01","é01","A".repeat(33),"Ａ1"))
            cases.add(Map.of("apartmentNumber",code,"floor",6,"area","40"));
        for (Object floor : List.of(0,-1,5,31,1.2,"6"))
            cases.add(Map.of("apartmentNumber","A01","floor",floor,"area","40"));
        for (Object area : List.of("39.99","350.01","-1","40.001","100000000","1e2","NaN","","040",40.5))
            cases.add(Map.of("apartmentNumber","A01","floor",6,"area",area));
        cases.add(Map.of("apartmentNumber","A01","area","40"));
        cases.add(Map.of("apartmentNumber","A01","floor",6));
        cases.add(Map.of("apartmentNumber","A01","floor",6,"area","40","actorId",1));
        return cases.stream();
    }
    @ParameterizedTest @MethodSource("invalidInputs")
    void rejectsInvalidFields(Map<String,Object> input) { assertThrows(ApartmentException.class,() -> ApartmentRequests.Create.from(input)); }
    @Test void exactBoundariesAndNormalization() {
        var minimum = ApartmentRequests.Create.from(Map.of("apartmentNumber"," a-01 ","floor",6,"area","40"));
        assertEquals("A-01",minimum.apartmentNumber()); assertEquals(new BigDecimal("40.00"),minimum.area());
        var maximum = ApartmentRequests.Create.from(Map.of("apartmentNumber","A".repeat(32),"floor",30,"area","350"));
        assertEquals(new BigDecimal("350.00"),maximum.area());
    }
    @Test void immutableCodeAndVersionCannotBeBypassed() {
        assertThrows(ApartmentException.class,() -> ApartmentRequests.Update.from(Map.of("code","OTHER","apartmentNumber","A1","floor",6,"area","40","version",0)));
        for (Object version : List.of(-1,"0",0.1,9007199254740992L))
            assertThrows(ApartmentException.class,() -> ApartmentRequests.Update.from(Map.of("apartmentNumber","A1","floor",6,"area","40","version",version)));
        assertThrows(ApartmentException.class,() -> new ApartmentRequests.Update("A1",(short)6,new BigDecimal("40.001"),0));
    }
}
