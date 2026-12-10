package vn.bluemoon.resident.service;

import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.bluemoon.resident.api.*;
import vn.bluemoon.resident.dto.*;
import vn.bluemoon.resident.entity.Apartment;
import vn.bluemoon.resident.repository.ApartmentRepository;

@Service
@ConditionalOnProperty(name = "bluemoon.apartments.api-enabled", havingValue = "true")
@Transactional
public class ApartmentService {
    private final ApartmentRepository repository;
    private final ApartmentAccess access;
    private final List<ApartmentUsageGuard> usageGuards;
    public ApartmentService(ApartmentRepository repository, ApartmentAccess access, List<ApartmentUsageGuard> guards) {
        this.repository = repository; this.access = access; this.usageGuards = guards;
    }
    @Transactional(readOnly = true)
    public ApartmentView.Page list(int page, int size, String sort, String number, String floor, String minArea, String maxArea, String status) {
        access.requireRead();
        if (page < 0 || size < 1 || size > 100) throw ApartmentException.invalid("page","Trang phải không âm; số dòng từ 1 đến 100.");
        String[] parts = sort.split(",",-1);
        if (parts.length != 2 || !List.of("id","code","apartmentNumber","floor","area").contains(parts[0])
                || !List.of("asc","desc").contains(parts[1])) throw ApartmentException.invalid("sort","Thứ tự sắp xếp không hợp lệ.");
        Sort order = Sort.by(Sort.Direction.fromString(parts[1]),parts[0]);
        if (!parts[0].equals("id")) order = order.and(Sort.by("id"));
        String pattern = null;
        if (number != null && !number.isBlank()) {
            if (number.length() > 32) throw ApartmentException.invalid("apartmentNumber", "Số căn hộ tối đa 32 ký tự.");
            pattern = "%" + number.trim().toLowerCase(java.util.Locale.ROOT).replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
        }
        Short floorValue = null;
        if (floor != null && !floor.isBlank()) {
            if (!floor.matches("(?:[6-9]|[12][0-9]|30)")) throw ApartmentException.invalid("floor", "Tầng phải từ 6 đến 30.");
            floorValue = Short.valueOf(floor);
        }
        java.math.BigDecimal minimum = areaFilter(minArea, "minArea"), maximum = areaFilter(maxArea, "maxArea");
        if (minimum != null && maximum != null && minimum.compareTo(maximum) > 0) throw ApartmentException.invalid("minArea", "Diện tích từ phải không lớn hơn diện tích đến.");
        Apartment.Status state = null;
        if (status != null && !status.isBlank()) {
            try { state = Apartment.Status.valueOf(status); } catch (IllegalArgumentException ex) { throw ApartmentException.invalid("status", "Trạng thái không hợp lệ."); }
        }
        var result = repository.search(pattern, floorValue, minimum, maximum, state, PageRequest.of(page,size,order));
        return new ApartmentView.Page(result.stream().map(ApartmentView::from).toList(),page,size,result.getTotalElements(),result.getTotalPages());
    }
    private java.math.BigDecimal areaFilter(String raw, String field) {
        if (raw == null || raw.isBlank()) return null;
        if (!raw.matches("(?:0|[1-9][0-9]{0,2})(?:\\.[0-9]{1,2})?")) throw ApartmentException.invalid(field, "Diện tích không hợp lệ.");
        var value = new java.math.BigDecimal(raw);
        if (value.compareTo(new java.math.BigDecimal("40")) < 0 || value.compareTo(new java.math.BigDecimal("350")) > 0) throw ApartmentException.invalid(field, "Diện tích phải từ 40 đến 350 m².");
        return value;
    }
    @Transactional(readOnly = true)
    public ApartmentView get(long id) { access.requireRead(); return ApartmentView.from(find(id)); }
    public ApartmentView create(ApartmentRequests.Create input) {
        access.requireWrite();
        if (repository.existsByApartmentNumber(input.apartmentNumber())) throw conflict("DUPLICATE_NUMBER","Số căn hộ đã tồn tại.");
        String code = "A" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0,31).toUpperCase(java.util.Locale.ROOT);
        return ApartmentView.from(repository.saveAndFlush(new Apartment(code,input.apartmentNumber(),input.floor(),input.area())));
    }
    public ApartmentView update(long id, ApartmentRequests.Update input) {
        access.requireWrite();
        var value = repository.findLockedById(id).orElseThrow(this::notFound);
        checkVersion(value,input.version());
        if (value.getStatus() != Apartment.Status.ACTIVE) throw conflict("INVALID_STATE","Căn hộ đã ngừng sử dụng.");
        if (repository.existsByApartmentNumberAndIdNot(input.apartmentNumber(), id)) throw conflict("DUPLICATE_NUMBER", "Số căn hộ đã tồn tại.");
        value.update(input.apartmentNumber(),input.floor(),input.area()); repository.flush();
        return ApartmentView.from(value);
    }
    public void deactivate(long id, long version) {
        access.requireWrite();
        var value = repository.findLockedById(id).orElseThrow(this::notFound);
        checkVersion(value,version);
        if (usageGuards.stream().anyMatch(guard -> guard.hasBlockingReferences(id)))
            throw conflict("APARTMENT_IN_USE","Căn hộ đang được hộ gia đình sử dụng.");
        value.deactivate(); repository.flush();
    }
    private Apartment find(long id) { return repository.findById(id).orElseThrow(this::notFound); }
    private ApartmentException notFound() { return new ApartmentException(HttpStatus.NOT_FOUND,"NOT_FOUND","Không tìm thấy căn hộ."); }
    private void checkVersion(Apartment value,long expected) {
        if (value.getVersion() != expected) throw conflict("STALE_VERSION","Dữ liệu đã thay đổi. Vui lòng tải lại.");
    }
    private ApartmentException conflict(String code,String message) { return new ApartmentException(HttpStatus.CONFLICT,code,message); }
}
