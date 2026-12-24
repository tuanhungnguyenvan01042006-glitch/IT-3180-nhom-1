package vn.bluemoon.resident.dto;

import java.time.*;
import java.util.List;
import vn.bluemoon.resident.entity.ResidenceRecord;

public record ResidenceView(String id, String residentId, String residentName, String householdId, String householdCode, String apartmentNumber, String type,
        LocalDate startDate, LocalDate endDate, String status, String note, Instant cancelledAt, String cancelReason, long version) {
    public static ResidenceView from(ResidenceRecord r, LocalDate today, String residentName) {
        return from(r, today, residentName, null, null);
    }
    public static ResidenceView from(ResidenceRecord r, LocalDate today, String residentName, String householdCode, String apartmentNumber) {
        return new ResidenceView(r.getId().toString(), r.getResidentId() == null ? null : r.getResidentId().toString(), r.getGuestId() == null ? residentName : r.getGuestName(), r.getHouseholdId().toString(),
                householdCode, apartmentNumber, r.getType().name(), r.getStartDate(), r.getEndDate(), r.statusOn(today).name(), r.getNote(),
                r.getCancelledAt(), r.getCancelReason(), r.getVersion());
    }
    public record Page(List<ResidenceView> items, int page, int size, long totalElements, int totalPages) {}
}
