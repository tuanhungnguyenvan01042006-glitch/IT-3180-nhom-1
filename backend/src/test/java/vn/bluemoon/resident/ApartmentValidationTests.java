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
            cases.add(Map.of("code",code,"floor",1,"area","10"));
        for (Object floor : List.of(0,-1,101,1.2,"1"))
            cases.add(Map.of("code","A01","floor",floor,"area","10"));
        for (Object area : List.of("0","-1","1.001","100000000","1e2","NaN","","01.2",10.5))
            cases.add(Map.of("code","A01","floor",1,"area",area));
        cases.add(Map.of("code","A01","area","10"));
        cases.add(Map.of("code","A01","floor",1));
        cases.add(Map.of("code","A01","floor",1,"area","10","actorId",1));
        return cases.stream();
    }
    @ParameterizedTest @MethodSource("invalidInputs")
    void rejectsInvalidFields(Map<String,Object> input) { assertThrows(ApartmentException.class,() -> ApartmentRequests.Create.from(input)); }
    @Test void exactBoundariesAndNormalization() {
        var minimum = ApartmentRequests.Create.from(Map.of("code"," a-01 ","floor",1,"area","0.01"));
        assertEquals("A-01",minimum.code()); assertEquals(new BigDecimal("0.01"),minimum.area());
        var maximum = ApartmentRequests.Create.from(Map.of("code","A".repeat(32),"floor",100,"area","99999999.99"));
        assertEquals(new BigDecimal("99999999.99"),maximum.area());
    }
    @Test void immutableCodeAndVersionCannotBeBypassed() {
        assertThrows(ApartmentException.class,() -> ApartmentRequests.Update.from(Map.of("code","OTHER","floor",1,"area","10","version",0)));
        for (Object version : List.of(-1,"0",0.1,9007199254740992L))
            assertThrows(ApartmentException.class,() -> ApartmentRequests.Update.from(Map.of("floor",1,"area","10","version",version)));
        assertThrows(ApartmentException.class,() -> new ApartmentRequests.Update((short)1,new BigDecimal("1.001"),0));
    }
}
