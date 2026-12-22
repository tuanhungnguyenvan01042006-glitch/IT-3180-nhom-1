package vn.bluemoon.resident.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import vn.bluemoon.resident.entity.Apartment;

public interface ApartmentRepository extends JpaRepository<Apartment, Long> {
    long countByStatus(Apartment.Status status);
    @Query("select count(distinct a.id) from Apartment a, Household h where h.apartmentId = a.id and h.status = vn.bluemoon.resident.entity.Household.Status.ACTIVE")
    long countOccupied();
    boolean existsByCode(String code);
    boolean existsByApartmentNumber(String apartmentNumber);
    boolean existsByApartmentNumberAndIdNot(String apartmentNumber, long id);
    @Query("""
        select a from Apartment a where (:number is null or lower(a.apartmentNumber) like :number escape '!')
        and (:floor is null or a.floor = :floor) and (:minArea is null or a.area >= :minArea)
        and (:maxArea is null or a.area <= :maxArea)
        and (:status is null
            or (:status = 'MAINTENANCE' and a.status = vn.bluemoon.resident.entity.Apartment.Status.MAINTENANCE)
            or (:status = 'OCCUPIED' and a.status = vn.bluemoon.resident.entity.Apartment.Status.ACTIVE and exists
                (select h.id from Household h where h.apartmentId = a.id and h.status = vn.bluemoon.resident.entity.Household.Status.ACTIVE))
            or (:status = 'AVAILABLE' and a.status = vn.bluemoon.resident.entity.Apartment.Status.ACTIVE and not exists
                (select h.id from Household h where h.apartmentId = a.id and h.status = vn.bluemoon.resident.entity.Household.Status.ACTIVE)))
        """)
    org.springframework.data.domain.Page<Apartment> search(String number, Short floor, java.math.BigDecimal minArea,
            java.math.BigDecimal maxArea, String status, org.springframework.data.domain.Pageable pageable);
    @Query("select count(h) from Household h where h.apartmentId = :id and h.status = vn.bluemoon.resident.entity.Household.Status.ACTIVE")
    long activeHouseholds(long id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Apartment a where a.id = :id")
    Optional<Apartment> findLockedById(long id);
}
