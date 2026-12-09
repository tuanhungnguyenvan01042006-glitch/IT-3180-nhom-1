package vn.bluemoon.resident.entity;

import java.time.Instant;
import java.time.LocalDate;
import jakarta.persistence.*;

@Entity
@Table(name = "residents")
public class Resident {
    public enum Gender { MALE, FEMALE, OTHER, UNSPECIFIED }
    public enum Relationship { HEAD, SPOUSE, CHILD, PARENT, SIBLING, GRANDPARENT, GRANDCHILD, OTHER }
    public enum Status { ACTIVE, INACTIVE }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "household_id", nullable = false)
    private Long householdId;
    @Column(name = "full_name", nullable = false, length = 120)
    private String fullName;
    @Column(name = "date_of_birth", nullable = false)
    private LocalDate dateOfBirth;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 16)
    private Gender gender;
    @Column(name = "identity_number", length = 12, unique = true)
    private String identityNumber;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 24)
    private Relationship relationship;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 16)
    private Status status;
    @Version
    private long version;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Resident() {}

    public Resident(long householdId, String fullName, LocalDate dateOfBirth, Gender gender,
                    String identityNumber, Relationship relationship) {
        this.householdId = householdId;
        this.fullName = fullName;
        this.dateOfBirth = dateOfBirth;
        this.gender = gender;
        this.identityNumber = identityNumber;
        this.relationship = relationship;
        this.status = Status.ACTIVE;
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
    public Long getHouseholdId() { return householdId; }
    public String getFullName() { return fullName; }
    public LocalDate getDateOfBirth() { return dateOfBirth; }
    public Gender getGender() { return gender; }
    public String getIdentityNumber() { return identityNumber; }
    public Relationship getRelationship() { return relationship; }
    public Status getStatus() { return status; }
    public long getVersion() { return version; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void updatePersonal(String fullName, LocalDate dateOfBirth, Gender gender,
                               String identityNumber, Relationship relationship) {
        this.fullName = fullName;
        this.dateOfBirth = dateOfBirth;
        this.gender = gender;
        this.identityNumber = identityNumber;
        if (relationship != null) this.relationship = relationship;
    }

    public void deactivate() {
        status = Status.INACTIVE;
    }

    public void markAsHead() {
        relationship = Relationship.HEAD;
    }

    public void moveTo(long householdId, Relationship relationship) {
        this.householdId = householdId; this.relationship = relationship; this.status = Status.ACTIVE;
    }
    public void changeRelationship(Relationship relationship) { this.relationship = relationship; }
}
