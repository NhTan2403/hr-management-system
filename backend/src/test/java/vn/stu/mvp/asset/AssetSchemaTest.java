package vn.stu.mvp.asset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.stu.mvp.ApiTestSupport;
import vn.stu.mvp.user.UserRepository;

/** Bảng assets, asset_assignments (V12) khớp entity; còn giữ tài sản thì không cho nghỉ việc / xóa; trả xong thì xóa được. */
class AssetSchemaTest extends ApiTestSupport {

    @Autowired
    AssetRepository assets;
    @Autowired
    AssetAssignmentRepository assignments;
    @Autowired
    UserRepository users;

    @Test
    void holdingAssetBlocksResignAndDelete() throws Exception {
        long u = id(createUser(uniqueEmail()));
        Asset a = new Asset();
        a.setCode(unique("TS-SCHEMA-"));
        a.setName("Laptop thử");
        a.setCategory("Laptop");
        a.setValue(20_000_000);
        a.setStatus(AssetStatus.ASSIGNED);
        a = assets.saveAndFlush(a);
        AssetAssignment x = new AssetAssignment();
        x.setAsset(a);
        x.setUser(users.getReferenceById(u));
        x.setAssignedDate(LocalDate.of(2026, 1, 5));
        x = assignments.saveAndFlush(x);
        assertThat(assignments.findByAssetIdAndReturnedDateIsNull(a.getId())).isPresent();

        String admin = adminToken();
        mvc.perform(as(json(put("/api/users/" + u + "/status"), "{\"status\":\"RESIGNED\",\"date\":\"2026-02-01\",\"reason\":\"Thử\"}"), admin))
                .andExpect(status().isBadRequest());
        mvc.perform(as(delete("/api/users/" + u), admin)).andExpect(status().isBadRequest());

        x.setReturnedDate(LocalDate.of(2026, 1, 20));
        x.setReturnCondition(ReturnCondition.GOOD);
        assignments.saveAndFlush(x);
        assertThat(assignments.findByUserIdAndReturnedDateIsNull(u)).isEmpty();
        mvc.perform(as(delete("/api/users/" + u), admin)).andExpect(status().isNoContent());
        assertThat(assignments.findByAssetIdOrderByAssignedDateDescIdDesc(a.getId())).isEmpty();
    }
}
