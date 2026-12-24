package vn.bluemoon.resident.entity;

import java.time.Instant;
import java.time.LocalDate;
import jakarta.persistence.*;

@Entity
@Table(name = "residence_records")
public class ResidenceRecord {
    public enum Type { TEMPORARY_STAY, TEMPORARY_ABSENCE }
    public enum Status { SCHEDULED, ACTIVE, ENDED, CANCELLED }
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "resident_id") private Long residentId;
    @Column(name = "guest_id") private Long guestId;
    @Column(name = "guest_name", length = 120) private String guestName;
    @Column(name = "guest_birth_date") private LocalDate guestBirthDate;
    @Column(name = "household_id", nullable = false) private Long householdId;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 24) private Type type;
    @Column(name = "start_date", nullable = false) private LocalDate startDate;
    @Column(name = "end_date") private LocalDate endDate;
    @Column(name = "cancelled_at") private Instant cancelledAt;
    @Column(name = "cancel_reason", length = 500) private String cancelReason;
    @Column(length = 500) private String note;
    @Version private long version;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    protected ResidenceRecord() {}
    public ResidenceRecord(long residentId, long householdId, Type type, LocalDate startDate, LocalDate endDate, String note) {
        this.residentId = residentId; this.householdId = householdId; this.type = type;
        this.startDate = startDate; this.endDate = endDate; this.note = note;
    }
    public static ResidenceRecord guest(long guestId, String name, LocalDate birthDate, long householdId, LocalDate startDate, LocalDate endDate, String note) {
        ResidenceRecord record = new ResidenceRecord();
        record.guestId = guestId; record.guestName = name; record.guestBirthDate = birthDate;
        record.householdId = householdId; record.type = Type.TEMPORARY_STAY;
        record.startDate = startDate; record.endDate = endDate; record.note = note;
        return record;
    }
    @PrePersist void created() { createdAt = Instant.now(); updatedAt = createdAt; }
    @PreUpdate void updated() { updatedAt = Instant.now(); }
    public Status statusOn(LocalDate today) {
        if (cancelledAt != null) return Status.CANCELLED;
        if (today.isBefore(startDate)) return Status.SCHEDULED;
        if (endDate != null && today.isAfter(endDate)) return Status.ENDED;
        return Status.ACTIVE;
    }
    public void end(LocalDate endDate) { this.endDate = endDate; }
    public void cancel(Instant now, String reason) { cancelledAt = now; cancelReason = reason; }
    public Long getId() { return id; }
    public Long getResidentId() { return residentId; }
    public Long getGuestId() { return guestId; }
    public String getGuestName() { return guestName; }
    public LocalDate getGuestBirthDate() { return guestBirthDate; }
    public Long getHouseholdId() { return householdId; }
    public Type getType() { return type; }
    public LocalDate getStartDate() { return startDate; }
    public LocalDate getEndDate() { return endDate; }
    public Instant getCancelledAt() { return cancelledAt; }
    public String getCancelReason() { return cancelReason; }
    public String getNote() { return note; }
    public long getVersion() { return version; }
}
