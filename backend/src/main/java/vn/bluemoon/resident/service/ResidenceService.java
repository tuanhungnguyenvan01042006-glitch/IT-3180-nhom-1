package vn.bluemoon.resident.service;

import java.time.*;
import java.util.*;
import jakarta.persistence.criteria.Predicate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.MultiValueMap;
import vn.bluemoon.resident.api.ApartmentAccess;
import vn.bluemoon.resident.dto.*;
import vn.bluemoon.resident.entity.*;
import vn.bluemoon.resident.repository.*;
import static vn.bluemoon.resident.dto.ResidentInput.*;

@Service
@ConditionalOnProperty(name = "bluemoon.apartments.api-enabled", havingValue = "true")
@Transactional(isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
public class ResidenceService {
    private final ResidenceRecordRepository records;
    private final ResidentRepository residents;
    private final HouseholdRepository households;
    private final ApartmentAccess access;
    private final Clock clock;
    private final JdbcTemplate jdbc;
    public ResidenceService(ResidenceRecordRepository records, ResidentRepository residents,
            HouseholdRepository households, ApartmentAccess access, Clock clock, JdbcTemplate jdbc) {
        this.records = records; this.residents = residents; this.households = households; this.access = access; this.clock = clock; this.jdbc = jdbc;
    }
    @Transactional(readOnly = true)
    public ResidenceView.Page list(MultiValueMap<String, String> input) {
        access.requireRead();
        query(input, Set.of("residentId", "householdId", "type", "status", "fromDate", "toDate", "page", "size", "sort"));
        var paging = page(input, Set.of("id", "startDate", "endDate"), "id,asc");
        Long residentId = input.containsKey("residentId") ? HouseholdRequests.id(input.getFirst("residentId"), "residentId") : null;
        Long householdId = input.containsKey("householdId") ? HouseholdRequests.id(input.getFirst("householdId"), "householdId") : null;
        var type = input.containsKey("type") ? enumeration(input.getFirst("type"), "type", ResidenceRecord.Type.class) : null;
        var status = input.containsKey("status") ? enumeration(input.getFirst("status"), "status", ResidenceRecord.Status.class) : null;
        LocalDate from = date(input.getFirst("fromDate"), "fromDate", false);
        LocalDate to = date(input.getFirst("toDate"), "toDate", false);
        if (from != null && to != null && to.isBefore(from)) throw ApartmentException.invalid("toDate", "Ngày cuối không được trước ngày đầu.");
        LocalDate today = LocalDate.now(clock);
        var result = records.findAll((root, q, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (residentId != null) predicates.add(cb.equal(root.get("residentId"), residentId));
            if (householdId != null) predicates.add(cb.equal(root.get("householdId"), householdId));
            if (type != null) predicates.add(cb.equal(root.get("type"), type));
            if (from != null) predicates.add(cb.or(cb.isNull(root.get("endDate")), cb.greaterThanOrEqualTo(root.get("endDate"), from)));
            if (to != null) predicates.add(cb.lessThanOrEqualTo(root.get("startDate"), to));
            if (status != null) {
                if (status == ResidenceRecord.Status.CANCELLED) predicates.add(cb.isNotNull(root.get("cancelledAt")));
                else {
                    predicates.add(cb.isNull(root.get("cancelledAt")));
                    switch (status) {
                        case SCHEDULED -> predicates.add(cb.greaterThan(root.get("startDate"), today));
                        case ENDED -> predicates.add(cb.lessThan(root.get("endDate"), today));
                        case ACTIVE -> {
                            predicates.add(cb.lessThanOrEqualTo(root.get("startDate"), today));
                            predicates.add(cb.or(cb.isNull(root.get("endDate")), cb.greaterThanOrEqualTo(root.get("endDate"), today)));
                        }
                        default -> { }
                    }
                }
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        }, paging);
        var names = residents.findAllById(result.stream().map(ResidenceRecord::getResidentId).filter(Objects::nonNull).collect(java.util.stream.Collectors.toSet()))
                .stream().collect(java.util.stream.Collectors.toMap(Resident::getId, Resident::getFullName));
        var householdIds = result.stream().map(ResidenceRecord::getHouseholdId).collect(java.util.stream.Collectors.toSet());
        Map<Long, Object[]> labels = new HashMap<>();
        if (!householdIds.isEmpty()) households.findResidenceLabels(householdIds).forEach(row -> labels.put((Long) row[0], row));
        return new ResidenceView.Page(result.stream().map(r -> {
            Object[] label = labels.get(r.getHouseholdId());
            return ResidenceView.from(r, today, names.get(r.getResidentId()), label == null ? null : (String) label[1], label == null ? null : (String) label[2]);
        }).toList(),
                result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }
    @Transactional(readOnly = true)
    public ResidenceView get(long id) {
        access.requireRead();
        return view(records.findById(id).orElseThrow(this::notFound));
    }
    public ResidenceView create(ResidenceRequests.Create input) {
        access.requireWrite();
        dates(input.startDate(), input.endDate());
        Resident resident = lockResident(input.residentId());
        if (resident.getStatus() != Resident.Status.ACTIVE || households.findById(resident.getHouseholdId()).orElseThrow(this::notFound).getStatus() != Household.Status.ACTIVE)
            throw conflict("INVALID_STATE", "Hồ sơ cư trú cần nhân khẩu và hộ đang hoạt động.");
        if (records.countOverlapping(resident.getId(), input.startDate(), input.endDate()) > 0)
            throw conflict("RESIDENCE_OVERLAP", "Khoảng ngày trùng hồ sơ chưa hủy của nhân khẩu này (tính cả hai ngày biên).");
        return view(records.saveAndFlush(new ResidenceRecord(resident.getId(), resident.getHouseholdId(), input.type(), input.startDate(), input.endDate(), input.note())));
    }
    public ResidenceView createGuest(ResidenceRequests.GuestCreate input) {
        access.requireWrite();
        dates(input.startDate(), input.endDate());
        Household household = households.findLockedById(input.householdId()).orElseThrow(this::notFound);
        if (household.getStatus() != Household.Status.ACTIVE) throw conflict("INVALID_STATE", "Hộ tiếp nhận phải đang hoạt động.");
        jdbc.update("INSERT INTO temporary_guests (identity_number) VALUES (?) ON DUPLICATE KEY UPDATE id = id", input.identityNumber());
        Long guestId = jdbc.queryForObject("SELECT id FROM temporary_guests WHERE identity_number = ? FOR UPDATE", Long.class, input.identityNumber());
        if (records.countGuestOverlapping(guestId, input.startDate(), input.endDate()) > 0)
            throw conflict("RESIDENCE_OVERLAP", "Người này đã có hồ sơ tạm trú trùng khoảng ngày.");
        return view(records.saveAndFlush(ResidenceRecord.guest(guestId, input.fullName(), input.dateOfBirth(), household.getId(), input.startDate(), input.endDate(), input.note())));
    }
    public ResidenceView end(long id, ResidenceRequests.End input) {
        access.requireWrite();
        ResidenceRecord record = lockRecord(id);
        version(record, input.version());
        LocalDate today = LocalDate.now(clock);
        if (record.statusOn(today) != ResidenceRecord.Status.ACTIVE)
            throw conflict("INVALID_STATE", "Chỉ hồ sơ đang hiệu lực mới được kết thúc.");
        dates(record.getStartDate(), input.endDate());
        if (input.endDate().isAfter(today) || (record.getEndDate() != null && input.endDate().isAfter(record.getEndDate())))
            throw ApartmentException.invalid("endDate", "Ngày kết thúc không được sau hôm nay hoặc gia hạn hồ sơ.");
        record.end(input.endDate()); records.flush();
        return view(record);
    }
    public ResidenceView cancel(long id, ResidenceRequests.Cancel input) {
        access.requireWrite();
        ResidenceRecord record = lockRecord(id);
        version(record, input.version());
        var status = record.statusOn(LocalDate.now(clock));
        if (status != ResidenceRecord.Status.ACTIVE && status != ResidenceRecord.Status.SCHEDULED)
            throw conflict("INVALID_STATE", "Chỉ hủy hồ sơ sắp diễn ra hoặc đang hiệu lực.");
        record.cancel(clock.instant(), input.reason()); records.flush();
        return view(record);
    }
    private Resident lockResident(long id) {
        long householdId = residents.findHouseholdIdById(id).orElseThrow(this::notFound);
        households.findLockedById(householdId).orElseThrow(this::notFound);
        Resident resident = residents.findLockedById(id).orElseThrow(this::notFound);
        if (resident.getHouseholdId() != householdId) throw conflict("STALE_VERSION", "Nhân khẩu đã chuyển hộ. Vui lòng tải lại.");
        return resident;
    }
    private ResidenceRecord lockRecord(long id) {
        ResidenceRecord snapshot = records.findById(id).orElseThrow(this::notFound);
        if (snapshot.getResidentId() == null) households.findLockedById(snapshot.getHouseholdId()).orElseThrow(this::notFound);
        else lockResident(snapshot.getResidentId());
        return records.findLockedById(id).orElseThrow(this::notFound);
    }
    private void dates(LocalDate start, LocalDate end) {
        if (end != null && end.isBefore(start)) throw ApartmentException.invalid("endDate", "Ngày kết thúc không được trước ngày bắt đầu.");
    }
    private void version(ResidenceRecord record, long expected) {
        if (record.getVersion() != expected) throw conflict("STALE_VERSION", "Dữ liệu đã đổi. Vui lòng tải lại.");
    }
    private ResidenceView view(ResidenceRecord record) { return ResidenceView.from(record, LocalDate.now(clock), record.getResidentId() == null ? null : residents.findById(record.getResidentId()).map(Resident::getFullName).orElse(null)); }
    private ApartmentException notFound() { return new ApartmentException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Không tìm thấy hồ sơ hoặc nhân khẩu."); }
    private ApartmentException conflict(String code, String message) { return new ApartmentException(HttpStatus.CONFLICT, code, message); }
}
