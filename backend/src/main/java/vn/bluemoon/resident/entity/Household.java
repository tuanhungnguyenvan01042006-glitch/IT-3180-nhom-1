package vn.bluemoon.resident.entity;

import java.time.Instant;
import java.time.LocalDate;
import jakarta.persistence.*;

@Entity
@Table(name = "households")
public class Household {
    public enum Status { DRAFT, ACTIVE, INACTIVE }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 32, unique = true, updatable = false)
    private String code;
    @Column(name = "apartment_id", nullable = false)
    private Long apartmentId;
    @Column(name = "head_resident_id")
    private Long headResidentId;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 16)
    private Status status;
    @Column(name = "started_on")
    private LocalDate startedOn;
    @Column(name = "ended_on")
    private LocalDate endedOn;
    @Column(length = 500)
    private String note;
    @Version
    private long version;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Household() {}

    public Household(String code, long apartmentId, String note) {
        this.code = code;
        this.apartmentId = apartmentId;
        this.note = note;
        this.status = Status.DRAFT;
    }

    @PrePersist
    void created() {
        createdAt = Instant.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    void updated() {
        updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public Long getApartmentId() { return apartmentId; }
    public Long getHeadResidentId() { return headResidentId; }
    public Status getStatus() { return status; }
    public LocalDate getStartedOn() { return startedOn; }
    public LocalDate getEndedOn() { return endedOn; }
    public String getNote() { return note; }
    public long getVersion() { return version; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void updateDraft(long apartmentId, String note) {
        this.apartmentId = apartmentId;
        this.note = note;
    }

    public void deactivateDraft() {
        status = Status.INACTIVE;
    }

    public void close(LocalDate endedOn) {
        this.endedOn = endedOn;
        this.status = Status.INACTIVE;
    }

    public void changeHead(long headResidentId) { this.headResidentId = headResidentId; touchMembership(); }
    public void touchMembership() { this.updatedAt = Instant.now(); }

    public void activate(long headResidentId, LocalDate startedOn) {
        this.headResidentId = headResidentId;
        this.startedOn = startedOn;
        this.endedOn = null;
        this.status = Status.ACTIVE;
    }
}
