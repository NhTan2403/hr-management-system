package vn.stu.mvp.leave;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.stu.mvp.common.BadRequestException;
import vn.stu.mvp.common.ConflictException;
import vn.stu.mvp.common.NotFoundException;
import vn.stu.mvp.common.PageResponse;
import vn.stu.mvp.common.Sorts;
import vn.stu.mvp.common.Texts;
import vn.stu.mvp.leave.LeaveDtos.LeaveCreateRequest;
import vn.stu.mvp.leave.LeaveDtos.LeaveResponse;
import vn.stu.mvp.leave.LeaveDtos.MySummary;
import vn.stu.mvp.leave.LeaveRequest.Status;
import vn.stu.mvp.user.UserRepository;

@Service
public class LeaveService {

    private static final Set<String> SORTABLE = Set.of("id", "startDate", "endDate", "status", "type", "createdAt");
    /** Một đơn tối đa 30 ngày; nghỉ dài hơn thì làm việc trực tiếp với phòng nhân sự. */
    private static final long MAX_DAYS = 30;

    private final LeaveRequestRepository repository;
    private final UserRepository users;

    public LeaveService(LeaveRequestRepository repository, UserRepository users) {
        this.repository = repository;
        this.users = users;
    }

    // ----- Phía nhân viên: chỉ thấy và thao tác trên đơn của mình -----

    @Transactional(readOnly = true)
    public PageResponse<LeaveResponse> mine(Long userId, Pageable pageable) {
        return PageResponse.from(repository.findByUserId(userId, Sorts.only(pageable, SORTABLE)).map(LeaveResponse::from));
    }

    @Transactional(readOnly = true)
    public MySummary mySummary(Long userId) {
        return new MySummary(repository.countByUserIdAndStatus(userId, Status.PENDING),
                repository.countByUserIdAndStatus(userId, Status.APPROVED),
                repository.countByUserIdAndStatus(userId, Status.REJECTED));
    }

    @Transactional
    public LeaveResponse create(Long userId, LeaveCreateRequest request) {
        LocalDate start = request.startDate();
        LocalDate end = request.endDate();
        if (end.isBefore(start)) {
            throw new BadRequestException("Ngày kết thúc phải sau hoặc bằng ngày bắt đầu");
        }
        if (start.isBefore(LocalDate.now())) {
            throw new BadRequestException("Không thể xin nghỉ cho ngày đã qua");
        }
        if (java.time.temporal.ChronoUnit.DAYS.between(start, end) + 1 > MAX_DAYS) {
            throw new BadRequestException("Mỗi đơn chỉ xin nghỉ tối đa " + MAX_DAYS + " ngày");
        }
        if (repository.overlaps(userId, start, end)) {
            throw new ConflictException("Bạn đã có đơn nghỉ trùng khoảng ngày này");
        }
        LeaveRequest leave = new LeaveRequest();
        leave.setUser(users.getReferenceById(userId));
        leave.setType(request.type());
        leave.setStartDate(start);
        leave.setEndDate(end);
        leave.setReason(request.reason().trim());
        return LeaveResponse.from(repository.save(leave));
    }

    /** Rút lại đơn của chính mình khi đơn còn chờ duyệt. */
    @Transactional
    public void cancel(Long userId, Long id) {
        LeaveRequest leave = get(id);
        // Đơn của người khác cũng báo "không tìm thấy" để không lộ việc đơn đó tồn tại
        if (!leave.getUser().getId().equals(userId)) {
            throw new NotFoundException("Không tìm thấy đơn nghỉ có id " + id);
        }
        if (leave.getStatus() != Status.PENDING) {
            throw new BadRequestException("Chỉ rút được đơn đang chờ duyệt");
        }
        repository.delete(leave);
    }

    // ----- Phía quản trị: xem tất cả và duyệt -----

    @Transactional(readOnly = true)
    public PageResponse<LeaveResponse> findAll(Status status, String keyword, Pageable pageable) {
        return PageResponse.from(repository.search(status, Texts.likePattern(keyword), Sorts.only(pageable, SORTABLE))
                .map(LeaveResponse::from));
    }

    @Transactional(readOnly = true)
    public LeaveResponse findById(Long id) {
        return LeaveResponse.from(get(id));
    }

    @Transactional
    public LeaveResponse review(Long id, Long reviewerId, boolean approve, String note) {
        LeaveRequest leave = get(id);
        if (leave.getStatus() != Status.PENDING) {
            throw new BadRequestException("Đơn này đã được xử lý");
        }
        if (leave.getUser().getId().equals(reviewerId)) {
            throw new BadRequestException("Không thể tự duyệt đơn của chính mình");
        }
        leave.setStatus(approve ? Status.APPROVED : Status.REJECTED);
        leave.setReviewNote(Texts.trimToNull(note));
        leave.setReviewedBy(users.getReferenceById(reviewerId));
        leave.setReviewedAt(Instant.now());
        return LeaveResponse.from(leave);
    }

    private LeaveRequest get(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy đơn nghỉ có id " + id));
    }
}
