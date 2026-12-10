package vn.stu.mvp.seed;

import jakarta.persistence.EntityManager;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import org.springframework.stereotype.Component;
import vn.stu.mvp.user.User;
import vn.stu.mvp.user.UserRepository;

/**
 * Phạm vi dữ liệu mẫu: nhân sự mẫu là tài khoản có email đuôi @saomai.vn và có mã nhân viên. Các gói dữ liệu mẫu chỉ
 * xét dữ liệu của những người này (không dựa vào "bảng còn trống"), nên chạy được trên cơ sở dữ liệu đã có dữ liệu thật
 * mà không đụng tới dữ liệu đó, và chạy lại nhiều lần không thêm trùng.
 */
@Component
public class DemoScope {

    public static final String EMAIL_DOMAIN = "@saomai.vn";

    private final UserRepository users;
    private final EntityManager em;

    public DemoScope(UserRepository users, EntityManager em) {
        this.users = users;
        this.em = em;
    }

    /** Nhân sự mẫu theo mã nhân viên. */
    public Map<String, User> people() {
        Map<String, User> map = new HashMap<>();
        users.findAll().stream().filter(u -> u.getEmail().endsWith(EMAIL_DOMAIN) && u.getEmployeeCode() != null)
                .forEach(u -> map.put(u.getEmployeeCode(), u));
        return map;
    }

    /** Có dòng nào của bảng (entity) thuộc về các người này không; field là thuộc tính trỏ tới User (vd. "user", "createdBy"). */
    public boolean anyOf(String entity, String field, Collection<User> people) {
        if (people.isEmpty()) return false;
        Long n = em.createQuery("select count(x) from " + entity + " x where x." + field + ".id in :ids", Long.class)
                .setParameter("ids", people.stream().map(User::getId).toList()).getSingleResult();
        return n > 0;
    }
}
