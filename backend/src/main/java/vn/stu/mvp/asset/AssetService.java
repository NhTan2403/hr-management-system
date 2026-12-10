package vn.stu.mvp.asset;

import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Subquery;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.stu.mvp.asset.AssetDtos.AssetRequest;
import vn.stu.mvp.asset.AssetDtos.AssetResponse;
import vn.stu.mvp.asset.AssetDtos.AssignRequest;
import vn.stu.mvp.asset.AssetDtos.AssignmentResponse;
import vn.stu.mvp.asset.AssetDtos.ReturnRequest;
import vn.stu.mvp.asset.AssetDtos.Summary;
import vn.stu.mvp.common.BadRequestException;
import vn.stu.mvp.common.NotFoundException;
import vn.stu.mvp.common.PageResponse;
import vn.stu.mvp.common.Sorts;
import vn.stu.mvp.common.Texts;
import vn.stu.mvp.contract.ContractService;
import vn.stu.mvp.user.EmployeeStatus;
import vn.stu.mvp.user.User;
import vn.stu.mvp.user.UserRepository;

/**
 * Tài sản cấp phát (DESIGN_V3 – M11). Chỉ cấp tài sản đang trong kho (AVAILABLE) cho người đang làm việc; cấp thì
 * chuyển ASSIGNED, thu hồi thì theo tình trạng: tốt về kho, hỏng, mất. Mỗi tài sản tại một thời điểm chỉ một người giữ.
 * Nhân viên còn giữ tài sản thì không cho nghỉ việc (UserService).
 */
@Service
public class AssetService {

    private static final Set<String> SORTABLE = Set.of("id", "code", "name", "category", "purchaseDate", "value", "status", "createdAt");

    public record Filter(AssetStatus status, String category, String keyword, Long userId) {
    }

    private final AssetRepository repository;
    private final AssetAssignmentRepository assignments;
    private final UserRepository users;

    public AssetService(AssetRepository repository, AssetAssignmentRepository assignments, UserRepository users) {
        this.repository = repository;
        this.assignments = assignments;
        this.users = users;
    }

    // ---------- Đọc ----------

    @Transactional(readOnly = true)
    public PageResponse<AssetResponse> findAll(Filter f, Pageable pageable) {
        Page<Asset> page = repository.findAll(spec(f), Sorts.only(pageable, SORTABLE));
        Map<Long, AssetAssignment> open = page.isEmpty() ? Map.of()
                : assignments.openFor(page.map(Asset::getId).toList()).stream()
                        .collect(Collectors.toMap(x -> x.getAsset().getId(), Function.identity()));
        return PageResponse.from(page.map(a -> AssetResponse.from(a, open.get(a.getId()))));
    }

    @Transactional(readOnly = true)
    public Summary summary() {
        Map<AssetStatus, Long> byStatus = new EnumMap<>(AssetStatus.class);
        for (AssetStatus s : AssetStatus.values()) byStatus.put(s, 0L);
        long total = 0, value = 0, assignedValue = 0;
        Set<String> categories = new TreeSet<>();
        for (Asset a : repository.findAll()) {
            total++;
            byStatus.merge(a.getStatus(), 1L, Long::sum);
            if (a.getStatus() == AssetStatus.AVAILABLE || a.getStatus() == AssetStatus.ASSIGNED) value += a.getValue();
            if (a.getStatus() == AssetStatus.ASSIGNED) assignedValue += a.getValue();
            categories.add(a.getCategory());
        }
        return new Summary(total, byStatus, value, assignedValue, List.copyOf(categories));
    }

    @Transactional(readOnly = true)
    public AssetResponse findById(Long id) {
        Asset a = get(id);
        return AssetResponse.from(a, assignments.findByAssetIdAndReturnedDateIsNull(id).orElse(null));
    }

    @Transactional(readOnly = true)
    public List<AssignmentResponse> history(Long assetId) {
        get(assetId);
        return assignments.findByAssetIdOrderByAssignedDateDescIdDesc(assetId).stream().map(AssignmentResponse::from).toList();
    }

    /** Tài sản một người đã / đang giữ: đang giữ lên trước. Dùng cho tab hồ sơ và "Của tôi". */
    @Transactional(readOnly = true)
    public List<AssignmentResponse> ofUser(Long userId) {
        return assignments.findByUserIdOrderByAssignedDateDescIdDesc(userId).stream()
                .sorted((x, y) -> Boolean.compare(y.isOpen(), x.isOpen()))
                .map(AssignmentResponse::from).toList();
    }

    // ---------- Ghi ----------

    @Transactional
    public AssetResponse create(AssetRequest req) {
        Asset a = new Asset();
        a.setStatus(AssetStatus.AVAILABLE);
        apply(a, req);
        return AssetResponse.from(repository.save(a), null);
    }

    @Transactional
    public AssetResponse update(Long id, AssetRequest req) {
        Asset a = repository.findForUpdate(id).orElseThrow(() -> notFound(id));
        apply(a, req);
        repository.saveAndFlush(a);
        return findById(id);
    }

    @Transactional
    public void delete(Long id) {
        Asset a = get(id);
        if (a.getStatus() == AssetStatus.ASSIGNED) {
            throw new BadRequestException("Tài sản đang cấp cho nhân viên, hãy thu hồi trước khi xóa");
        }
        if (assignments.existsByAssetId(id)) {
            throw new BadRequestException("Tài sản đã có lịch sử cấp phát nên không xóa được; nếu đã thanh lý, hãy ghi vào ghi chú "
                    + "và chuyển tình trạng sang Hỏng hoặc Mất");
        }
        repository.delete(a);
    }

    @Transactional
    public AssignmentResponse assign(Long id, AssignRequest req, Long callerId) {
        Asset a = repository.findForUpdate(id).orElseThrow(() -> notFound(id));
        if (a.getStatus() != AssetStatus.AVAILABLE) {
            throw new BadRequestException("Chỉ cấp được tài sản đang trong kho; tài sản " + a.getCode() + " đang ở tình trạng "
                    + label(a.getStatus()));
        }
        User user = users.findById(req.userId()).orElseThrow(() -> new NotFoundException("Không tìm thấy nhân viên có id " + req.userId()));
        if (user.getStatus() == EmployeeStatus.RESIGNED) {
            throw new BadRequestException(user.getName() + " đã nghỉ việc, không cấp tài sản được");
        }
        LocalDate date = req.assignedDate();
        if (date.isAfter(ContractService.today())) throw new BadRequestException("Ngày cấp không được sau hôm nay");
        if (a.getPurchaseDate() != null && date.isBefore(a.getPurchaseDate())) {
            throw new BadRequestException("Ngày cấp không được trước ngày mua tài sản");
        }
        if (user.getStartDate() != null && date.isBefore(user.getStartDate())) {
            throw new BadRequestException("Ngày cấp không được trước ngày " + user.getName() + " bắt đầu làm việc");
        }
        for (AssetAssignment old : assignments.findByAssetIdOrderByAssignedDateDescIdDesc(id)) {
            if (old.getReturnedDate() != null && date.isBefore(old.getReturnedDate())) {
                throw new BadRequestException("Ngày cấp không được trước lần thu hồi gần nhất (" + old.getReturnedDate() + ")");
            }
        }
        AssetAssignment x = new AssetAssignment();
        x.setAsset(a);
        x.setUser(user);
        x.setAssignedDate(date);
        x.setNote(Texts.trimToNull(req.note()));
        x.setAssignedBy(users.getReferenceById(callerId));
        a.setStatus(AssetStatus.ASSIGNED);
        repository.save(a);
        return AssignmentResponse.from(assignments.saveAndFlush(x));
    }

    @Transactional
    public AssignmentResponse giveBack(Long id, ReturnRequest req) {
        Asset a = repository.findForUpdate(id).orElseThrow(() -> notFound(id));
        AssetAssignment x = assignments.findByAssetIdAndReturnedDateIsNull(id)
                .orElseThrow(() -> new BadRequestException("Tài sản " + a.getCode() + " không đang cấp cho ai"));
        LocalDate date = req.returnedDate();
        if (date.isAfter(ContractService.today())) throw new BadRequestException("Ngày thu hồi không được sau hôm nay");
        if (date.isBefore(x.getAssignedDate())) throw new BadRequestException("Ngày thu hồi không được trước ngày cấp");
        x.setReturnedDate(date);
        x.setReturnCondition(req.condition());
        String note = Texts.trimToNull(req.note());
        if (note != null) {
            String all = (x.getNote() == null ? "" : x.getNote() + "\n") + "Thu hồi: " + note;
            x.setNote(all.length() > 500 ? all.substring(0, 500) : all);
        }
        a.setStatus(req.condition().toStatus());
        repository.save(a);
        return AssignmentResponse.from(assignments.saveAndFlush(x));
    }

    private void apply(Asset a, AssetRequest req) {
        String code = req.code().trim().toUpperCase(Locale.ROOT);
        boolean taken = a.getId() == null ? repository.existsByCodeIgnoreCase(code) : repository.existsByCodeIgnoreCaseAndIdNot(code, a.getId());
        if (taken) throw new BadRequestException("Mã tài sản " + code + " đã tồn tại");
        if (req.purchaseDate() != null && req.purchaseDate().isAfter(ContractService.today())) {
            throw new BadRequestException("Ngày mua không được sau hôm nay");
        }
        if (req.status() != null && req.status() != a.getStatus()) {
            if (req.status() == AssetStatus.ASSIGNED) {
                throw new BadRequestException("Dùng chức năng Cấp phát để giao tài sản cho nhân viên");
            }
            if (a.getStatus() == AssetStatus.ASSIGNED) {
                throw new BadRequestException("Tài sản đang cấp cho nhân viên, hãy thu hồi trước khi đổi tình trạng");
            }
            a.setStatus(req.status());
        }
        a.setCode(code);
        a.setName(req.name().trim());
        a.setCategory(req.category().trim());
        a.setSerialNo(Texts.trimToNull(req.serialNo()));
        a.setPurchaseDate(req.purchaseDate());
        a.setValue(req.value());
        a.setNote(Texts.trimToNull(req.note()));
    }

    private Specification<Asset> spec(Filter f) {
        String kw = Texts.likePattern(f.keyword());
        return (root, query, cb) -> {
            List<Predicate> and = new ArrayList<>();
            if (f.status() != null) and.add(cb.equal(root.get("status"), f.status()));
            if (Texts.trimToNull(f.category()) != null) and.add(cb.equal(root.get("category"), f.category().trim()));
            // Tìm theo mã, tên, serial hoặc tên / mã người đang giữ
            Subquery<Long> holder = query.subquery(Long.class);
            var x = holder.from(AssetAssignment.class);
            var u = x.join("user");
            holder.select(x.get("asset").get("id")).where(cb.isNull(x.get("returnedDate")),
                    cb.or(cb.like(cb.lower(u.get("name")), kw, '!'), cb.like(cb.lower(cb.coalesce(u.get("employeeCode"), "")), kw, '!')));
            and.add(cb.or(cb.like(cb.lower(root.get("code")), kw, '!'), cb.like(cb.lower(root.get("name")), kw, '!'),
                    cb.like(cb.lower(cb.coalesce(root.get("serialNo"), "")), kw, '!'),
                    Texts.trimToNull(f.keyword()) == null ? cb.conjunction() : root.get("id").in(holder)));
            if (f.userId() != null) {
                Subquery<Long> mine = query.subquery(Long.class);
                var y = mine.from(AssetAssignment.class);
                mine.select(y.get("asset").get("id")).where(cb.isNull(y.get("returnedDate")), cb.equal(y.get("user").get("id"), f.userId()));
                and.add(root.get("id").in(mine));
            }
            return cb.and(and.toArray(Predicate[]::new));
        };
    }

    private static String label(AssetStatus s) {
        return switch (s) {
            case AVAILABLE -> "trong kho";
            case ASSIGNED -> "đang cấp";
            case BROKEN -> "hỏng";
            case LOST -> "mất";
        };
    }

    private Asset get(Long id) {
        return repository.findById(id).orElseThrow(() -> notFound(id));
    }

    private static NotFoundException notFound(Long id) {
        return new NotFoundException("Không tìm thấy tài sản có id " + id);
    }
}
