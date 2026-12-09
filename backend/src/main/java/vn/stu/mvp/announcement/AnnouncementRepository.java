package vn.stu.mvp.announcement;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AnnouncementRepository extends JpaRepository<Announcement, Long>, JpaSpecificationExecutor<Announcement> {

    @Modifying
    @Query("update Announcement a set a.createdBy = null where a.createdBy.id = :userId")
    void clearCreatedBy(@Param("userId") Long userId);
}
