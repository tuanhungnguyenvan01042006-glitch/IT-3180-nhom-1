package vn.bluemoon.resident.entity;

import java.time.*;
import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity @Immutable @Table(name = "resident_changes")
public class ResidentChange {
    public enum Type { ADD, MOVE_IN, MOVE_OUT, TRANSFER, HEAD_CHANGE, SPLIT }
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "resident_id", nullable = false) private Long residentId;
    @Enumerated(EnumType.STRING) @Column(name = "change_type", nullable = false, length = 24) private Type type;
    @Column(name = "effective_on", nullable = false) private LocalDate effectiveOn;
    @Column(name = "from_household_id") private Long fromHouseholdId;
    @Column(name = "to_household_id") private Long toHouseholdId;
    @Column(name = "recorded_by", nullable = false) private Long recordedBy;
    @Column(name = "recorded_at", nullable = false) private Instant recordedAt;
    @Column(nullable = false, length = 500) private String reason;
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "before_state", columnDefinition = "json") private String beforeState;
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "after_state", nullable = false, columnDefinition = "json") private String afterState;
    @Column(name = "operation_id", nullable = false, length = 36, columnDefinition = "char(36)") private String operationId;
    @Column(name = "command_key", length = 36, columnDefinition = "char(36)") private String commandKey;
    @Column(name = "request_hash", nullable = false, length = 64, columnDefinition = "char(64)") private String requestHash;
    protected ResidentChange() {}
    public ResidentChange(long residentId, Type type, LocalDate effectiveOn, Long fromHouseholdId, Long toHouseholdId,
            long actor, Instant recordedAt, String reason, String beforeState, String afterState, String operationId, boolean first, String requestHash) {
        this.residentId = residentId; this.type = type; this.effectiveOn = effectiveOn; this.fromHouseholdId = fromHouseholdId;
        this.toHouseholdId = toHouseholdId; this.recordedBy = actor; this.recordedAt = recordedAt; this.reason = reason;
        this.beforeState = beforeState; this.afterState = afterState; this.operationId = operationId;
        this.commandKey = first ? operationId : null; this.requestHash = requestHash;
    }
    public Long getId() { return id; }
    public Long getResidentId() { return residentId; }
    public Type getType() { return type; }
    public LocalDate getEffectiveOn() { return effectiveOn; }
    public Long getFromHouseholdId() { return fromHouseholdId; }
    public Long getToHouseholdId() { return toHouseholdId; }
    public Long getRecordedBy() { return recordedBy; }
    public Instant getRecordedAt() { return recordedAt; }
    public String getReason() { return reason; }
    public String getBeforeState() { return beforeState; }
    public String getAfterState() { return afterState; }
    public String getOperationId() { return operationId; }
    public String getRequestHash() { return requestHash; }
}
