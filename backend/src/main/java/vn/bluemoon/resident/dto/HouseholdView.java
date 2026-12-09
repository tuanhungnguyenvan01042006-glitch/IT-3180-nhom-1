package vn.bluemoon.resident.dto;

import java.time.LocalDate;
import java.util.List;
import vn.bluemoon.resident.entity.Household;

public record HouseholdView(String id, String code, String apartmentId, String headResidentId,
                            String status, LocalDate startedOn, LocalDate endedOn, String note, long version,
                            String apartmentCode, String headName) {
    public static HouseholdView from(Household value) {
        return new HouseholdView(value.getId().toString(), value.getCode(), value.getApartmentId().toString(),
                value.getHeadResidentId() == null ? null : value.getHeadResidentId().toString(),
                value.getStatus().name(), value.getStartedOn(), value.getEndedOn(), value.getNote(), value.getVersion(), null, null);
    }

    public static HouseholdView searchRow(Object[] row) {
        Household value = (Household) row[0];
        return new HouseholdView(value.getId().toString(), value.getCode(), value.getApartmentId().toString(),
                value.getHeadResidentId() == null ? null : value.getHeadResidentId().toString(),
                value.getStatus().name(), value.getStartedOn(), value.getEndedOn(), value.getNote(), value.getVersion(),
                (String) row[1], (String) row[2]);
    }

    public record Page(List<HouseholdView> items, int page, int size, long totalElements, int totalPages) {}
}
