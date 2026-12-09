package vn.stu.mvp.announcement;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import vn.stu.mvp.user.User;

/** Nhân viên xác nhận đã đọc một bài đăng (mỗi người một lần). */
@Entity
@Table(name = "announcement_reads")
public class AnnouncementRead {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "announcement_id", nullable = false)
    private Announcement announcement;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "read_at", nullable = false)
    private LocalDateTime readAt;

    protected AnnouncementRead() {
    }

    public AnnouncementRead(Announcement announcement, User user, LocalDateTime readAt) {
        this.announcement = announcement;
        this.user = user;
        this.readAt = readAt;
    }

    public Long getId() { return id; }
    public Announcement getAnnouncement() { return announcement; }
    public User getUser() { return user; }
    public LocalDateTime getReadAt() { return readAt; }
}
