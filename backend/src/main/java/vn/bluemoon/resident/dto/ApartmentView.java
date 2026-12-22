package vn.bluemoon.resident.dto;

import java.util.List;
import vn.bluemoon.resident.entity.Apartment;

public record ApartmentView(String id, String code, String apartmentNumber, short floor, String area, String status, long version) {
    public static ApartmentView from(Apartment value, boolean occupied) {
        return new ApartmentView(value.getId().toString(),value.getCode(),value.getApartmentNumber(),value.getFloor(),
                value.getArea().toPlainString(),value.getStatus() == Apartment.Status.MAINTENANCE ? "MAINTENANCE" : occupied ? "OCCUPIED" : "AVAILABLE",value.getVersion());
    }
    public record Page(List<ApartmentView> items, int page, int size, long totalElements, int totalPages) {}
}
