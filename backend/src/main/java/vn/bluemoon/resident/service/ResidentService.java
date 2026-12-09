package vn.bluemoon.resident.service;

import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.bluemoon.resident.api.ApartmentAccess;
import vn.bluemoon.resident.dto.ResidentRequests;
import vn.bluemoon.resident.dto.ResidentView;
import vn.bluemoon.resident.entity.Household;
import vn.bluemoon.resident.entity.Resident;
import vn.bluemoon.resident.repository.HouseholdRepository;
import vn.bluemoon.resident.repository.ResidentRepository;

@Service
@ConditionalOnProperty(name = "bluemoon.apartments.api-enabled", havingValue = "true")
@Transactional
public class ResidentService {
    private final ResidentRepository residents;
    private final HouseholdRepository households;
    private final ApartmentAccess access;

    public ResidentService(ResidentRepository residents, HouseholdRepository households, ApartmentAccess access) {
        this.residents = residents;
        this.households = households;
        this.access = access;
    }

    @Transactional(readOnly = true)
    public ResidentView.Page list(long householdId, String status, int page, int size, String sort) {
        access.requireRead();
        if (!households.existsById(householdId)) throw notFound();
        if (page < 0 || size < 1 || size > 100)
            throw ApartmentException.invalid("page", "Trang phải không âm; số dòng từ 1 đến 100.");
        Resident.Status filter = null;
        if (status != null) {
            try {
                filter = Resident.Status.valueOf(status);
            } catch (IllegalArgumentException ex) {
                throw ApartmentException.invalid("status", "Trạng thái nhân khẩu không hợp lệ.");
            }
        }
        String[] parts = sort.split(",", -1);
        if (parts.length != 2 || !List.of("id", "fullName", "dateOfBirth").contains(parts[0])
                || !List.of("asc", "desc").contains(parts[1]))
            throw ApartmentException.invalid("sort", "Thứ tự sắp xếp không hợp lệ.");
        Sort order = Sort.by(Sort.Direction.fromString(parts[1]), parts[0]);
        if (!parts[0].equals("id")) order = order.and(Sort.by("id"));
        var pageable = PageRequest.of(page, size, order);
        var result = filter == null
                ? residents.findAllByHouseholdId(householdId, pageable)
                : residents.findAllByHouseholdIdAndStatus(householdId, filter, pageable);
        return new ResidentView.Page(result.stream().map(ResidentView::from).toList(),
                page, size, result.getTotalElements(), result.getTotalPages());
    }

    @Transactional(readOnly = true)
    public ResidentView get(long id) {
        access.requireRead();
        return ResidentView.from(residents.findById(id).orElseThrow(this::notFound));
    }

    public ResidentView create(ResidentRequests.Create input) {
        access.requireWrite();
        Household household = households.findLockedById(input.householdId()).orElseThrow(this::notFound);
        if (household.getStatus() != Household.Status.DRAFT)
            throw conflict("INVALID_STATE", "Chỉ hộ nháp mới được thêm nhân khẩu ban đầu.");
        checkIdentity(input.identityNumber(), null);
        Resident resident = new Resident(household.getId(), input.fullName(), input.dateOfBirth(),
                input.gender(), input.identityNumber(), input.relationship());
        return ResidentView.from(residents.saveAndFlush(resident));
    }

    public ResidentView update(long id, ResidentRequests.Update input) {
        access.requireWrite();
        long householdId = residents.findHouseholdIdById(id).orElseThrow(this::notFound);
        Household household = households.findLockedById(householdId).orElseThrow(this::notFound);
        Resident resident = residents.findLockedById(id).orElseThrow(this::notFound);
        if (resident.getHouseholdId() != householdId)
            throw conflict("STALE_VERSION", "Hộ của nhân khẩu đã thay đổi. Vui lòng tải lại.");
        checkVersion(resident, input.version());
        if (household.getStatus() == Household.Status.INACTIVE)
            throw conflict("INVALID_STATE", "Không thể sửa nhân khẩu thuộc hộ đã ngừng sử dụng.");
        if (input.relationshipProvided() && household.getStatus() == Household.Status.ACTIVE
                && input.relationship() != resident.getRelationship())
            throw conflict("INVALID_STATE", "Quan hệ của hộ đang hoạt động chỉ được đổi qua luồng biến động phù hợp.");
        String identity = input.identityProvided() ? input.identityNumber() : resident.getIdentityNumber();
        checkIdentity(identity, id);
        resident.updatePersonal(input.fullName(), input.dateOfBirth(), input.gender(), identity,
                input.relationshipProvided() ? input.relationship() : null);
        residents.flush();
        return ResidentView.from(resident);
    }

    public void deactivate(long id, long expectedVersion) {
        access.requireWrite();
        long householdId = residents.findHouseholdIdById(id).orElseThrow(this::notFound);
        Household household = households.findLockedById(householdId).orElseThrow(this::notFound);
        Resident resident = residents.findLockedById(id).orElseThrow(this::notFound);
        if (resident.getHouseholdId() != householdId)
            throw conflict("STALE_VERSION", "Hộ của nhân khẩu đã thay đổi. Vui lòng tải lại.");
        checkVersion(resident, expectedVersion);
        if (household.getStatus() != Household.Status.DRAFT
                || id == (household.getHeadResidentId() == null ? -1 : household.getHeadResidentId())
                || resident.getRelationship() == Resident.Relationship.HEAD)
            throw conflict("INVALID_STATE", "Không thể ngừng nhân khẩu ngoài hộ nháp; dùng luồng biến động phù hợp.");
        resident.deactivate();
        residents.flush();
    }

    private void checkIdentity(String identityNumber, Long residentId) {
        if (identityNumber == null) return;
        boolean duplicate = residentId == null ? residents.existsByIdentityNumber(identityNumber)
                : residents.existsByIdentityNumberAndIdNot(identityNumber, residentId);
        if (duplicate) throw conflict("DUPLICATE_IDENTITY", "Số CCCD đã được sử dụng.");
    }

    private void checkVersion(Resident resident, long expectedVersion) {
        if (resident.getVersion() != expectedVersion)
            throw conflict("STALE_VERSION", "Dữ liệu đã thay đổi. Vui lòng tải lại.");
    }

    private ApartmentException notFound() {
        return new ApartmentException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Không tìm thấy dữ liệu.");
    }

    private ApartmentException conflict(String code, String message) {
        return new ApartmentException(HttpStatus.CONFLICT, code, message);
    }
}
