package vn.bluemoon.resident.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import vn.bluemoon.resident.entity.Apartment;

public interface ApartmentRepository extends JpaRepository<Apartment, Long> {
    boolean existsByCode(String code);
    boolean existsByApartmentNumber(String apartmentNumber);
    boolean existsByApartmentNumberAndIdNot(String apartmentNumber, long id);
    @Query("""
        select a from Apartment a where (:number is null or lower(a.apartmentNumber) like :number escape '!')
        and (:floor is null or a.floor = :floor) and (:minArea is null or a.area >= :minArea)
        and (:maxArea is null or a.area <= :maxArea) and (:status is null or a.status = :status)
        """)
    org.springframework.data.domain.Page<Apartment> search(String number, Short floor, java.math.BigDecimal minArea,
            java.math.BigDecimal maxArea, Apartment.Status status, org.springframework.data.domain.Pageable pageable);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Apartment a where a.id = :id")
    Optional<Apartment> findLockedById(long id);
}
