package vn.bluemoon.resident.dto;

import java.time.LocalDate;
import java.util.List;
import vn.bluemoon.resident.entity.Household;

public record HouseholdView(String id, String code, String apartmentId, String headResidentId,
                            String status, LocalDate startedOn, LocalDate endedOn, String note, long version) {
    public static HouseholdView from(Household value) {
        return new HouseholdView(value.getId().toString(), value.getCode(), value.getApartmentId().toString(),
                value.getHeadResidentId() == null ? null : value.getHeadResidentId().toString(),
                value.getStatus().name(), value.getStartedOn(), value.getEndedOn(), value.getNote(), value.getVersion());
    }

    public record Page(List<HouseholdView> items, int page, int size, long totalElements, int totalPages) {}
}
