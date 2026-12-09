package vn.bluemoon.resident.repository;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import jakarta.persistence.LockModeType;
import vn.bluemoon.resident.entity.Resident;

public interface ResidentRepository extends JpaRepository<Resident, Long> {
    @Query("select r.householdId from Resident r where r.id = :id")
    Optional<Long> findHouseholdIdById(long id);
    @Query("select r.id from Resident r where r.householdId in :householdIds order by r.id")
    java.util.List<Long> findIdsByHouseholdIds(java.util.Collection<Long> householdIds);
    long countByHouseholdId(long householdId);
    boolean existsByIdentityNumber(String identityNumber);
    boolean existsByIdentityNumberAndIdNot(String identityNumber, long id);
    boolean existsByHouseholdIdAndStatus(long householdId, Resident.Status status);
    boolean existsByHouseholdIdAndRelationshipAndIdNot(
            long householdId, Resident.Relationship relationship, long id);
    Page<Resident> findAllByHouseholdId(long householdId, Pageable pageable);
    Page<Resident> findAllByHouseholdIdAndStatus(long householdId, Resident.Status status, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Resident r where r.id = :id")
    Optional<Resident> findLockedById(long id);
}
