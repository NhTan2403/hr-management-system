package vn.stu.mvp.common;

public final class Texts {

    private Texts() {
    }

    /** Chuỗi rỗng hoặc toàn khoảng trắng thì coi như không có. */
    public static String trimToNull(String value) {
        if (value == null || value.isBlank()) return null;
        return value.trim();
    }

    /** Mẫu LIKE không phân biệt hoa thường (ký tự thoát là '!'); không có từ khóa thì khớp tất cả. */
    public static String likePattern(String keyword) {
        String k = trimToNull(keyword);
        if (k == null) return "%";
        return "%" + k.toLowerCase().replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
    }
}
