package vn.stu.mvp.decision;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CareerDecisionRepository extends JpaRepository<CareerDecision, Long>, JpaSpecificationExecutor<CareerDecision> {

    boolean existsByDecisionNo(String decisionNo);

    boolean existsByUserIdAndTypeAndStatus(Long userId, DecisionType type, DecisionStatus status);

    long countByStatus(DecisionStatus status);

    List<CareerDecision> findByUserIdOrderByEffectiveDateDescIdDesc(Long userId);

    List<CareerDecision> findByUserIdAndStatusIn(Long userId, Collection<DecisionStatus> statuses);

    /** Quyết định đã duyệt tới ngày hiệu lực, chưa áp dụng (job hằng ngày). */
    List<CareerDecision> findByStatusAndEffectiveDateLessThanEqualOrderByEffectiveDateAscIdAsc(DecisionStatus status,
                                                                                              LocalDate date);

    /** Ngày hiệu lực của quyết định đã áp dụng gần nhất của một người. */
    @Query("select max(d.effectiveDate) from CareerDecision d where d.user.id = :userId and d.status = vn.stu.mvp.decision.DecisionStatus.APPLIED")
    Optional<LocalDate> lastAppliedDate(@Param("userId") Long userId);

    /** Số lớn nhất đã cấp trong năm (dạng QD2026-0012) để cấp số tiếp theo. */
    @Query("select max(d.decisionNo) from CareerDecision d where d.decisionNo like :prefix")
    Optional<String> maxNumber(@Param("prefix") String prefix);

    @Modifying
    @Query("delete from CareerDecision d where d.user.id = :userId")
    void deleteByUserId(@Param("userId") Long userId);

    @Modifying
    @Query("update CareerDecision d set d.reviewedBy = null where d.reviewedBy.id = :userId")
    void clearReviewer(@Param("userId") Long userId);

    /** Người này đã lập đề xuất cho người khác chưa (khi đó không xóa tài khoản được). */
    boolean existsByProposedByIdAndUserIdNot(Long proposerId, Long userId);

    boolean existsByOldDepartmentIdOrNewDepartmentId(Long oldId, Long newId);

    boolean existsByOldPositionIdOrNewPositionId(Long oldId, Long newId);
}
