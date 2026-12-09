package vn.bluemoon.resident.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import jakarta.persistence.LockModeType;
import vn.bluemoon.resident.entity.Household;

public interface HouseholdRepository extends JpaRepository<Household, Long> {
    boolean existsByCode(String code);
    boolean existsByApartmentIdAndStatusIn(long apartmentId, Collection<Household.Status> statuses);

    @Query("select h.apartmentId from Household h where h.id = :id")
    Optional<Long> findApartmentIdById(long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from Household h where h.apartmentId = :apartmentId and h.status = :status")
    List<Household> findLockedByApartmentIdAndStatus(long apartmentId, Household.Status status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from Household h where h.id = :id")
    Optional<Household> findLockedById(long id);
}
