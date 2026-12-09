package vn.stu.mvp.attendance;

import java.time.LocalDate;
import java.util.Set;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.stu.mvp.attendance.ShiftDtos.HolidayRequest;
import vn.stu.mvp.attendance.ShiftDtos.HolidayResponse;
import vn.stu.mvp.common.ConflictException;
import vn.stu.mvp.common.NotFoundException;
import vn.stu.mvp.common.PageResponse;
import vn.stu.mvp.common.Sorts;

/**
 * Danh mục ngày lễ (gồm cả ngày nghỉ bù). Đơn nghỉ đã gửi giữ số ngày đã tính lúc gửi;
 * thêm / xóa ngày lễ chỉ ảnh hưởng đơn gửi sau và bảng công.
 */
@Service
public class HolidayService {

    private static final Set<String> SORTABLE = Set.of("id", "holidayDate", "name");

    private final HolidayRepository repository;

    public HolidayService(HolidayRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public PageResponse<HolidayResponse> findAll(Integer year, Pageable pageable) {
        int y = year == null ? vn.stu.mvp.contract.ContractService.today().getYear() : year;
        return PageResponse.from(repository.findByHolidayDateBetween(LocalDate.of(y, 1, 1), LocalDate.of(y, 12, 31),
                Sorts.only(pageable, SORTABLE)).map(HolidayResponse::from));
    }

    @Transactional(readOnly = true)
    public HolidayResponse findById(Long id) {
        return HolidayResponse.from(get(id));
    }

    @Transactional
    public HolidayResponse create(HolidayRequest request) {
        if (repository.existsByHolidayDate(request.holidayDate())) throw duplicate(request.holidayDate());
        Holiday h = new Holiday();
        h.setHolidayDate(request.holidayDate());
        h.setName(request.name().trim());
        return HolidayResponse.from(repository.save(h));
    }

    @Transactional
    public HolidayResponse update(Long id, HolidayRequest request) {
        Holiday h = get(id);
        if (repository.existsByHolidayDateAndIdNot(request.holidayDate(), id)) throw duplicate(request.holidayDate());
        h.setHolidayDate(request.holidayDate());
        h.setName(request.name().trim());
        return HolidayResponse.from(repository.saveAndFlush(h));
    }

    @Transactional
    public void delete(Long id) {
        repository.delete(get(id));
    }

    private Holiday get(Long id) {
        return repository.findById(id).orElseThrow(() -> new NotFoundException("Không tìm thấy ngày lễ có id " + id));
    }

    private static ConflictException duplicate(LocalDate date) {
        return new ConflictException("Ngày " + date.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                + " đã có trong danh mục ngày lễ");
    }
}
