package vn.stu.mvp.contract;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ContractRepository extends JpaRepository<Contract, Long>, JpaSpecificationExecutor<Contract> {

    boolean existsByContractNoIgnoreCase(String contractNo);

    boolean existsByPositionId(Long positionId);

    boolean existsByContractNoIgnoreCaseAndIdNot(String contractNo, Long id);

    Optional<Contract> findTopByContractNoStartingWithOrderByContractNoDesc(String prefix);

    List<Contract> findByUserIdOrderByStartDateDesc(Long userId);

    List<Contract> findByUserIdAndStatusOrderByStartDateDesc(Long userId, ContractStatus status);

    List<Contract> findByUserIdAndStatusInOrderByStartDateDesc(Long userId, Collection<ContractStatus> statuses);

    /** Hợp đồng đã hiệu lực mà lương chưa chép vào hồ sơ (kích hoạt trước ngày hiệu lực). */
    List<Contract> findByStatusAndAppliedAtIsNullAndStartDateLessThanEqualOrderByStartDateAsc(ContractStatus status,
                                                                                            LocalDate date);

    List<Contract> findByStatusAndEndDateBefore(ContractStatus status, LocalDate date);

    boolean existsByUserIdAndAppliedAtIsNotNull(Long userId);

    @Query("select distinct c.user.id from Contract c where c.appliedAt is not null and c.user.id in :ids")
    Set<Long> findUserIdsWithAppliedContract(@Param("ids") Collection<Long> ids);

    long countByStatus(ContractStatus status);

    long countByStatusAndType(ContractStatus status, ContractType type);

    long countByStatusAndEndDateBetween(ContractStatus status, LocalDate from, LocalDate to);

    @Modifying
    @Query("delete from Contract c where c.user.id = :userId")
    void deleteByUserId(@Param("userId") Long userId);
}
