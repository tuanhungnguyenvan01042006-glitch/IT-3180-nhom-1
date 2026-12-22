package vn.bluemoon.resident.service;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;
import jakarta.persistence.criteria.Predicate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.MultiValueMap;
import tools.jackson.databind.json.JsonMapper;
import vn.bluemoon.resident.api.*;
import vn.bluemoon.resident.dto.*;
import vn.bluemoon.resident.entity.*;
import vn.bluemoon.resident.repository.*;
import static vn.bluemoon.resident.dto.ResidentInput.*;

@Service
@ConditionalOnProperty(name = "bluemoon.apartments.api-enabled", havingValue = "true")
public class ResidentChangeService {
    private final ApartmentRepository apartments;
    private final HouseholdRepository households;
    private final ResidentRepository residents;
    private final ResidenceRecordRepository records;
    private final ResidentChangeRepository changes;
    private final ApartmentAccess access;
    private final AuthenticatedActor actors;
    private final Clock clock;
    private final HouseholdCodeGenerator codes;
    private final OccupancyService occupancy;
    private final TransactionTemplate transaction;
    private final JsonMapper json = JsonMapper.builder().build();
    public ResidentChangeService(ApartmentRepository apartments, HouseholdRepository households, ResidentRepository residents,
            ResidenceRecordRepository records, ResidentChangeRepository changes, ApartmentAccess access,
            AuthenticatedActor actors, Clock clock, PlatformTransactionManager manager, HouseholdCodeGenerator codes, OccupancyService occupancy) {
        this.apartments = apartments; this.households = households; this.residents = residents; this.records = records;
        this.changes = changes; this.access = access; this.actors = actors; this.clock = clock;
        this.codes = codes;
        this.occupancy = occupancy;
        transaction = new TransactionTemplate(manager);
        transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        transaction.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
    }

    /** The unique command key is committed with mutations. A duplicate-key race rolls back before replay. */
    public ChangeView.Operation execute(ChangeRequests.Command command, String rawKey) {
        access.requireWrite();
        long actor = actors.requireId();
        if (rawKey == null || !rawKey.matches("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}"))
            throw ApartmentException.invalid("Idempotency-Key", "Cần UUID hợp lệ để chống gửi lặp yêu cầu.");
        String key = rawKey.toLowerCase(Locale.ROOT);
        String hash = hash(actor + "\n" + json.writeValueAsString(command));
        try {
            return transaction.execute(status -> {
                var previous = replay(key, hash, actor);
                if (previous != null) return previous;
                if (!command.effectiveOn().equals(LocalDate.now(clock)))
                    throw ApartmentException.invalid("effectiveOn", "Biến động chỉ có hiệu lực hôm nay theo giờ Việt Nam.");
                return switch (command) {
                    case ChangeRequests.Movement move -> movement(move, actor, key, hash);
                    case ChangeRequests.Head head -> changeHead(head, actor, key, hash);
                    case ChangeRequests.Split split -> split(split, actor, key, hash);
                    case ChangeRequests.CloseHousehold close -> closeHousehold(close, actor, key, hash);
                };
            });
        } catch (DataIntegrityViolationException failure) {
            // New transaction: the failed transaction and all its mutations have already rolled back.
            var previous = transaction.execute(status -> replay(key, hash, actor));
            if (previous != null) return previous;
            throw failure;
        }
    }

    private ChangeView.Operation closeHousehold(ChangeRequests.CloseHousehold c, long actor, String key, String hash) {
        Context context = lock(Set.of(c.householdId()), null);
        var previous = replay(key, hash, actor); if (previous != null) return previous;
        Household household = context.households.get(c.householdId());
        active(household, context);
        if (c.endMonth().isAfter(LocalDate.now(clock).withDayOfMonth(1))) throw ApartmentException.invalid("endMonth", "Tháng chuyển đi không được ở tương lai.");
        List<Resident> members = activeMembers(context, household.getId());
        versions(c, List.of(household), members);
        if (members.isEmpty() || members.stream().noneMatch(r -> r.getId().equals(household.getHeadResidentId())))
            throw conflict("INVALID_STATE", "Hộ phải có chủ hộ đang cư trú để ngừng hoạt động.");
        members.forEach(this::unfinished);
        Map<Long, String> before = snapshots(members, household);
        members.forEach(Resident::deactivate);
        household.close(c.effectiveOn());
        occupancy.close(household.getId(), c.endMonth());
        residents.flush(); households.flush();
        boolean first = true;
        for (Resident member : members) {
            append(c, member, household.getId(), null, actor, key, hash, before.get(member.getId()), snapshot(member, household), first);
            first = false;
        }
        changes.flush();
        return operation(key);
    }

    private ChangeView.Operation movement(ChangeRequests.Movement c, long actor, String key, String hash) {
        Long currentHousehold = c.residentId() == null ? null : residents.findHouseholdIdById(c.residentId()).orElseThrow(this::notFound);
        Set<Long> involved = new TreeSet<>();
        if (currentHousehold != null) involved.add(currentHousehold);
        if (c.fromHouseholdId() != null) involved.add(c.fromHouseholdId());
        if (c.toHouseholdId() != null) involved.add(c.toHouseholdId());
        Context context = lock(involved, null);
        var previous = replay(key, hash, actor); if (previous != null) return previous;
        Resident resident = c.residentId() == null ? null : context.residents.get(c.residentId());
        if (resident != null && !resident.getHouseholdId().equals(currentHousehold)) throw stale();
        if (c.residentId() != null && resident == null) throw stale();
        if (c.fromHouseholdId() != null && !c.fromHouseholdId().equals(currentHousehold))
            throw conflict("INVALID_SOURCE", "Nhân khẩu không thuộc hộ nguồn.");
        List<Resident> affected = resident == null ? List.of() : List.of(resident);
        versions(c, context.households.values(), affected);
        Household from = currentHousehold == null ? null : context.households.get(currentHousehold);
        Household to = c.toHouseholdId() == null ? null : context.households.get(c.toHouseholdId());
        if (to != null) active(to, context);
        if (c.fromHouseholdId() != null) {
            if (!c.fromHouseholdId().equals(currentHousehold)) throw conflict("INVALID_SOURCE", "Nhân khẩu không thuộc hộ nguồn.");
            active(from, context);
        }
        String before = resident == null ? null : snapshot(resident, from);
        if (resident != null) {
            if (from.getHeadResidentId() != null && from.getHeadResidentId().equals(resident.getId()))
                throw conflict("HEAD_REQUIRED", "Cần đổi chủ hộ trước khi chuyển chủ hộ hiện tại.");
            if (c.type() == ResidentChange.Type.MOVE_OUT) {
                var now = clock.instant();
                records.findUnfinishedForUpdate(resident.getId(), LocalDate.now(clock))
                        .forEach(record -> record.cancel(now, "Tự động hủy do nhân khẩu chuyển đi."));
            } else unfinished(resident);
        }
        switch (c.type()) {
            case ADD -> {
                var input = c.newResident();
                if (input.identityNumber() != null && residents.existsByIdentityNumber(input.identityNumber()))
                    throw conflict("DUPLICATE_IDENTITY", "Số CCCD đã được sử dụng.");
                resident = residents.saveAndFlush(new Resident(to.getId(), input.fullName(), input.dateOfBirth(), input.gender(), input.identityNumber(), input.relationship()));
            }
            case MOVE_IN -> {
                if (resident.getStatus() != Resident.Status.INACTIVE) throw conflict("INVALID_STATE", "Chuyển đến cần nhân khẩu đã ngừng cư trú.");
                resident.moveTo(to.getId(), c.relationship());
            }
            case MOVE_OUT -> {
                if (resident.getStatus() != Resident.Status.ACTIVE) throw conflict("INVALID_STATE", "Nhân khẩu đã ngừng cư trú.");
                resident.deactivate();
            }
            case TRANSFER -> {
                if (resident.getStatus() != Resident.Status.ACTIVE || from.getId().equals(to.getId()))
                    throw conflict("INVALID_STATE", "Chuyển hộ cần nhân khẩu đang cư trú và hai hộ khác nhau.");
                resident.moveTo(to.getId(), c.relationship());
            }
            default -> throw new IllegalStateException("Unsupported movement");
        }
        context.households.values().forEach(Household::touchMembership);
        residents.flush(); households.flush();
        Long fromId = from == null ? null : from.getId();
        Long toId = to == null ? null : to.getId();
        append(c, resident, fromId, toId, actor, key, hash, before, snapshot(resident, to == null ? from : to), true);
        changes.flush();
        return operation(key);
    }

    private ChangeView.Operation changeHead(ChangeRequests.Head c, long actor, String key, String hash) {
        Context context = lock(Set.of(c.householdId()), null);
        var previous = replay(key, hash, actor); if (previous != null) return previous;
        Household household = context.households.get(c.householdId()); active(household, context);
        List<Resident> members = activeMembers(context, household.getId());
        versions(c, List.of(household), members);
        validateRelations(members, c.newHeadResidentId(), c.relationships());
        if (household.getHeadResidentId().equals(c.newHeadResidentId())) throw conflict("INVALID_HEAD", "Nhân khẩu đã là chủ hộ.");
        Resident newHead = members.stream().filter(member -> member.getId().equals(c.newHeadResidentId())).findFirst().orElseThrow(this::notFound);
        String identity = newHead.getIdentityNumber();
        if (identity == null || identity.isBlank()) {
            identity = c.identityNumber();
            if (identity == null) throw ApartmentException.invalid("identityNumber", "Cần khai báo CCCD của chủ hộ mới, gồm đúng 12 chữ số.");
            if (residents.existsByIdentityNumberAndIdNot(identity, newHead.getId())) throw conflict("DUPLICATE_IDENTITY", "Số CCCD đã được sử dụng.");
            newHead.updatePersonal(newHead.getFullName(), newHead.getDateOfBirth(), newHead.getGender(), identity, null);
        } else if (c.identityNumber() != null && !identity.equals(c.identityNumber())) {
            throw conflict("IDENTITY_ALREADY_DECLARED", "Thành viên đã có CCCD. Vui lòng dùng thông tin đã khai báo.");
        }
        Map<Long, String> before = snapshots(members, household);
        applyRelations(members, c.newHeadResidentId(), c.relationships());
        household.changeHead(c.newHeadResidentId());
        residents.flush(); households.flush();
        boolean first = true;
        for (Resident member : members) {
            append(c, member, household.getId(), household.getId(), actor, key, hash, before.get(member.getId()), snapshot(member, household), first);
            first = false;
        }
        changes.flush(); return operation(key);
    }

    private ChangeView.Operation split(ChangeRequests.Split c, long actor, String key, String hash) {
        Context context = lock(Set.of(c.householdId()), c.apartmentId());
        var previous = replay(key, hash, actor); if (previous != null) return previous;
        Household source = context.households.get(c.householdId()); active(source, context);
        List<Resident> members = activeMembers(context, source.getId());
        versions(c, List.of(source), members);
        Set<Long> selected = new HashSet<>(c.residentIds());
        Set<Long> available = members.stream().map(Resident::getId).collect(Collectors.toSet());
        if (!available.containsAll(selected) || selected.size() >= members.size())
            throw conflict("INVALID_MEMBERS", "Chỉ tách một phần nhân khẩu đang cư trú trong hộ nguồn.");
        List<Resident> moved = members.stream().filter(r -> selected.contains(r.getId())).toList();
        List<Resident> remaining = members.stream().filter(r -> !selected.contains(r.getId())).toList();
        validateRelations(remaining, c.sourceHeadId(), c.sourceRelationships());
        validateRelations(moved, c.targetHeadId(), c.targetRelationships());
        moved.forEach(this::unfinished);
        Apartment targetApartment = context.apartments.get(c.apartmentId());
        if (targetApartment.getStatus() != Apartment.Status.ACTIVE) throw conflict("INVALID_STATE", "Căn hộ đích đã ngừng sử dụng.");
        if (!households.findLockedByApartmentIdAndStatus(c.apartmentId(), Household.Status.ACTIVE).isEmpty())
            throw conflict("ACTIVE_HOUSEHOLD_EXISTS", "Căn hộ đích đã có hộ đang hoạt động.");
        Map<Long, String> before = snapshots(members, source);
        Household target = households.saveAndFlush(new Household(codes.next(), c.apartmentId(), null));
        // Move the source FK off any departing head before changing resident membership.
        source.changeHead(c.sourceHeadId()); households.flush();
        for (Resident member : moved) member.moveTo(target.getId(), member.getRelationship());
        applyRelations(remaining, c.sourceHeadId(), c.sourceRelationships());
        applyRelations(moved, c.targetHeadId(), c.targetRelationships());
        residents.flush();
        target.activate(c.targetHeadId(), c.effectiveOn()); households.flush();
        occupancy.start(targetApartment.getId(), target.getId(), c.targetHeadId(), c.effectiveOn());
        boolean first = true;
        for (Resident member : members) {
            Household after = selected.contains(member.getId()) ? target : source;
            append(c, member, source.getId(), after.getId(), actor, key, hash, before.get(member.getId()), snapshot(member, after), first);
            first = false;
        }
        changes.flush(); return operation(key);
    }

    private record Context(Map<Long, Apartment> apartments, Map<Long, Household> households, Map<Long, Resident> residents) {}
    private Context lock(Set<Long> householdIds, Long extraApartment) {
        Map<Long, Long> apartmentIds = new TreeMap<>();
        for (long id : householdIds) apartmentIds.put(id, households.findApartmentIdById(id).orElseThrow(this::notFound));
        Set<Long> allApartments = new TreeSet<>(apartmentIds.values());
        if (extraApartment != null) allApartments.add(extraApartment);
        Map<Long, Apartment> lockedApartments = new TreeMap<>();
        for (long id : allApartments) lockedApartments.put(id, apartments.findLockedById(id).orElseThrow(this::notFound));
        Map<Long, Household> lockedHouseholds = new TreeMap<>();
        for (long id : new TreeSet<>(householdIds)) {
            Household household = households.findLockedById(id).orElseThrow(this::notFound);
            if (!household.getApartmentId().equals(apartmentIds.get(id))) throw stale();
            lockedHouseholds.put(id, household);
        }
        Map<Long, Resident> lockedResidents = new TreeMap<>();
        for (long id : residents.findIdsByHouseholdIds(householdIds)) {
            Resident resident = residents.findLockedById(id).orElseThrow(this::notFound);
            if (!householdIds.contains(resident.getHouseholdId())) throw stale();
            lockedResidents.put(id, resident);
        }
        return new Context(lockedApartments, lockedHouseholds, lockedResidents);
    }
    private void active(Household household, Context context) {
        if (household == null || household.getStatus() != Household.Status.ACTIVE
                || household.getStartedOn().isAfter(LocalDate.now(clock))
                || context.apartments.get(household.getApartmentId()).getStatus() != Apartment.Status.ACTIVE)
            throw conflict("INVALID_STATE", "Hộ và căn hộ phải đang hoạt động tại ngày biến động.");
    }
    private List<Resident> activeMembers(Context context, long householdId) {
        return context.residents.values().stream().filter(r -> r.getHouseholdId() == householdId && r.getStatus() == Resident.Status.ACTIVE).toList();
    }
    private void versions(ChangeRequests.Command c, Collection<Household> householdValues, Collection<Resident> residentValues) {
        Map<String, Long> actual = new TreeMap<>();
        householdValues.forEach(h -> actual.put("household:" + h.getId(), h.getVersion()));
        residentValues.forEach(r -> actual.put("resident:" + r.getId(), r.getVersion()));
        for (var entry : actual.entrySet()) {
            Long expected = c.expectedVersions().get(entry.getKey());
            if (expected != null && !expected.equals(entry.getValue())) throw stale();
        }
        if (!actual.keySet().equals(c.expectedVersions().keySet()))
            throw ApartmentException.invalid("expectedVersions", "Cần đúng tập phiên bản của hộ và nhân khẩu bị tác động. Vui lòng tải lại.");
        if (!actual.equals(c.expectedVersions())) throw stale();
    }
    private void unfinished(Resident resident) {
        if (records.countUnfinished(resident.getId(), LocalDate.now(clock)) > 0)
            throw conflict("RESIDENCE_ACTIVE", "Cần kết thúc hoặc hủy hồ sơ cư trú hiện tại và tương lai trước khi chuyển.");
    }
    private void validateRelations(List<Resident> members, long head, Map<Long, Resident.Relationship> relations) {
        Set<Long> ids = members.stream().map(Resident::getId).collect(Collectors.toSet());
        if (!ids.remove(head)) throw conflict("INVALID_HEAD", "Chủ hộ phải là thành viên đang cư trú thuộc đúng hộ sau thao tác.");
        if (!ids.equals(relations.keySet())) throw conflict("INVALID_RELATIONSHIPS", "Cần quan hệ của đầy đủ thành viên còn lại, không chứa chủ hộ hoặc người ngoài hộ.");
    }
    private void applyRelations(List<Resident> members, long head, Map<Long, Resident.Relationship> relations) {
        members.forEach(r -> r.changeRelationship(r.getId() == head ? Resident.Relationship.HEAD : relations.get(r.getId())));
    }
    private Map<Long, String> snapshots(List<Resident> members, Household household) {
        Map<Long, String> result = new HashMap<>(); members.forEach(r -> result.put(r.getId(), snapshot(r, household))); return result;
    }
    private String snapshot(Resident resident, Household household) {
        return json.writeValueAsString(Map.of("residentId", resident.getId().toString(), "householdId", household.getId().toString(),
                "householdCode", household.getCode(), "apartmentId", household.getApartmentId().toString(),
                "headResidentId", household.getHeadResidentId() == null ? "" : household.getHeadResidentId().toString(),
                "status", resident.getStatus().name(), "relationship", resident.getRelationship().name()));
    }
    private void append(ChangeRequests.Command c, Resident resident, Long from, Long to, long actor, String key, String hash, String before, String after, boolean first) {
        changes.save(new ResidentChange(resident.getId(), c.type(), c.effectiveOn(), from, to, actor, clock.instant(), c.reason(), before, after, key, first, hash));
    }
    private ChangeView.Operation replay(String key, String hash, long actor) {
        var existing = changes.findByCommandKey(key);
        if (existing.isEmpty()) return null;
        if (!existing.get().getRequestHash().equals(hash) || existing.get().getRecordedBy() != actor)
            throw conflict("IDEMPOTENCY_CONFLICT", "Mã yêu cầu đã được dùng cho nội dung hoặc người thực hiện khác.");
        return operation(key);
    }
    private ChangeView.Operation operation(String key) {
        var rows = changes.findByOperationIdOrderById(key);
        ResidentChange first = rows.getFirst();
        Long target = rows.stream().map(ResidentChange::getToHouseholdId).filter(Objects::nonNull)
                .filter(id -> !id.equals(first.getFromHouseholdId())).findFirst().orElse(first.getToHouseholdId());
        return new ChangeView.Operation(key, rows.stream().map(r -> r.getResidentId().toString()).toList(),
                id(first.getFromHouseholdId()), id(target));
    }

    @Transactional(readOnly = true)
    public ChangeView.Page list(MultiValueMap<String, String> input) {
        access.requireRead();
        query(input, Set.of("residentId", "householdId", "type", "fromDate", "toDate", "page", "size", "sort"));
        var paging = page(input, Set.of("id", "effectiveOn", "recordedAt"), "recordedAt,desc");
        Long residentId = input.containsKey("residentId") ? HouseholdRequests.id(input.getFirst("residentId"), "residentId") : null;
        Long householdId = input.containsKey("householdId") ? HouseholdRequests.id(input.getFirst("householdId"), "householdId") : null;
        var type = input.containsKey("type") ? enumeration(input.getFirst("type"), "type", ResidentChange.Type.class) : null;
        LocalDate from = date(input.getFirst("fromDate"), "fromDate", false), to = date(input.getFirst("toDate"), "toDate", false);
        if (from != null && to != null && to.isBefore(from)) throw ApartmentException.invalid("toDate", "Ngày cuối không được trước ngày đầu.");
        var result = changes.findAll((root, q, cb) -> {
            List<Predicate> filters = new ArrayList<>();
            if (residentId != null) filters.add(cb.equal(root.get("residentId"), residentId));
            if (householdId != null) filters.add(cb.or(cb.equal(root.get("fromHouseholdId"), householdId), cb.equal(root.get("toHouseholdId"), householdId)));
            if (type != null) filters.add(cb.equal(root.get("type"), type));
            if (from != null) filters.add(cb.greaterThanOrEqualTo(root.get("effectiveOn"), from));
            if (to != null) filters.add(cb.lessThanOrEqualTo(root.get("effectiveOn"), to));
            return cb.and(filters.toArray(Predicate[]::new));
        }, paging);
        var names = actors.displayNames(result.stream().map(ResidentChange::getRecordedBy).collect(Collectors.toSet()));
        var residentNames = residents.findAllById(result.stream().map(ResidentChange::getResidentId).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(Resident::getId, Resident::getFullName));
        var values = result.stream().map(r -> new ChangeView(r.getId().toString(), r.getOperationId(), r.getResidentId().toString(), residentNames.get(r.getResidentId()),
                r.getType().name(), r.getEffectiveOn(), id(r.getFromHouseholdId()), id(r.getToHouseholdId()), r.getRecordedBy().toString(),
                names.getOrDefault(r.getRecordedBy(), "Tài khoản"), r.getRecordedAt(), r.getReason(),
                r.getBeforeState() == null ? null : json.readTree(r.getBeforeState()), json.readTree(r.getAfterState()))).toList();
        return new ChangeView.Page(values, result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }
    private String hash(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException ex) { throw new IllegalStateException(ex); }
    }
    private String id(Long value) { return value == null ? null : value.toString(); }
    private ApartmentException stale() { return conflict("STALE_VERSION", "Dữ liệu đã thay đổi. Vui lòng tải lại trước khi tiếp tục."); }
    private ApartmentException notFound() { return new ApartmentException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Không tìm thấy hộ, căn hộ hoặc nhân khẩu."); }
    private ApartmentException conflict(String code, String message) { return new ApartmentException(HttpStatus.CONFLICT, code, message); }
}
