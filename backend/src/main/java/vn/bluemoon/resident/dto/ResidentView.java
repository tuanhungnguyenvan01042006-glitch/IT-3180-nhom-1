package vn.bluemoon.resident.dto;

import java.time.LocalDate;
import java.util.List;
import vn.bluemoon.resident.entity.Resident;

public record ResidentView(String id, String householdId, String fullName, LocalDate dateOfBirth,
                           String gender, String relationship, String status, long version, boolean hasIdentityNumber) {
    public static ResidentView from(Resident value) {
        return new ResidentView(value.getId().toString(), value.getHouseholdId().toString(),
                value.getFullName(), value.getDateOfBirth(), value.getGender().name(),
                value.getRelationship().name(), value.getStatus().name(), value.getVersion(), value.getIdentityNumber() != null && !value.getIdentityNumber().isBlank());
    }

    public record Page(List<ResidentView> items, int page, int size, long totalElements, int totalPages) {}
}
