package vn.stu.mvp.announcement;

import jakarta.persistence.criteria.Predicate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.stu.mvp.announcement.AnnouncementDtos.AnnouncementRequest;
import vn.stu.mvp.announcement.AnnouncementDtos.AnnouncementResponse;
import vn.stu.mvp.announcement.AnnouncementDtos.Reader;
import vn.stu.mvp.announcement.AnnouncementDtos.Reads;
import vn.stu.mvp.announcement.AnnouncementDtos.Status;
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
 * Nội quy, chính sách, thông báo (DESIGN_V3 – M9). Phòng nhân sự đăng / sửa / gỡ / xóa, ghim; mọi người xem bài đã công bố
 * và xác nhận đã đọc. Nội quy, chính sách phải có ngày hiệu lực; sửa tiêu đề / nội dung của nội quy, chính sách đã công bố
 * thì xóa các xác nhận cũ để mọi người đọc lại bản mới.
 */
@Service
public class AnnouncementService {

    private static final Set<String> SORTABLE = Set.of("id", "publishedAt", "createdAt", "updatedAt", "title");

    public record Filter(AnnouncementCategory category, Status status, String keyword) {
    }

    private final AnnouncementRepository repository;
    private final AnnouncementReadRepository reads;
    private final UserRepository users;

    public AnnouncementService(AnnouncementRepository repository, AnnouncementReadRepository reads, UserRepository users) {
        this.repository = repository;
        this.reads = reads;
        this.users = users;
    }

    static LocalDateTime now() {
        return LocalDateTime.now(ContractService.ZONE);
    }

    // ---------- Phòng nhân sự ----------

    @Transactional(readOnly = true)
    public PageResponse<AnnouncementResponse> findAll(Filter f, Pageable pageable) {
        LocalDateTime now = now();
        Page<Announcement> page = repository.findAll(spec(f, now, false), Sorts.only(pageable, SORTABLE));
        Map<Long, Long> counts = readCounts(page.getContent());
        long audience = audience().size();
        return PageResponse.from(page.map(a -> AnnouncementResponse.from(a, now, counts.getOrDefault(a.getId(), 0L), audience, null)));
    }

    @Transactional(readOnly = true)
    public AnnouncementResponse findById(Long id) {
        Announcement a = get(id);
        return AnnouncementResponse.from(a, now(), readCounts(List.of(a)).getOrDefault(id, 0L), (long) audience().size(), null);
    }

    @Transactional(readOnly = true)
    public Reads readers(Long id) {
        get(id);
        List<Reader> read = new ArrayList<>();
        Set<Long> readIds = new HashSet<>();
        for (AnnouncementRead r : reads.findByAnnouncementIdOrderByReadAtDesc(id)) {
            read.add(Reader.of(r.getUser(), r.getReadAt()));
            readIds.add(r.getUser().getId());
        }
        List<Reader> unread = audience().stream().filter(u -> !readIds.contains(u.getId()))
                .sorted(Comparator.comparing(User::getName)).map(u -> Reader.of(u, null)).toList();
        return new Reads(read, unread);
    }

    @Transactional
    public AnnouncementResponse create(AnnouncementRequest req, Long callerId) {
        Announcement a = new Announcement();
        a.setCreatedBy(users.getReferenceById(callerId));
        apply(a, req);
        return AnnouncementResponse.from(repository.save(a), now(), 0L, (long) audience().size(), null);
    }

    @Transactional
    public AnnouncementResponse update(Long id, AnnouncementRequest req) {
        Announcement a = get(id);
        boolean wasPublished = a.isPublishedAt(now());
        String oldTitle = a.getTitle();
        String oldContent = a.getContent();
        apply(a, req);
        boolean changed = !Objects.equals(oldTitle, a.getTitle()) || !Objects.equals(oldContent, a.getContent());
        if (wasPublished && changed && a.getCategory() != AnnouncementCategory.NOTICE) {
            reads.deleteByAnnouncementId(id);
        }
        repository.saveAndFlush(a);
        return findById(id);
    }

    @Transactional
    public void delete(Long id) {
        get(id);
        reads.deleteByAnnouncementId(id);
        repository.deleteById(id);
    }

    private void apply(Announcement a, AnnouncementRequest req) {
        if (req.category() != AnnouncementCategory.NOTICE && req.effectiveDate() == null) {
            throw new BadRequestException("Nội quy, chính sách phải có ngày hiệu lực");
        }
        if (req.publishedAt() != null && req.effectiveDate() != null
                && req.effectiveDate().isBefore(req.publishedAt().toLocalDate())
                && !Objects.equals(req.effectiveDate(), a.getEffectiveDate())) {
            throw new BadRequestException("Ngày hiệu lực không được trước ngày công bố");
        }
        a.setTitle(req.title().trim());
        a.setContent(req.content().trim());
        a.setCategory(req.category());
        a.setPinned(req.pinned());
        a.setPublishedAt(req.publishedAt());
        a.setEffectiveDate(req.effectiveDate());
    }

    // ---------- Nhân viên ----------

    @Transactional(readOnly = true)
    public List<AnnouncementResponse> published(Long userId, AnnouncementCategory category) {
        LocalDateTime now = now();
        List<Announcement> list = repository.findAll(spec(new Filter(category, Status.PUBLISHED, null), now, true),
                Sort.by(Sort.Order.desc("pinned"), Sort.Order.desc("publishedAt"), Sort.Order.desc("id")));
        Set<Long> read = list.isEmpty() ? Set.of()
                : new HashSet<>(reads.readIds(userId, list.stream().map(Announcement::getId).toList()));
        return list.stream().map(a -> AnnouncementResponse.from(a, now, null, null, read.contains(a.getId()))).toList();
    }

    @Transactional(readOnly = true)
    public AnnouncementResponse publishedOne(Long userId, Long id) {
        LocalDateTime now = now();
        Announcement a = repository.findById(id).filter(x -> x.isPublishedAt(now))
                .orElseThrow(() -> new NotFoundException("Không tìm thấy bài đăng có id " + id));
        return AnnouncementResponse.from(a, now, null, null, reads.findByAnnouncementIdAndUserId(id, userId).isPresent());
    }

    /** Xác nhận đã đọc; gọi lại nhiều lần không sao. */
    @Transactional
    public void markRead(Long userId, Long id) {
        LocalDateTime now = now();
        Announcement a = repository.findById(id).filter(x -> x.isPublishedAt(now))
                .orElseThrow(() -> new NotFoundException("Không tìm thấy bài đăng có id " + id));
        if (reads.findByAnnouncementIdAndUserId(id, userId).isEmpty()) {
            reads.save(new AnnouncementRead(a, users.getReferenceById(userId), now));
        }
    }

    // ---------- Chung ----------

    /** Nhân viên đang làm việc (có mã nhân viên hoặc phòng ban), không tính tài khoản hệ thống. */
    private List<User> audience() {
        return users.findAll().stream()
                .filter(u -> u.getStatus() != EmployeeStatus.RESIGNED && (u.getEmployeeCode() != null || u.getDepartment() != null))
                .toList();
    }

    private Map<Long, Long> readCounts(List<Announcement> list) {
        Map<Long, Long> map = new HashMap<>();
        if (list.isEmpty()) return map;
        for (Object[] row : reads.countByAnnouncement(list.stream().map(Announcement::getId).toList())) {
            map.put((Long) row[0], ((Number) row[1]).longValue());
        }
        return map;
    }

    private static Specification<Announcement> spec(Filter f, LocalDateTime now, boolean publishedOnly) {
        String kw = Texts.likePattern(f.keyword());
        Status status = publishedOnly ? Status.PUBLISHED : f.status();
        return (root, query, cb) -> {
            List<Predicate> and = new ArrayList<>();
            if (f.category() != null) and.add(cb.equal(root.get("category"), f.category()));
            if (status == Status.DRAFT) and.add(cb.isNull(root.get("publishedAt")));
            if (status == Status.SCHEDULED) and.add(cb.greaterThan(root.get("publishedAt"), now));
            if (status == Status.PUBLISHED) and.add(cb.lessThanOrEqualTo(root.get("publishedAt"), now));
            and.add(cb.or(cb.like(cb.lower(root.get("title")), kw, '!'), cb.like(cb.lower(root.get("content")), kw, '!')));
            return cb.and(and.toArray(Predicate[]::new));
        };
    }

    private Announcement get(Long id) {
        return repository.findById(id).orElseThrow(() -> new NotFoundException("Không tìm thấy bài đăng có id " + id));
    }
}
