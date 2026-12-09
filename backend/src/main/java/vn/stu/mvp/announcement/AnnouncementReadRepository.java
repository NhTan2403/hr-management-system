package vn.stu.mvp.announcement;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AnnouncementReadRepository extends JpaRepository<AnnouncementRead, Long> {

    Optional<AnnouncementRead> findByAnnouncementIdAndUserId(Long announcementId, Long userId);

    /** Những bài (trong danh sách) người này đã xác nhận đọc. */
    @Query("select r.announcement.id from AnnouncementRead r where r.user.id = :userId and r.announcement.id in :ids")
    List<Long> readIds(@Param("userId") Long userId, @Param("ids") Collection<Long> ids);

    /** Số người đã đọc theo bài: [announcementId, count]. */
    @Query("select r.announcement.id, count(r) from AnnouncementRead r where r.announcement.id in :ids group by r.announcement.id")
    List<Object[]> countByAnnouncement(@Param("ids") Collection<Long> ids);

    List<AnnouncementRead> findByAnnouncementIdOrderByReadAtDesc(Long announcementId);

    @Modifying
    @Query("delete from AnnouncementRead r where r.announcement.id = :announcementId")
    void deleteByAnnouncementId(@Param("announcementId") Long announcementId);

    @Modifying
    @Query("delete from AnnouncementRead r where r.user.id = :userId")
    void deleteByUserId(@Param("userId") Long userId);
}
