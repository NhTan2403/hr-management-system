package vn.stu.mvp.attendance;

import java.util.Set;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.stu.mvp.attendance.ShiftDtos.ShiftRequest;
import vn.stu.mvp.attendance.ShiftDtos.ShiftResponse;
import vn.stu.mvp.common.BadRequestException;
import vn.stu.mvp.common.ConflictException;
import vn.stu.mvp.common.NotFoundException;
import vn.stu.mvp.common.PageResponse;
import vn.stu.mvp.common.Sorts;
import vn.stu.mvp.common.Texts;
import vn.stu.mvp.user.UserRepository;

/** Danh mục ca làm việc. Sửa ca chỉ ảnh hưởng các lần chấm công sau đó; ngày đã chấm giữ nguyên số liệu. */
@Service
public class ShiftService {

    private static final Set<String> SORTABLE = Set.of("id", "code", "name", "startTime", "createdAt");

    private final ShiftRepository repository;
    private final AttendanceRepository attendances;
    private final UserRepository users;

    public ShiftService(ShiftRepository repository, AttendanceRepository attendances, UserRepository users) {
        this.repository = repository;
        this.attendances = attendances;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public PageResponse<ShiftResponse> findAll(String keyword, Pageable pageable) {
        return PageResponse.from(repository.search(Texts.likePattern(keyword), Sorts.only(pageable, SORTABLE))
                .map(ShiftResponse::from));
    }

    @Transactional(readOnly = true)
    public ShiftResponse findById(Long id) {
        return ShiftResponse.from(get(id));
    }

    @Transactional
    public ShiftResponse create(ShiftRequest request) {
        if (repository.existsByCodeIgnoreCase(request.code().trim())) {
            throw new ConflictException("Mã ca " + request.code().trim().toUpperCase() + " đã có, hãy dùng mã khác");
        }
        Shift shift = new Shift();
        apply(shift, request);
        return ShiftResponse.from(repository.save(shift));
    }

    @Transactional
    public ShiftResponse update(Long id, ShiftRequest request) {
        Shift shift = get(id);
        if (repository.existsByCodeIgnoreCaseAndIdNot(request.code().trim(), id)) {
            throw new ConflictException("Mã ca " + request.code().trim().toUpperCase() + " đã có, hãy dùng mã khác");
        }
        apply(shift, request);
        return ShiftResponse.from(repository.saveAndFlush(shift));
    }

    @Transactional
    public void delete(Long id) {
        get(id);
        long assigned = users.countByShiftId(id);
        if (assigned > 0) {
            throw new BadRequestException("Ca đang là ca mặc định của " + assigned
                    + " nhân viên. Hãy chuyển họ sang ca khác trước khi xóa");
        }
        if (attendances.existsByShiftId(id)) {
            throw new BadRequestException("Ca đã có dữ liệu chấm công nên không xóa được; hãy sửa thông tin ca nếu cần");
        }
        repository.deleteById(id);
    }

    public Shift get(Long id) {
        return repository.findById(id).orElseThrow(() -> new NotFoundException("Không tìm thấy ca làm việc có id " + id));
    }

    private void apply(Shift shift, ShiftRequest request) {
        if (!request.endTime().isAfter(request.startTime())) {
            throw new BadRequestException("Giờ kết thúc phải sau giờ bắt đầu (ca không qua nửa đêm)");
        }
        long span = java.time.Duration.between(request.startTime(), request.endTime()).toMinutes();
        if (request.breakMinutes() >= span) {
            throw new BadRequestException("Thời gian nghỉ giữa ca phải ngắn hơn độ dài ca (" + span + " phút)");
        }
        shift.setCode(request.code().trim().toUpperCase());
        shift.setName(request.name().trim());
        shift.setStartTime(request.startTime().withSecond(0).withNano(0));
        shift.setEndTime(request.endTime().withSecond(0).withNano(0));
        shift.setBreakMinutes(request.breakMinutes());
        shift.setLateGraceMinutes(request.lateGraceMinutes());
    }
}
