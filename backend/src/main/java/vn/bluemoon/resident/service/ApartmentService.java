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
    public ApartmentView.Page list(int page, int size, String sort) {
        access.requireRead();
        if (page < 0 || size < 1 || size > 100) throw ApartmentException.invalid("page","Trang phải không âm; số dòng từ 1 đến 100.");
        String[] parts = sort.split(",",-1);
        if (parts.length != 2 || !List.of("id","code","floor","area").contains(parts[0])
                || !List.of("asc","desc").contains(parts[1])) throw ApartmentException.invalid("sort","Thứ tự sắp xếp không hợp lệ.");
        Sort order = Sort.by(Sort.Direction.fromString(parts[1]),parts[0]);
        if (!parts[0].equals("id")) order = order.and(Sort.by("id"));
        var result = repository.findAll(PageRequest.of(page,size,order));
        return new ApartmentView.Page(result.stream().map(ApartmentView::from).toList(),page,size,result.getTotalElements(),result.getTotalPages());
    }
    @Transactional(readOnly = true)
    public ApartmentView get(long id) { access.requireRead(); return ApartmentView.from(find(id)); }
    public ApartmentView create(ApartmentRequests.Create input) {
        access.requireWrite();
        if (repository.existsByCode(input.code())) throw conflict("DUPLICATE_CODE","Mã căn hộ đã tồn tại.");
        return ApartmentView.from(repository.saveAndFlush(new Apartment(input.code(),input.floor(),input.area())));
    }
    public ApartmentView update(long id, ApartmentRequests.Update input) {
        access.requireWrite();
        var value = repository.findLockedById(id).orElseThrow(this::notFound);
        checkVersion(value,input.version());
        if (value.getStatus() != Apartment.Status.ACTIVE) throw conflict("INVALID_STATE","Căn hộ đã ngừng sử dụng.");
        value.update(input.floor(),input.area()); repository.flush();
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
