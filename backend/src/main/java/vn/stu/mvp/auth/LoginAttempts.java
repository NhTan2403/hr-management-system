package vn.stu.mvp.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.stu.mvp.common.TooManyRequestsException;

/**
 * Chống dò mật khẩu: sai quá {@code max-failures} lần trong {@code lock-minutes} phút thì khóa đăng nhập của email đó
 * {@code lock-minutes} phút. Tính theo email (đã chuẩn hóa), áp dụng cả email không có tài khoản để không lộ email nào
 * tồn tại; trong lúc khóa, nhập đúng mật khẩu cũng bị từ chối. Đăng nhập đúng thì xóa bộ đếm.
 * Lưu trong bộ nhớ (một máy chủ): khởi động lại thì bộ đếm về 0.
 */
@Component
public class LoginAttempts {

    private record Entry(int failures, Instant firstFailure, Instant lockedUntil) {
    }

    private final Map<String, Entry> entries = new ConcurrentHashMap<>();
    private final int maxFailures;
    private final Duration lock;
    private Clock clock = Clock.systemUTC();

    public LoginAttempts(@Value("${app.auth.max-login-failures:5}") int maxFailures,
                         @Value("${app.auth.lock-minutes:15}") int lockMinutes) {
        this.maxFailures = maxFailures;
        this.lock = Duration.ofMinutes(lockMinutes);
    }

    /** Gọi trước khi kiểm tra mật khẩu: đang bị khóa thì ném 429. */
    public void checkAllowed(String email) {
        Entry e = entries.get(key(email));
        Instant now = clock.instant();
        if (e != null && e.lockedUntil() != null && now.isBefore(e.lockedUntil())) {
            throw locked(Duration.between(now, e.lockedUntil()));
        }
    }

    /** Đăng nhập sai: tăng bộ đếm; đủ số lần thì khóa và ném 429 ngay. */
    public void failed(String email) {
        Instant now = clock.instant();
        Entry updated = entries.compute(key(email), (k, e) -> {
            boolean fresh = e == null || (e.lockedUntil() != null && !now.isBefore(e.lockedUntil()))
                    || Duration.between(e.firstFailure(), now).compareTo(lock) > 0;
            int failures = fresh ? 1 : e.failures() + 1;
            Instant first = fresh ? now : e.firstFailure();
            return new Entry(failures, first, failures >= maxFailures ? now.plus(lock) : null);
        });
        if (updated.lockedUntil() != null) throw locked(lock);
    }

    public void succeeded(String email) {
        entries.remove(key(email));
    }

    private TooManyRequestsException locked(Duration left) {
        long seconds = Math.max(1, left.toSeconds());
        long minutes = (seconds + 59) / 60;
        return new TooManyRequestsException("Bạn đã nhập sai email hoặc mật khẩu " + maxFailures
                + " lần. Vui lòng thử lại sau " + minutes + " phút.", seconds);
    }

    /** Dọn các dòng đã hết hạn để bộ nhớ không phình khi bị dò nhiều email. */
    @Scheduled(fixedDelay = 600_000)
    void cleanUp() {
        Instant now = clock.instant();
        entries.entrySet().removeIf(x -> {
            Entry e = x.getValue();
            Instant end = e.lockedUntil() != null ? e.lockedUntil() : e.firstFailure().plus(lock);
            return !now.isBefore(end);
        });
    }

    private static String key(String email) {
        return email == null ? "" : email.trim().toLowerCase();
    }

    /** Cho test đổi đồng hồ. */
    void setClock(Clock clock) {
        this.clock = clock;
    }

    void reset() {
        entries.clear();
    }
}
