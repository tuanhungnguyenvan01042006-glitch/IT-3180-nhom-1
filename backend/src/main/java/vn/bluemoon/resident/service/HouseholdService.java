package vn.bluemoon.resident.service;

import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.bluemoon.resident.api.ApartmentAccess;
import vn.bluemoon.resident.dto.HouseholdRequests;
import vn.bluemoon.resident.dto.HouseholdView;
import vn.bluemoon.resident.entity.Apartment;
import vn.bluemoon.resident.entity.Household;
import vn.bluemoon.resident.entity.Resident;
import vn.bluemoon.resident.repository.ApartmentRepository;
import vn.bluemoon.resident.repository.HouseholdRepository;
import vn.bluemoon.resident.repository.ResidentRepository;

@Service
@ConditionalOnProperty(name = "bluemoon.apartments.api-enabled", havingValue = "true")
@Transactional
public class HouseholdService {
    private final HouseholdRepository households;
    private final ApartmentRepository apartments;
    private final ApartmentAccess access;
    private final ResidentRepository residents;
    private final HouseholdCodeGenerator codes;
    private final OccupancyService occupancy;

    public HouseholdService(HouseholdRepository households, ApartmentRepository apartments, ResidentRepository residents,
                            ApartmentAccess access, HouseholdCodeGenerator codes, OccupancyService occupancy) {
        this.households = households;
        this.apartments = apartments;
        this.residents = residents;
        this.access = access;
        this.codes = codes;
        this.occupancy = occupancy;
    }

    @Transactional(readOnly = true)
    public HouseholdView.Page list(int page, int size, String sort) {
        return search(page, size, sort, null, null, null, null);
    }

    @Transactional(readOnly = true)
    public HouseholdView.Page search(int page, int size, String sort, String code, String headName,
                                      String apartmentCode, String status) {
        access.requireRead();
        if (page < 0 || size < 1 || size > 100)
            throw ApartmentException.invalid("page", "Trang phải không âm; số dòng từ 1 đến 100.");
        String[] parts = sort.split(",", -1);
        if (parts.length != 2 || !List.of("id", "code", "status", "apartmentId", "headName", "apartmentCode").contains(parts[0])
                || !List.of("asc", "desc").contains(parts[1]))
            throw ApartmentException.invalid("sort", "Thứ tự sắp xếp không hợp lệ.");
        Sort order = Sort.by(Sort.Direction.fromString(parts[1]), parts[0]);
        if (!parts[0].equals("id")) order = order.and(Sort.by("id"));
        Household.Status state = null;
        if (status != null && !status.isBlank()) {
            try { state = Household.Status.valueOf(status); }
            catch (IllegalArgumentException ex) { throw ApartmentException.invalid("status", "Trạng thái hộ không hợp lệ."); }
        }
        var result = households.search(pattern(code, "code"), pattern(headName, "headName"),
                pattern(apartmentCode, "apartmentCode"), state, PageRequest.of(page, size, order));
        return new HouseholdView.Page(result.stream().map(HouseholdView::searchRow).toList(),
                page, size, result.getTotalElements(), result.getTotalPages());
    }

    private String pattern(String value, String field) {
        if (value == null || value.isBlank()) return null;
        if (value.length() > 120) throw ApartmentException.invalid(field, "Bộ lọc không được quá 120 ký tự.");
        return (field.equals("headName") ? "%" : "") + value.trim().toLowerCase(java.util.Locale.ROOT)
                .replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
    }

    @Transactional(readOnly = true)
    public HouseholdView get(long id) {
        access.requireRead();
        return HouseholdView.from(households.findById(id).orElseThrow(this::notFound));
    }

    public HouseholdView create(HouseholdRequests.Create input) {
        access.requireWrite();
        Apartment apartment = lockActiveApartment(input.apartmentId());
        if (households.existsByCode(input.code()))
            throw conflict("DUPLICATE_CODE", "Mã hộ đã tồn tại.");
        return HouseholdView.from(households.saveAndFlush(new Household(input.code(), apartment.getId(), input.note())));
    }

    public HouseholdView createOfficial(HouseholdRequests.Official input) {
        access.requireWrite();
        Apartment apartment = lockActiveApartment(input.apartmentId());
        var occupying = households.findLockedByApartmentIdAndStatus(apartment.getId(), Household.Status.ACTIVE);
        if (!occupying.isEmpty())
            throw conflict("ACTIVE_HOUSEHOLD_EXISTS", "Căn hộ đang được sử dụng bởi hộ gia đình mã: " + occupying.getFirst().getCode());
        var head = input.head();
        if (head.identityNumber() != null && residents.existsByIdentityNumber(head.identityNumber()))
            throw conflict("DUPLICATE_IDENTITY", "Số CCCD đã được sử dụng.");
        String code = codes.next();
        Household household = households.saveAndFlush(new Household(code, apartment.getId(), input.note()));
        Resident resident = residents.saveAndFlush(new Resident(household.getId(), head.fullName(), head.dateOfBirth(),
                head.gender(), head.identityNumber(), head.relationship()));
        resident.markAsHead();
        residents.flush();
        household.activate(resident.getId(), input.startMonth());
        households.flush();
        occupancy.start(apartment.getId(), household.getId(), resident.getId(), input.startMonth());
        return HouseholdView.from(household);
    }


    public HouseholdView update(long id, HouseholdRequests.Update input) {
        access.requireWrite();
        Household snapshot = households.findById(id).orElseThrow(this::notFound);
        long targetApartmentId = input.apartmentIdProvided() ? input.apartmentId() : snapshot.getApartmentId();
        List.of(snapshot.getApartmentId(), targetApartmentId).stream().distinct().sorted()
                .forEach(this::lockActiveApartment);

        Household household = households.findLockedById(id).orElseThrow(this::notFound);
        checkVersion(household, input.version());
        if (household.getStatus() != Household.Status.DRAFT)
            throw conflict("INVALID_STATE", "Chỉ hộ nháp mới được chỉnh sửa.");
        String note = input.noteProvided() ? input.note() : household.getNote();
        household.updateDraft(targetApartmentId, note);
        households.flush();
        return HouseholdView.from(household);
    }

    public HouseholdView activate(long id, HouseholdRequests.Activate input) {
        access.requireWrite();
        long apartmentId = households.findApartmentIdById(id).orElseThrow(this::notFound);
        Apartment apartment = lockActiveApartment(apartmentId);
        Household household = households.findLockedById(id).orElseThrow(this::notFound);
        checkVersion(household, input.version());
        if (!household.getApartmentId().equals(apartment.getId()))
            throw conflict("STALE_VERSION", "Căn hộ của hộ đã thay đổi. Vui lòng tải lại.");
        if (household.getStatus() != Household.Status.DRAFT)
            throw conflict("INVALID_STATE", "Chỉ hộ nháp mới được kích hoạt.");
        var occupying = households.findLockedByApartmentIdAndStatus(apartment.getId(), Household.Status.ACTIVE);
        if (!occupying.isEmpty())
            throw conflict("ACTIVE_HOUSEHOLD_EXISTS", "Căn hộ đang được sử dụng bởi hộ gia đình mã: " + occupying.getFirst().getCode());

        Resident head = residents.findLockedById(input.headResidentId()).orElseThrow(this::notFound);
        if (!head.getHouseholdId().equals(household.getId()))
            throw conflict("INVALID_HEAD", "Chủ hộ phải là nhân khẩu thuộc chính hộ này.");
        if (head.getStatus() != Resident.Status.ACTIVE)
            throw conflict("INVALID_HEAD", "Chủ hộ phải là nhân khẩu đang hoạt động.");
        if (residents.existsByHouseholdIdAndRelationshipAndIdNot(
                household.getId(), Resident.Relationship.HEAD, head.getId()))
            throw conflict("MULTIPLE_HEADS", "Hộ không được có nhiều hơn một chủ hộ.");

        head.markAsHead();
        residents.flush();
        household.activate(head.getId(), input.startedOn());
        households.flush();
        occupancy.start(apartment.getId(), household.getId(), head.getId(), input.startedOn());
        return HouseholdView.from(household);
    }

    public void deactivate(long id, long expectedVersion) {
        access.requireWrite();
        Household household = households.findLockedById(id).orElseThrow(this::notFound);
        checkVersion(household, expectedVersion);
        if (household.getStatus() != Household.Status.DRAFT || household.getHeadResidentId() != null
                || residents.existsByHouseholdIdAndStatus(id, Resident.Status.ACTIVE))
            throw conflict("INVALID_STATE", "Chỉ hộ nháp chưa có nhân khẩu đang hoạt động mới được ngừng sử dụng.");
        household.deactivateDraft();
        households.flush();
    }

    private Apartment lockActiveApartment(long id) {
        Apartment apartment = apartments.findLockedById(id).orElseThrow(this::notFound);
        if (apartment.getStatus() != Apartment.Status.ACTIVE)
            throw conflict("INVALID_STATE", "Chỉ căn hộ đang sử dụng mới được liên kết.");
        return apartment;
    }

    private void checkVersion(Household household, long expectedVersion) {
        if (household.getVersion() != expectedVersion)
            throw conflict("STALE_VERSION", "Dữ liệu đã thay đổi. Vui lòng tải lại.");
    }

    private ApartmentException notFound() {
        return new ApartmentException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Không tìm thấy dữ liệu.");
    }

    private ApartmentException conflict(String code, String message) {
        return new ApartmentException(HttpStatus.CONFLICT, code, message);
    }
}
