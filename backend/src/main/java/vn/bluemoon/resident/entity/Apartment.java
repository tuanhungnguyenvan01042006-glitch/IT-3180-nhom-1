package vn.bluemoon.resident.entity;

import java.math.BigDecimal;
import java.time.Instant;
import jakarta.persistence.*;

@Entity
@Table(name = "apartments")
public class Apartment {
    public enum Status { ACTIVE, INACTIVE, MAINTENANCE }
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 32, unique = true, updatable = false)
    private String code;
    @Column(name = "apartment_number", length = 32, unique = true)
    private String apartmentNumber;
    @Column(nullable = false)
    private Short floor;
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal area;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 16)
    private Status status;
    @Version
    private long version;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
    protected Apartment() {}
    public Apartment(String code, String apartmentNumber, short floor, BigDecimal area) {
        this.code = code; this.apartmentNumber = apartmentNumber; this.floor = floor; this.area = area; this.status = Status.ACTIVE;
    }
    @PrePersist
    void created() { createdAt = Instant.now(); updatedAt = createdAt; }
    @PreUpdate
    void updated() { updatedAt = Instant.now(); }
    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getApartmentNumber() { return apartmentNumber; }
    public Short getFloor() { return floor; }
    public BigDecimal getArea() { return area; }
    public Status getStatus() { return status; }
    public long getVersion() { return version; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setMaintenance(boolean maintenance) { status = maintenance ? Status.MAINTENANCE : Status.ACTIVE; }
    public void update(String number, short floor, BigDecimal area) { this.apartmentNumber = number; this.floor = floor; this.area = area; }
}
