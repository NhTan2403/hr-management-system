package vn.stu.mvp.reward;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.stu.mvp.ApiTestSupport;
import vn.stu.mvp.user.UserRepository;

/** Bảng rewards_disciplines (V10) khớp entity; tổng tiền theo tháng lương; xóa tài khoản xóa luôn khen thưởng / vi phạm. */
class RewardSchemaTest extends ApiTestSupport {

    @Autowired
    RewardDisciplineRepository rewards;
    @Autowired
    UserRepository users;

    private void add(long userId, RewardKind kind, long amount, String month) {
        RewardDiscipline r = new RewardDiscipline();
        r.setUser(users.getReferenceById(userId));
        r.setKind(kind);
        r.setTitle("Thử");
        r.setDecisionDate(LocalDate.of(2031, 3, 5));
        r.setAmount(amount);
        r.setPayrollMonth(month);
        rewards.saveAndFlush(r);
    }

    @Test
    void sumsPerMonthAndDeletesWithUser() throws Exception {
        long u = id(createUser(uniqueEmail()));
        add(u, RewardKind.REWARD, 2_000_000, "2031-03");
        add(u, RewardKind.REWARD, 500_000, "2031-03");
        add(u, RewardKind.DISCIPLINE, 300_000, "2031-03");
        add(u, RewardKind.REWARD, 1_000_000, "2031-04");
        add(u, RewardKind.DISCIPLINE, 0, null);
        List<Object[]> rows = rewards.sumByUserAndKind("2031-03", List.of(u));
        assertThat(rows).hasSize(2);
        for (Object[] r : rows) {
            long sum = ((Number) r[2]).longValue();
            assertThat(sum).isEqualTo(r[1] == RewardKind.REWARD ? 2_500_000 : 300_000);
        }
        assertThat(rewards.findByUserIdOrderByDecisionDateDescIdDesc(u)).hasSize(5);
        mvc.perform(as(delete("/api/users/" + u), adminToken())).andExpect(status().isNoContent());
        assertThat(rewards.findByUserIdOrderByDecisionDateDescIdDesc(u)).isEmpty();
    }
}
