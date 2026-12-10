package vn.stu.mvp.asset;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AssetAssignmentRepository extends JpaRepository<AssetAssignment, Long> {

    List<AssetAssignment> findByAssetIdOrderByAssignedDateDescIdDesc(Long assetId);

    List<AssetAssignment> findByUserIdOrderByAssignedDateDescIdDesc(Long userId);

    Optional<AssetAssignment> findByAssetIdAndReturnedDateIsNull(Long assetId);

    List<AssetAssignment> findByUserIdAndReturnedDateIsNull(Long userId);

    @Query("select x from AssetAssignment x where x.returnedDate is null and x.asset.id in :assetIds")
    List<AssetAssignment> openFor(@Param("assetIds") Collection<Long> assetIds);

    boolean existsByAssetId(Long assetId);

    @Modifying
    @Query("delete from AssetAssignment x where x.user.id = :userId")
    void deleteByUserId(@Param("userId") Long userId);

    @Modifying
    @Query("update AssetAssignment x set x.assignedBy = null where x.assignedBy.id = :userId")
    void clearAssignedBy(@Param("userId") Long userId);
}
