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
    @Query(value = """
        select h, a.apartmentNumber as apartmentCode, r.fullName as headName from Household h
        join Apartment a on a.id = h.apartmentId
        left join Resident r on r.id = h.headResidentId
        where (:code is null or lower(h.code) like :code escape '!')
          and (:headName is null or lower(r.fullName) like :headName escape '!')
          and (:apartmentCode is null or lower(a.apartmentNumber) like :apartmentCode escape '!')
          and (:status is null or h.status = :status)
        """, countQuery = """
        select count(h) from Household h join Apartment a on a.id = h.apartmentId
        left join Resident r on r.id = h.headResidentId
        where (:code is null or lower(h.code) like :code escape '!')
          and (:headName is null or lower(r.fullName) like :headName escape '!')
          and (:apartmentCode is null or lower(a.apartmentNumber) like :apartmentCode escape '!')
          and (:status is null or h.status = :status)
        """)
    org.springframework.data.domain.Page<Object[]> search(String code, String headName, String apartmentCode,
            Household.Status status, org.springframework.data.domain.Pageable pageable);
    boolean existsByCode(String code);
    @Query("select h.id, h.code, a.apartmentNumber from Household h join Apartment a on a.id = h.apartmentId where h.id in :ids")
    List<Object[]> findResidenceLabels(Collection<Long> ids);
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
