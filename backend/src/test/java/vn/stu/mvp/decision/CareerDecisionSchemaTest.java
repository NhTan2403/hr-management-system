package vn.stu.mvp.decision;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import vn.stu.mvp.ApiTestSupport;
import vn.stu.mvp.department.DepartmentRepository;
import vn.stu.mvp.position.PositionRepository;
import vn.stu.mvp.user.UserRepository;

/** Bảng career_decisions (V8) khớp entity; số quyết định không trùng; xóa người / phòng / vị trí không để lỗi khóa ngoại. */
class CareerDecisionSchemaTest extends ApiTestSupport {

    @Autowired
    CareerDecisionRepository decisions;
    @Autowired
    UserRepository users;
    @Autowired
    DepartmentRepository departments;
    @Autowired
    PositionRepository positions;

    private long dept(String admin) throws Exception {
        String code = unique("QD");
        return id(mvc.perform(as(json(post("/api/departments"), "{\"code\":\"%s\",\"name\":\"Phòng %s\"}".formatted(code, code)), admin))
                .andExpect(status().isCreated()).andReturn());
    }

    private long position(String admin) throws Exception {
        String code = unique("VT");
        return id(mvc.perform(as(json(post("/api/positions"), "{\"code\":\"%s\",\"name\":\"Vị trí %s\"}".formatted(code, code)), admin))
                .andExpect(status().isCreated()).andReturn());
    }

    private CareerDecision decision(long userId, long proposerId, long deptId, long positionId, String no) {
        CareerDecision d = new CareerDecision();
        d.setUser(users.getReferenceById(userId));
        d.setProposedBy(users.getReferenceById(proposerId));
        d.setType(DecisionType.TRANSFER);
        d.setOldDepartment(null);
        d.setNewDepartment(departments.getReferenceById(deptId));
        d.setNewPosition(positions.getReferenceById(positionId));
        d.setOldSalary(15_000_000L);
        d.setNewSalary(16_000_000L);
        d.setEffectiveDate(LocalDate.of(2027, 1, 1));
        d.setReason("Điều chuyển thử");
        d.setDecisionNo(no);
        return decisions.saveAndFlush(d);
    }

    @Test
    void savesReadsAndKeepsNumbersUnique() throws Exception {
        String admin = adminToken();
        long user = id(createUser(uniqueEmail()));
        long other = id(createUser(uniqueEmail()));
        long d = dept(admin);
        long p = position(admin);
        String no = unique("QD-THU-");
        CareerDecision saved = decision(user, other, d, p, no);
        CareerDecision read = decisions.findById(saved.getId()).orElseThrow();
        assertThat(read.getStatus()).isEqualTo(DecisionStatus.PENDING);
        assertThat(read.targetSalary()).isEqualTo(16_000_000L);
        assertThat(decisions.existsByUserIdAndTypeAndStatus(user, DecisionType.TRANSFER, DecisionStatus.PENDING)).isTrue();
        assertThat(decisions.existsByDecisionNo(no)).isTrue();
        assertThatThrownBy(() -> decision(user, other, d, p, no)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void deletesAreGuardedAgainstForeignKeys() throws Exception {
        String admin = adminToken();
        long subject = id(createUser(uniqueEmail()));
        long proposer = id(createUser(uniqueEmail()));
        long d = dept(admin);
        long p = position(admin);
        decision(subject, proposer, d, p, null);

        // Phòng ban, vị trí đã nằm trong quyết định: không xóa được (400, không phải lỗi 500)
        mvc.perform(as(delete("/api/departments/" + d), admin)).andExpect(status().isBadRequest());
        mvc.perform(as(delete("/api/positions/" + p), admin)).andExpect(status().isBadRequest());
        // Người đã lập quyết định cho người khác: không xóa được
        mvc.perform(as(delete("/api/users/" + proposer), admin)).andExpect(status().isBadRequest());
        // Người được quyết định: xóa được, quyết định của họ bị xóa theo
        mvc.perform(as(delete("/api/users/" + subject), admin)).andExpect(status().isNoContent());
        assertThat(decisions.findByUserIdOrderByEffectiveDateDescIdDesc(subject)).isEmpty();
        mvc.perform(as(delete("/api/users/" + proposer), admin)).andExpect(status().isNoContent());
        mvc.perform(as(delete("/api/departments/" + d), admin)).andExpect(status().isNoContent());
        mvc.perform(as(delete("/api/positions/" + p), admin)).andExpect(status().isNoContent());
    }
}
