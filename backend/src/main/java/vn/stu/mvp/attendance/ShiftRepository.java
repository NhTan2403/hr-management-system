package vn.stu.mvp.attendance;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ShiftRepository extends JpaRepository<Shift, Long> {

    @Query("select s from Shift s where lower(s.code) like :kw escape '!' or lower(s.name) like :kw escape '!'")
    Page<Shift> search(@Param("kw") String keywordPattern, Pageable pageable);

    boolean existsByCodeIgnoreCase(String code);

    boolean existsByCodeIgnoreCaseAndIdNot(String code, Long id);

    /** Ca mặc định cho nhân viên chưa được gán ca: ca đầu tiên trong danh mục. */
    Optional<Shift> findFirstByOrderByIdAsc();
}
