package vn.bluemoon.resident.repository;

import java.time.LocalDate;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import vn.bluemoon.resident.entity.ResidenceRecord;

public interface ResidenceRecordRepository extends JpaRepository<ResidenceRecord, Long>, JpaSpecificationExecutor<ResidenceRecord> {
    @Query("select r.residentId from ResidenceRecord r where r.id = :id")
    Optional<Long> findResidentIdById(long id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from ResidenceRecord r where r.id = :id")
    Optional<ResidenceRecord> findLockedById(long id);
    @Query("""
        select count(r) from ResidenceRecord r where r.residentId = :residentId and r.cancelledAt is null
        and (:endDate is null or r.startDate <= :endDate) and (r.endDate is null or r.endDate >= :startDate)
        """)
    long countOverlapping(long residentId, LocalDate startDate, LocalDate endDate);
    @Query("""
        select count(r) from ResidenceRecord r where r.guestId = :guestId and r.cancelledAt is null
        and r.startDate <= :endDate and (r.endDate is null or r.endDate >= :startDate)
        """)
    long countGuestOverlapping(long guestId, LocalDate startDate, LocalDate endDate);
    @Query("select count(r) from ResidenceRecord r where r.residentId = :residentId and r.cancelledAt is null and (r.endDate is null or r.endDate >= :today)")
    long countUnfinished(long residentId, LocalDate today);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from ResidenceRecord r where r.residentId = :residentId and r.cancelledAt is null and (r.endDate is null or r.endDate >= :today) order by r.id")
    java.util.List<ResidenceRecord> findUnfinishedForUpdate(long residentId, LocalDate today);
}
