package vn.stu.mvp.profile;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.stu.mvp.common.BadRequestException;
import vn.stu.mvp.common.NotFoundException;
import vn.stu.mvp.common.Texts;
import vn.stu.mvp.common.ValidationException;
import vn.stu.mvp.user.User;

/**
 * Năm bảng con của hồ sơ nhân viên dùng chung một cách làm: xem danh sách, thêm, sửa, xóa theo người.
 * Mỗi loại khai báo một {@link Kind}: tên trên đường dẫn, kiểu dữ liệu gửi lên và cách chép vào entity.
 */
@Service
public class ProfileItemService {

    private final Map<String, Kind<?, ?>> kinds = new LinkedHashMap<>();
    private final ObjectMapper objectMapper;
    private final Validator validator;

    public ProfileItemService(BankAccountRepository banks, EducationRepository educations,
                              WorkHistoryRepository histories, DependentRepository dependents,
                              EmergencyContactRepository contacts, ObjectMapper objectMapper, Validator validator) {
        this.objectMapper = objectMapper;
        this.validator = validator;
        register(new Kind<>("bank-accounts", "tài khoản ngân hàng", banks, BankAccountRequest.class, BankAccount::new,
                banks::findByUserIdOrderByIdAsc, banks::deleteByUserId, (e, r) -> {
                    e.setBankName(r.bankName().trim());
                    e.setAccountNumber(r.accountNumber().trim());
                    e.setAccountHolder(Texts.trimToNull(r.accountHolder()));
                    e.setBranch(Texts.trimToNull(r.branch()));
                    e.setPrimary(Boolean.TRUE.equals(r.primary()));
                }, e -> view(e, "bankName", e.getBankName(), "accountNumber", e.getAccountNumber(),
                        "accountHolder", e.getAccountHolder(), "branch", e.getBranch(), "primary", e.isPrimary())));
        register(new Kind<>("educations", "học vấn", educations, EducationRequest.class, Education::new,
                educations::findByUserIdOrderByIdAsc, educations::deleteByUserId, (e, r) -> {
                    if (r.fromYear() != null && r.toYear() != null && r.fromYear() > r.toYear()) {
                        throw new BadRequestException("Năm bắt đầu phải trước hoặc bằng năm kết thúc");
                    }
                    e.setSchool(r.school().trim());
                    e.setMajor(Texts.trimToNull(r.major()));
                    e.setDegree(Texts.trimToNull(r.degree()));
                    e.setFromYear(r.fromYear());
                    e.setToYear(r.toYear());
                }, e -> view(e, "school", e.getSchool(), "major", e.getMajor(), "degree", e.getDegree(),
                        "fromYear", e.getFromYear(), "toYear", e.getToYear())));
        register(new Kind<>("work-histories", "lịch sử làm việc", histories, WorkHistoryRequest.class,
                WorkHistory::new, histories::findByUserIdOrderByIdAsc, histories::deleteByUserId, (e, r) -> {
                    if (r.fromDate() != null && r.toDate() != null && r.fromDate().isAfter(r.toDate())) {
                        throw new BadRequestException("Ngày bắt đầu phải trước hoặc bằng ngày kết thúc");
                    }
                    e.setCompanyName(r.companyName().trim());
                    e.setPosition(Texts.trimToNull(r.position()));
                    e.setFromDate(r.fromDate());
                    e.setToDate(r.toDate());
                    e.setDescription(Texts.trimToNull(r.description()));
                }, e -> view(e, "companyName", e.getCompanyName(), "position", e.getPosition(),
                        "fromDate", e.getFromDate(), "toDate", e.getToDate(), "description", e.getDescription())));
        register(new Kind<>("dependents", "người phụ thuộc", dependents, DependentRequest.class, Dependent::new,
                dependents::findByUserIdOrderByIdAsc, dependents::deleteByUserId, (e, r) -> {
                    e.setFullName(r.fullName().trim());
                    e.setRelationship(r.relationship().trim());
                    e.setDateOfBirth(r.dateOfBirth());
                    e.setIdNumber(Texts.trimToNull(r.idNumber()));
                    e.setTaxDeduction(Boolean.TRUE.equals(r.taxDeduction()));
                }, e -> view(e, "fullName", e.getFullName(), "relationship", e.getRelationship(),
                        "dateOfBirth", e.getDateOfBirth(), "idNumber", e.getIdNumber(), "taxDeduction", e.isTaxDeduction())));
        register(new Kind<>("emergency-contacts", "liên hệ khẩn cấp", contacts, EmergencyContactRequest.class,
                EmergencyContact::new, contacts::findByUserIdOrderByIdAsc, contacts::deleteByUserId, (e, r) -> {
                    e.setFullName(r.fullName().trim());
                    e.setRelationship(Texts.trimToNull(r.relationship()));
                    e.setPhone(r.phone().trim());
                    e.setAddress(Texts.trimToNull(r.address()));
                }, e -> view(e, "fullName", e.getFullName(), "relationship", e.getRelationship(),
                        "phone", e.getPhone(), "address", e.getAddress())));
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> list(User owner, String kind) {
        return kind(kind).listOf(owner.getId());
    }

    @Transactional
    public Map<String, Object> create(User owner, String kind, JsonNode body) {
        return kind(kind).create(owner, body);
    }

    @Transactional
    public Map<String, Object> update(User owner, String kind, Long itemId, JsonNode body) {
        return kind(kind).update(owner, itemId, body);
    }

    @Transactional
    public void delete(User owner, String kind, Long itemId) {
        kind(kind).delete(owner, itemId);
    }

    /** Xóa mọi bảng con của một người (khi xóa nhân viên). */
    @Transactional
    public void deleteAllOf(Long userId) {
        kinds.values().forEach(k -> k.deleteByUser.accept(userId));
    }

    private Kind<?, ?> kind(String name) {
        Kind<?, ?> kind = kinds.get(name);
        if (kind == null) throw new NotFoundException("Không có mục hồ sơ \"" + name + "\"");
        return kind;
    }

    private void register(Kind<?, ?> kind) {
        kinds.put(kind.path, kind);
    }

    private static Map<String, Object> view(ProfileItem item, Object... pairs) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", item.getId());
        for (int i = 0; i < pairs.length; i += 2) map.put((String) pairs[i], pairs[i + 1]);
        return map;
    }

    private final class Kind<E extends ProfileItem, R> {
        final String path;
        final String label;
        final JpaRepository<E, Long> repository;
        final Class<R> requestType;
        final Supplier<E> factory;
        final Function<Long, List<E>> listByUser;
        final java.util.function.Consumer<Long> deleteByUser;
        final BiConsumer<E, R> apply;
        final Function<E, Map<String, Object>> view;

        Kind(String path, String label, JpaRepository<E, Long> repository, Class<R> requestType, Supplier<E> factory,
             Function<Long, List<E>> listByUser, java.util.function.Consumer<Long> deleteByUser,
             BiConsumer<E, R> apply, Function<E, Map<String, Object>> view) {
            this.path = path;
            this.label = label;
            this.repository = repository;
            this.requestType = requestType;
            this.factory = factory;
            this.listByUser = listByUser;
            this.deleteByUser = deleteByUser;
            this.apply = apply;
            this.view = view;
        }

        List<Map<String, Object>> listOf(Long userId) {
            return listByUser.apply(userId).stream().map(view).toList();
        }

        Map<String, Object> create(User owner, JsonNode body) {
            E item = factory.get();
            item.setUser(owner);
            apply.accept(item, read(body));
            return view.apply(repository.save(item));
        }

        Map<String, Object> update(User owner, Long itemId, JsonNode body) {
            E item = find(owner, itemId);
            apply.accept(item, read(body));
            return view.apply(repository.saveAndFlush(item));
        }

        void delete(User owner, Long itemId) {
            repository.delete(find(owner, itemId));
        }

        /** Dòng của người khác cũng báo "không tìm thấy" để không lộ dữ liệu. */
        private E find(User owner, Long itemId) {
            return repository.findById(itemId)
                    .filter(e -> e.getUser().getId().equals(owner.getId()))
                    .orElseThrow(() -> new NotFoundException("Không tìm thấy " + label + " có id " + itemId));
        }

        private R read(JsonNode body) {
            R request;
            try {
                request = objectMapper.treeToValue(body, requestType);
            } catch (RuntimeException e) {
                throw new BadRequestException("Dữ liệu gửi lên không đúng định dạng");
            }
            Map<String, String> errors = new LinkedHashMap<>();
            for (ConstraintViolation<R> v : validator.validate(request)) {
                errors.putIfAbsent(v.getPropertyPath().toString(), v.getMessage());
            }
            if (!errors.isEmpty()) throw new ValidationException(errors);
            return request;
        }
    }
}
