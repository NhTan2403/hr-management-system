package vn.stu.mvp.seed;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.stu.mvp.ApiTestSupport;
import vn.stu.mvp.department.Department;
import vn.stu.mvp.department.DepartmentRepository;
import vn.stu.mvp.user.UserRepository;

/**
 * Dữ liệu mẫu trên cơ sở dữ liệu đã có dữ liệu thật: trùng mã thì bỏ qua cả gói, không thêm gì, không lỗi;
 * các gói sau (hợp đồng, chấm công…) không có nhân sự mẫu thì cũng không làm gì.
 */
class SampleDataConflictTest extends ApiTestSupport {

    @Autowired
    SampleDataSeeder sampleData;
    @Autowired
    SampleTimeSeeder sampleTime;
    @Autowired
    SampleAssetSeeder sampleAssets;
    @Autowired
    DepartmentRepository departments;
    @Autowired
    UserRepository users;

    @Test
    void conflictingCodeSkipsWholePackage() {
        Department real = new Department();
        real.setCode("HCNS");
        real.setName("Phòng nhân sự (dữ liệu thật)");
        real = departments.saveAndFlush(real);
        try {
            long before = users.count();
            assertThat(sampleData.conflicts()).contains("phòng ban HCNS");
            sampleData.seed();
            sampleData.seedContracts();
            sampleTime.seed();
            sampleAssets.seed();
            assertThat(users.count()).isEqualTo(before);
            assertThat(users.findAll()).noneMatch(u -> u.getEmail().endsWith(DemoScope.EMAIL_DOMAIN));
            assertThat(departments.findById(real.getId())).get().extracting(Department::getName).isEqualTo("Phòng nhân sự (dữ liệu thật)");
        } finally {
            departments.deleteById(real.getId());
        }
    }
}
