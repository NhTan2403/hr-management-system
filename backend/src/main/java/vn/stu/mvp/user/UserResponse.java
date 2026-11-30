package vn.stu.mvp.user;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;

public record UserResponse(Long id, String name, String email, Integer age, Gender gender, String address,
                           String avatar, Ref company, List<Ref> roles, boolean mustChangePassword,
                           Instant createdAt, Instant updatedAt) {

    /** Chỉ id và tên, dùng cho công ty và vai trò lồng bên trong. */
    public record Ref(Long id, String name) {
    }

    public static UserResponse from(User u) {
        Ref company = u.getCompany() == null ? null
                : new Ref(u.getCompany().getId(), u.getCompany().getName());
        List<Ref> roles = u.getRoles().stream()
                .map(r -> new Ref(r.getId(), r.getName()))
                .sorted(Comparator.comparing(Ref::id))
                .toList();
        return new UserResponse(u.getId(), u.getName(), u.getEmail(), u.getAge(), u.getGender(), u.getAddress(),
                u.getAvatar(), company, roles, u.isMustChangePassword(), u.getCreatedAt(), u.getUpdatedAt());
    }
}
