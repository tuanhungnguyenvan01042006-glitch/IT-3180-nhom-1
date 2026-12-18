package vn.bluemoon.resident.dto;

import java.time.*;
import java.util.List;
import tools.jackson.databind.JsonNode;

public record ChangeView(String id, String operationId, String residentId, String residentName, String type, LocalDate effectiveOn,
        String fromHouseholdId, String toHouseholdId, String recordedBy, String actorDisplayName, Instant recordedAt,
        String reason, JsonNode before, JsonNode after) {
    public record Page(List<ChangeView> items, int page, int size, long totalElements, int totalPages) {}
    public record Operation(String operationId, List<String> affectedResidentIds, String sourceHouseholdId, String targetHouseholdId) {}
}
