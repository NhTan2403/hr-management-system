package vn.stu.mvp.common;

/** Gọi quá nhiều lần (ví dụ đăng nhập sai liên tiếp): trả 429 kèm số giây phải chờ. */
public class TooManyRequestsException extends RuntimeException {

    private final long retryAfterSeconds;

    public TooManyRequestsException(String message, long retryAfterSeconds) {
        super(message);
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
