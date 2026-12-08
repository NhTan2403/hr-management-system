package vn.stu.mvp.common;

import java.util.Map;

/** Lỗi kiểm tra dữ liệu theo từng trường khi không đi qua @Valid của controller. Trả 400 cùng dạng với @Valid. */
public class ValidationException extends RuntimeException {

    private final Map<String, String> errors;

    public ValidationException(Map<String, String> errors) {
        super(String.join("; ", errors.values()));
        this.errors = errors;
    }

    public Map<String, String> getErrors() { return errors; }
}
