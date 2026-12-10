package vn.stu.mvp.seed;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.stu.mvp.company.Company;
import vn.stu.mvp.contract.Contract;
import vn.stu.mvp.contract.ContractRepository;
import vn.stu.mvp.contract.ContractService;
import vn.stu.mvp.contract.ContractStatus;
import vn.stu.mvp.contract.ContractType;
import vn.stu.mvp.company.CompanyRepository;
import vn.stu.mvp.department.Department;
import vn.stu.mvp.department.DepartmentRepository;
import vn.stu.mvp.position.Position;
import vn.stu.mvp.position.PositionRepository;
import vn.stu.mvp.profile.BankAccount;
import vn.stu.mvp.profile.BankAccountRepository;
import vn.stu.mvp.profile.Dependent;
import vn.stu.mvp.profile.DependentRepository;
import vn.stu.mvp.profile.Education;
import vn.stu.mvp.profile.EducationRepository;
import vn.stu.mvp.profile.EmergencyContact;
import vn.stu.mvp.profile.EmergencyContactRepository;
import vn.stu.mvp.profile.WorkHistory;
import vn.stu.mvp.profile.WorkHistoryRepository;
import vn.stu.mvp.role.Role;
import vn.stu.mvp.role.RoleRepository;
import vn.stu.mvp.user.EmployeeStatus;
import vn.stu.mvp.user.EmploymentType;
import vn.stu.mvp.user.Gender;
import vn.stu.mvp.user.MaritalStatus;
import vn.stu.mvp.user.User;
import vn.stu.mvp.user.UserRepository;

/**
 * Dữ liệu mẫu một công ty (bật bằng SEED_SAMPLE_DATA=true): công ty, phòng ban dạng cây, vị trí có khung lương,
 * 27 nhân sự kèm tài khoản ngân hàng, học vấn, người phụ thuộc, liên hệ khẩn cấp.
 * Chỉ thêm một lần (khi chưa có công ty mẫu). Mật khẩu của các tài khoản mẫu lấy từ SAMPLE_PASSWORD;
 * không đặt thì tài khoản mẫu chưa đăng nhập được (quản trị viên cấp mật khẩu tạm khi cần).
 */
@Component
public class SampleDataSeeder {

    static final String COMPANY_NAME = "Công ty CP Công nghệ Sao Mai";
    private static final String EMAIL_DOMAIN = "@saomai.vn";

    private static final Logger log = LoggerFactory.getLogger(SampleDataSeeder.class);

    private final CompanyRepository companies;
    private final DepartmentRepository departments;
    private final PositionRepository positions;
    private final UserRepository users;
    private final RoleRepository roles;
    private final BankAccountRepository banks;
    private final EducationRepository educations;
    private final WorkHistoryRepository histories;
    private final DependentRepository dependents;
    private final EmergencyContactRepository contacts;
    private final PasswordEncoder passwordEncoder;
    private final String samplePassword;
    private final ContractRepository contracts;

    public SampleDataSeeder(CompanyRepository companies, DepartmentRepository departments, PositionRepository positions,
                            UserRepository users, RoleRepository roles, BankAccountRepository banks,
                            EducationRepository educations, WorkHistoryRepository histories,
                            DependentRepository dependents, EmergencyContactRepository contacts,
                            PasswordEncoder passwordEncoder,
                            @Value("${app.seed.sample-password:}") String samplePassword,
                            ContractRepository contracts) {
        this.contracts = contracts;
        this.companies = companies;
        this.departments = departments;
        this.positions = positions;
        this.users = users;
        this.roles = roles;
        this.banks = banks;
        this.educations = educations;
        this.histories = histories;
        this.dependents = dependents;
        this.contacts = contacts;
        this.passwordEncoder = passwordEncoder;
        this.samplePassword = samplePassword;
    }

    // Phòng ban: mã, tên, mã phòng cha, mã nhân viên trưởng phòng
    private static final String[][] DEPARTMENTS = {
            {"BGD", "Ban Giám đốc", null, "NV001"},
            {"HCNS", "Phòng Hành chính – Nhân sự", "BGD", "NV002"},
            {"TCKT", "Phòng Tài chính – Kế toán", "BGD", "NV006"},
            {"KD", "Phòng Kinh doanh", "BGD", "NV009"},
            {"KD-HN", "Nhóm Kinh doanh Hà Nội", "KD", "NV010"},
            {"KD-HCM", "Nhóm Kinh doanh TP.HCM", "KD", "NV013"},
            {"CN", "Khối Công nghệ", "BGD", "NV016"},
            {"CN-PM", "Phòng Phát triển phần mềm", "CN", "NV017"},
            {"CN-QA", "Phòng Kiểm thử chất lượng", "CN", "NV022"},
            {"MKT", "Phòng Marketing", "BGD", "NV025"},
    };

    // Vị trí: mã, tên, lương tối thiểu, tối đa (triệu đồng), mô tả
    private static final Object[][] POSITIONS = {
            {"GD", "Giám đốc", 50, 90, "Điều hành toàn bộ hoạt động của công ty."},
            {"TP", "Trưởng phòng", 25, 45, "Quản lý phòng ban, chịu trách nhiệm kết quả của phòng."},
            {"TN", "Trưởng nhóm", 20, 35, "Dẫn dắt nhóm, phân công và theo dõi công việc hằng ngày."},
            {"CVNS", "Chuyên viên nhân sự", 10, 20, "Tuyển dụng, hồ sơ, chấm công, chính sách nhân sự."},
            {"KTT", "Kế toán trưởng", 25, 40, "Phụ trách công tác kế toán, báo cáo tài chính."},
            {"KTV", "Kế toán viên", 9, 16, "Hạch toán, công nợ, lương, thuế."},
            {"NVKD", "Nhân viên kinh doanh", 8, 18, "Tìm kiếm và chăm sóc khách hàng, đạt chỉ tiêu doanh số."},
            {"LTV", "Lập trình viên", 12, 35, "Phát triển và bảo trì phần mềm."},
            {"KTPM", "Kỹ sư kiểm thử", 10, 25, "Kiểm thử, đảm bảo chất lượng sản phẩm."},
            {"CVMKT", "Chuyên viên marketing", 9, 18, "Lên kế hoạch và triển khai chiến dịch truyền thông."},
            {"TTS", "Thực tập sinh", 3, 6, "Học việc theo chương trình thực tập."},
    };

    /** Một nhân sự mẫu. Lương, phụ cấp tính bằng nghìn đồng. */
    private record Person(String code, String name, String email, Gender gender, String dob, String dept, String pos,
                          String manager, EmploymentType type, String start, int salaryK, int allowanceK,
                          MaritalStatus marital, String roles, String address) {
    }

    private static final Person[] PEOPLE = {
            new Person("NV001", "Nguyễn Văn Thành", "thanh.nguyen", Gender.MALE, "1978-03-12", "BGD", "GD", null, EmploymentType.FULL_TIME, "2016-01-04", 75000, 5000, MaritalStatus.MARRIED, "MANAGER", "Quận 3, TP. Hồ Chí Minh"),
            new Person("NV002", "Trần Thị Mai Anh", "maianh.tran", Gender.FEMALE, "1986-07-21", "HCNS", "TP", "NV001", EmploymentType.FULL_TIME, "2017-03-01", 32000, 2000, MaritalStatus.MARRIED, "HR,MANAGER", "Quận Bình Thạnh, TP. Hồ Chí Minh"),
            new Person("NV003", "Lê Thu Hà", "ha.le", Gender.FEMALE, "1994-11-02", "HCNS", "CVNS", "NV002", EmploymentType.FULL_TIME, "2020-06-15", 15000, 1000, MaritalStatus.SINGLE, "HR", "Quận 10, TP. Hồ Chí Minh"),
            new Person("NV004", "Phạm Quốc Bảo", "bao.pham", Gender.MALE, "1997-05-09", "HCNS", "CVNS", "NV002", EmploymentType.FULL_TIME, "2022-02-14", 12500, 1000, MaritalStatus.SINGLE, "HR", "TP. Thủ Đức, TP. Hồ Chí Minh"),
            new Person("NV005", "Đỗ Ngọc Lan", "lan.do", Gender.FEMALE, "2003-01-18", "HCNS", "TTS", "NV003", EmploymentType.INTERN, "2026-09-01", 4000, 0, MaritalStatus.SINGLE, "", "Quận 8, TP. Hồ Chí Minh"),
            new Person("NV006", "Hoàng Minh Tuấn", "tuan.hoang", Gender.MALE, "1982-09-30", "TCKT", "KTT", "NV001", EmploymentType.FULL_TIME, "2017-08-07", 34000, 2000, MaritalStatus.MARRIED, "MANAGER", "Quận 7, TP. Hồ Chí Minh"),
            new Person("NV007", "Vũ Thị Hồng Nhung", "nhung.vu", Gender.FEMALE, "1991-04-25", "TCKT", "KTV", "NV006", EmploymentType.FULL_TIME, "2019-10-01", 14000, 1000, MaritalStatus.MARRIED, "", "Quận Phú Nhuận, TP. Hồ Chí Minh"),
            new Person("NV008", "Bùi Thanh Tâm", "tam.bui", Gender.MALE, "1999-12-03", "TCKT", "KTV", "NV006", EmploymentType.FULL_TIME, "2023-05-15", 10500, 800, MaritalStatus.SINGLE, "", "Quận Gò Vấp, TP. Hồ Chí Minh"),
            new Person("NV009", "Ngô Đức Hải", "hai.ngo", Gender.MALE, "1984-02-14", "KD", "TP", "NV001", EmploymentType.FULL_TIME, "2018-01-02", 38000, 3000, MaritalStatus.MARRIED, "MANAGER", "Quận 1, TP. Hồ Chí Minh"),
            new Person("NV010", "Đặng Thị Thu Trang", "trang.dang", Gender.FEMALE, "1990-08-19", "KD-HN", "TN", "NV009", EmploymentType.FULL_TIME, "2019-04-01", 24000, 2000, MaritalStatus.MARRIED, "MANAGER", "Cầu Giấy, Hà Nội"),
            new Person("NV011", "Phan Văn Khoa", "khoa.phan", Gender.MALE, "1996-06-27", "KD-HN", "NVKD", "NV010", EmploymentType.FULL_TIME, "2021-07-12", 13000, 1500, MaritalStatus.SINGLE, "", "Đống Đa, Hà Nội"),
            new Person("NV012", "Trịnh Minh Châu", "chau.trinh", Gender.FEMALE, "1998-10-05", "KD-HN", "NVKD", "NV010", EmploymentType.PROBATION, "2026-10-20", 9000, 1000, MaritalStatus.SINGLE, "", "Thanh Xuân, Hà Nội"),
            new Person("NV013", "Lý Hoàng Nam", "nam.ly", Gender.MALE, "1989-03-08", "KD-HCM", "TN", "NV009", EmploymentType.FULL_TIME, "2018-09-10", 25000, 2000, MaritalStatus.MARRIED, "MANAGER", "Quận Tân Bình, TP. Hồ Chí Minh"),
            new Person("NV014", "Huỳnh Thị Kim Ngân", "ngan.huynh", Gender.FEMALE, "1995-12-22", "KD-HCM", "NVKD", "NV013", EmploymentType.FULL_TIME, "2020-11-02", 14000, 1500, MaritalStatus.MARRIED, "", "Quận 6, TP. Hồ Chí Minh"),
            new Person("NV015", "Mai Xuân Phúc", "phuc.mai", Gender.MALE, "2000-07-07", "KD-HCM", "NVKD", "NV013", EmploymentType.FULL_TIME, "2024-03-04", 10000, 1000, MaritalStatus.SINGLE, "", "Quận 12, TP. Hồ Chí Minh"),
            new Person("NV016", "Võ Đình Long", "long.vo", Gender.MALE, "1983-05-16", "CN", "TP", "NV001", EmploymentType.FULL_TIME, "2017-06-05", 45000, 3000, MaritalStatus.MARRIED, "MANAGER", "Quận 2, TP. Hồ Chí Minh"),
            new Person("NV017", "Nguyễn Thị Phương Thảo", "thao.nguyen", Gender.FEMALE, "1988-01-29", "CN-PM", "TP", "NV016", EmploymentType.FULL_TIME, "2018-05-02", 40000, 2000, MaritalStatus.MARRIED, "MANAGER", "Quận 4, TP. Hồ Chí Minh"),
            new Person("NV018", "Trần Quang Huy", "huy.tran", Gender.MALE, "1993-09-14", "CN-PM", "TN", "NV017", EmploymentType.FULL_TIME, "2019-08-19", 32000, 2000, MaritalStatus.MARRIED, "", "Quận 5, TP. Hồ Chí Minh"),
            new Person("NV019", "Lê Minh Đức", "duc.le", Gender.MALE, "1997-02-11", "CN-PM", "LTV", "NV018", EmploymentType.FULL_TIME, "2021-03-15", 22000, 1000, MaritalStatus.SINGLE, "", "Quận 11, TP. Hồ Chí Minh"),
            new Person("NV020", "Phạm Thị Hoài", "hoai.pham", Gender.FEMALE, "1999-06-03", "CN-PM", "LTV", "NV018", EmploymentType.FULL_TIME, "2023-07-03", 16000, 1000, MaritalStatus.SINGLE, "", "Quận Bình Tân, TP. Hồ Chí Minh"),
            new Person("NV021", "Đinh Công Sơn", "son.dinh", Gender.MALE, "2004-04-12", "CN-PM", "TTS", "NV019", EmploymentType.INTERN, "2026-07-01", 5000, 0, MaritalStatus.SINGLE, "", "Quận 8, TP. Hồ Chí Minh"),
            new Person("NV022", "Cao Thị Bích Ngọc", "ngoc.cao", Gender.FEMALE, "1992-12-30", "CN-QA", "TP", "NV016", EmploymentType.FULL_TIME, "2019-02-11", 30000, 2000, MaritalStatus.MARRIED, "MANAGER", "Quận Tân Phú, TP. Hồ Chí Minh"),
            new Person("NV023", "Hồ Văn Lộc", "loc.ho", Gender.MALE, "1996-08-08", "CN-QA", "KTPM", "NV022", EmploymentType.FULL_TIME, "2021-10-04", 17000, 1000, MaritalStatus.SINGLE, "", "Quận 3, TP. Hồ Chí Minh"),
            new Person("NV024", "Tạ Thị Yến", "yen.ta", Gender.FEMALE, "1998-03-17", "CN-QA", "KTPM", "NV022", EmploymentType.PROBATION, "2026-11-03", 12000, 800, MaritalStatus.SINGLE, "", "Quận 10, TP. Hồ Chí Minh"),
            new Person("NV025", "Dương Thanh Hương", "huong.duong", Gender.FEMALE, "1990-10-10", "MKT", "TP", "NV001", EmploymentType.FULL_TIME, "2020-01-06", 28000, 2000, MaritalStatus.MARRIED, "MANAGER", "Quận Phú Nhuận, TP. Hồ Chí Minh"),
            new Person("NV026", "Kiều Anh Vũ", "vu.kieu", Gender.MALE, "1997-11-21", "MKT", "CVMKT", "NV025", EmploymentType.FULL_TIME, "2022-06-01", 13500, 1000, MaritalStatus.SINGLE, "", "Quận 7, TP. Hồ Chí Minh"),
            new Person("NV027", "Châu Gia Bảo", "giabao.chau", Gender.MALE, "1995-05-05", "KD-HCM", "NVKD", "NV013", EmploymentType.FULL_TIME, "2020-03-02", 12000, 1000, MaritalStatus.SINGLE, "", "Quận Bình Thạnh, TP. Hồ Chí Minh"),
    };

    private static final String[] BANKS = {"Vietcombank", "Techcombank", "BIDV", "VietinBank", "ACB", "MB Bank", "Sacombank"};
    private static final String[][] SCHOOLS = {
            {"Đại học Kinh tế TP. Hồ Chí Minh", "Quản trị kinh doanh"},
            {"Đại học Bách khoa TP. Hồ Chí Minh", "Khoa học máy tính"},
            {"Trường Đại học Công nghệ Sài Gòn", "Công nghệ thông tin"},
            {"Đại học Ngoại thương", "Kinh tế đối ngoại"},
            {"Học viện Tài chính", "Kế toán"},
            {"Đại học Khoa học Tự nhiên TP. Hồ Chí Minh", "Kỹ thuật phần mềm"},
            {"Đại học Lao động – Xã hội", "Quản trị nhân lực"},
    };

    @Transactional
    public void seed() {
        if (users.findAll().stream().anyMatch(u -> u.getEmail().endsWith(EMAIL_DOMAIN))) return;
        List<String> conflicts = conflicts();
        if (!conflicts.isEmpty()) {
            log.warn("Bỏ qua gói dữ liệu mẫu tổ chức – nhân sự (và các gói phụ thuộc) vì trùng với dữ liệu đang có: {}",
                    String.join(", ", conflicts));
            return;
        }
        Company main = companies.save(company(COMPANY_NAME, "Phát triển phần mềm quản trị doanh nghiệp",
                "Số 180 Cao Lỗ, Phường 4, Quận 8, TP. Hồ Chí Minh"));
        companies.save(company("Công ty TNHH Sao Mai Hà Nội", "Chi nhánh kinh doanh khu vực phía Bắc",
                "Tầng 9, Số 82 Duy Tân, Cầu Giấy, Hà Nội"));

        Map<String, Department> depts = new HashMap<>();
        for (String[] d : DEPARTMENTS) {
            Department dept = new Department();
            dept.setCode(d[0]);
            dept.setName(d[1]);
            dept.setParent(d[2] == null ? null : depts.get(d[2]));
            dept.setCompany(main);
            depts.put(d[0], departments.save(dept));
        }
        Map<String, Position> pos = new HashMap<>();
        for (Object[] p : POSITIONS) {
            Position position = new Position();
            position.setCode((String) p[0]);
            position.setName((String) p[1]);
            position.setMinSalary((Integer) p[2] * 1_000_000L);
            position.setMaxSalary((Integer) p[3] * 1_000_000L);
            position.setDescription((String) p[4]);
            pos.put((String) p[0], positions.save(position));
        }

        String password = samplePassword == null || samplePassword.isBlank() ? "{disabled}"
                : passwordEncoder.encode(samplePassword);
        Map<String, Role> roleByName = new HashMap<>();
        roles.findAll().forEach(r -> roleByName.put(r.getName(), r));
        Map<String, User> people = new HashMap<>();
        int i = 0;
        for (Person p : PEOPLE) {
            i++;
            User u = new User();
            u.setEmployeeCode(p.code());
            u.setName(p.name());
            u.setEmail(p.email() + EMAIL_DOMAIN);
            u.setPassword(password);
            u.setMustChangePassword(false);
            u.setGender(p.gender());
            u.setDateOfBirth(LocalDate.parse(p.dob()));
            u.setPhone(String.format("09%02d %03d %03d", (i * 7) % 100, (i * 137) % 1000, (i * 251) % 1000));
            u.setAddress(p.address());
            u.setMaritalStatus(p.marital());
            u.setIdNumber(String.format("0%02d%03d%06d", 79 - i % 3, 180 + (Integer.parseInt(p.dob().substring(2, 4)) % 100), 100000 + i * 3571));
            u.setIdIssueDate(LocalDate.parse(p.dob()).plusYears(20).withMonth(6).withDayOfMonth(15));
            u.setIdIssuePlace("Cục Cảnh sát QLHC về TTXH");
            u.setCompany(main);
            u.setDepartment(depts.get(p.dept()));
            u.setPosition(pos.get(p.pos()));
            u.setEmploymentType(p.type());
            LocalDate start = LocalDate.parse(p.start());
            u.setStartDate(start);
            if (p.type() == EmploymentType.FULL_TIME) u.setOfficialDate(start.plusMonths(2));
            u.setBaseSalary(p.salaryK() * 1000L);
            u.setAllowance(p.allowanceK() * 1000L);
            u.setTaxCode(String.format("83%08d", 10234567 + i * 7919));
            u.setSocialInsuranceNo(p.type() == EmploymentType.INTERN ? null : String.format("79%08d", 21000000 + i * 6133));
            u.getRoles().add(roleByName.get(Role.USER));
            for (String r : p.roles().split(",")) {
                if (!r.isBlank() && roleByName.containsKey(r)) u.getRoles().add(roleByName.get(r));
            }
            if (p.code().equals("NV027")) {
                u.setStatus(EmployeeStatus.RESIGNED);
                u.setResignDate(LocalDate.of(2026, 8, 31));
                u.setResignReason("Chuyển công tác sang công ty khác");
            } else if (p.code().equals("NV015")) {
                u.setStatus(EmployeeStatus.ON_LEAVE);
            }
            people.put(p.code(), users.save(u));
        }
        for (Person p : PEOPLE) {
            if (p.manager() != null) {
                User u = people.get(p.code());
                u.setManager(people.get(p.manager()));
                users.save(u);
            }
        }
        for (String[] d : DEPARTMENTS) {
            Department dept = depts.get(d[0]);
            dept.setManager(people.get(d[3]));
            departments.save(dept);
        }

        i = 0;
        for (Person p : PEOPLE) {
            i++;
            User u = people.get(p.code());
            BankAccount bank = new BankAccount();
            bank.setUser(u);
            bank.setBankName(BANKS[i % BANKS.length]);
            bank.setAccountNumber(String.format("%04d%08d", 1000 + i * 37, 10000000 + i * 48271));
            bank.setAccountHolder(stripAccents(p.name()).toUpperCase());
            bank.setBranch(p.address().contains("Hà Nội") ? "Chi nhánh Hà Nội" : "Chi nhánh TP. Hồ Chí Minh");
            bank.setPrimary(true);
            banks.save(bank);

            String[] school = SCHOOLS[i % SCHOOLS.length];
            Education edu = new Education();
            edu.setUser(u);
            edu.setSchool(school[0]);
            edu.setMajor(school[1]);
            int birthYear = Integer.parseInt(p.dob().substring(0, 4));
            edu.setDegree(p.type() == EmploymentType.INTERN ? "Sinh viên năm cuối" : (i % 5 == 0 ? "Thạc sĩ" : "Cử nhân / Kỹ sư"));
            edu.setFromYear(birthYear + 18);
            edu.setToYear(p.type() == EmploymentType.INTERN ? null : birthYear + 22);
            educations.save(edu);

            EmergencyContact contact = new EmergencyContact();
            contact.setUser(u);
            contact.setFullName(p.marital() == MaritalStatus.MARRIED ? (p.gender() == Gender.MALE ? "Nguyễn Thị Hạnh" : "Trần Văn Minh")
                    : "Phụ huynh của " + p.name().substring(p.name().lastIndexOf(' ') + 1));
            contact.setRelationship(p.marital() == MaritalStatus.MARRIED ? (p.gender() == Gender.MALE ? "Vợ" : "Chồng") : "Bố / mẹ");
            contact.setPhone(String.format("09%02d %03d %03d", (i * 13) % 100, (i * 71) % 1000, (i * 389) % 1000));
            contacts.save(contact);

            if (p.marital() == MaritalStatus.MARRIED) {
                int children = i % 2 == 0 ? 2 : 1;
                for (int c = 0; c < children; c++) {
                    Dependent dep = new Dependent();
                    dep.setUser(u);
                    dep.setFullName(p.name().substring(0, p.name().indexOf(' ')) + " " + (c == 0 ? "Minh Khôi" : "Bảo Ngọc"));
                    dep.setRelationship("Con");
                    dep.setDateOfBirth(LocalDate.of(Math.min(2024, birthYear + 30 + c * 3), 3 + c * 4, 10 + c));
                    dep.setTaxDeduction(true);
                    dependents.save(dep);
                }
            }

            if (LocalDate.parse(p.start()).getYear() - birthYear > 25 && p.type() != EmploymentType.INTERN) {
                WorkHistory h = new WorkHistory();
                h.setUser(u);
                h.setCompanyName(List.of("Công ty TNHH Phần mềm FPT", "Công ty CP Thế Giới Di Động", "Ngân hàng TMCP Á Châu",
                        "Công ty TNHH KPMG Việt Nam", "Công ty CP VNG").get(i % 5));
                h.setPosition(p.pos().equals("GD") || p.pos().equals("TP") ? "Trưởng nhóm" : "Nhân viên");
                h.setFromDate(LocalDate.of(birthYear + 22, 8, 1));
                h.setToDate(LocalDate.parse(p.start()).minusMonths(1));
                histories.save(h);
            }
        }
        log.info("Đã thêm dữ liệu mẫu: {} nhân sự, {} phòng ban, {} vị trí", PEOPLE.length, DEPARTMENTS.length, POSITIONS.length);
    }

    /** Mã phòng ban, mã vị trí, mã nhân viên, email, tên công ty của dữ liệu mẫu đã có trong cơ sở dữ liệu. */
    List<String> conflicts() {
        List<String> found = new java.util.ArrayList<>();
        for (String[] d : DEPARTMENTS) if (departments.existsByCodeIgnoreCase(d[0])) found.add("phòng ban " + d[0]);
        for (Object[] p : POSITIONS) if (positions.existsByCodeIgnoreCase((String) p[0])) found.add("vị trí " + p[0]);
        for (Person p : PEOPLE) {
            if (users.existsByEmployeeCodeIgnoreCase(p.code())) found.add("mã nhân viên " + p.code());
            if (users.existsByEmail(p.email() + EMAIL_DOMAIN)) found.add("email " + p.email() + EMAIL_DOMAIN);
        }
        for (String name : List.of(COMPANY_NAME, "Công ty TNHH Sao Mai Hà Nội")) {
            if (companies.findAll().stream().anyMatch(c -> c.getName().equalsIgnoreCase(name))) found.add("công ty " + name);
        }
        return found;
    }

    /**
     * Hợp đồng mẫu (chỉ thêm khi bảng hợp đồng còn trống, kể cả trên cơ sở dữ liệu đã có nhân sự mẫu từ trước).
     * Mỗi nhân viên chính thức: thử việc 2 tháng (hết hạn) → xác định thời hạn 24 tháng → không xác định thời hạn.
     * Ca đặc biệt để thử các bộ lọc: hợp đồng sắp hết hạn, bản nháp gia hạn, chấm dứt sớm, người đã nghỉ việc,
     * thực tập sinh chưa có hợp đồng lao động.
     */
    @Transactional
    public void seedContracts() {
        Map<String, User> people = new HashMap<>();
        users.findAll().stream().filter(u -> u.getEmail().endsWith(EMAIL_DOMAIN) && u.getEmployeeCode() != null)
                .forEach(u -> people.put(u.getEmployeeCode(), u));
        if (people.isEmpty()) return;
        // Chỉ xét hợp đồng của nhân sự mẫu: cơ sở dữ liệu có hợp đồng thật vẫn thêm được hợp đồng mẫu
        if (people.values().stream().anyMatch(u -> !contracts.findByUserIdOrderByStartDateDesc(u.getId()).isEmpty())) return;
        LocalDate today = ContractService.today();
        List<Contract> all = new ArrayList<>();
        for (Person p : PEOPLE) {
            User u = people.get(p.code());
            if (u == null || p.type() == EmploymentType.INTERN) continue;
            long salary = p.salaryK() * 1000L;
            long allowance = p.allowanceK() * 1000L;
            LocalDate start = LocalDate.parse(p.start());
            LocalDate official = start.plusMonths(2);
            if (p.type() == EmploymentType.PROBATION) {
                all.add(contract(u, ContractType.PROBATION, start, official.minusDays(1), salary, allowance, ContractStatus.ACTIVE, today));
                if (p.code().equals("NV012")) {
                    Contract renew = contract(u, ContractType.FIXED_TERM, official, official.plusMonths(24).minusDays(1),
                            Math.round(salary * 1.15 / 100_000) * 100_000, allowance, ContractStatus.DRAFT, today);
                    renew.setNote("Dự kiến ký sau khi đạt thử việc");
                    all.add(renew);
                }
                continue;
            }
            long fixedSalary = Math.round(salary * 0.9 / 100_000) * 100_000;
            all.add(contract(u, ContractType.PROBATION, start, official.minusDays(1),
                    Math.round(fixedSalary * 0.85 / 100_000) * 100_000, allowance, ContractStatus.EXPIRED, today));
            LocalDate fixedEnd = official.plusMonths(24).minusDays(1);
            if (p.code().equals("NV018")) {
                // Bổ nhiệm trưởng nhóm sau 1 năm: chấm dứt hợp đồng có thời hạn, ký không thời hạn
                LocalDate cut = official.plusMonths(12).minusDays(1);
                Contract fixed = contract(u, ContractType.FIXED_TERM, official, fixedEnd, fixedSalary, allowance, ContractStatus.TERMINATED, today);
                fixed.setTerminatedDate(cut);
                fixed.setNote("Lý do chấm dứt: Bổ nhiệm trưởng nhóm, chuyển sang hợp đồng không xác định thời hạn");
                all.add(fixed);
                all.add(contract(u, ContractType.INDEFINITE, cut.plusDays(1), null, salary, allowance, ContractStatus.ACTIVE, today));
                continue;
            }
            if (!fixedEnd.isBefore(today)) {
                all.add(contract(u, ContractType.FIXED_TERM, official, fixedEnd, salary, allowance, ContractStatus.ACTIVE, today));
                continue;
            }
            all.add(contract(u, ContractType.FIXED_TERM, official, fixedEnd, fixedSalary, allowance, ContractStatus.EXPIRED, today));
            LocalDate next = fixedEnd.plusDays(1);
            if (p.code().equals("NV015")) {
                // Gia hạn ngắn, sắp hết hạn: để thử bộ lọc "Sắp hết hạn"
                all.add(contract(u, ContractType.FIXED_TERM, next, today.plusDays(24), salary, allowance, ContractStatus.ACTIVE, today));
            } else if (p.code().equals("NV027")) {
                Contract last = contract(u, ContractType.INDEFINITE, next, null, salary, allowance, ContractStatus.TERMINATED, today);
                last.setTerminatedDate(u.getResignDate());
                last.setNote("Chấm dứt do nhân viên nghỉ việc");
                all.add(last);
            } else {
                all.add(contract(u, ContractType.INDEFINITE, next, null, salary, allowance, ContractStatus.ACTIVE, today));
            }
        }
        // Số hợp đồng theo năm của ngày hiệu lực, cấp theo thứ tự thời gian
        all.sort(Comparator.comparing(Contract::getStartDate));
        // Số tiếp theo sau số lớn nhất đang có của năm đó, bỏ qua số đã dùng: không trùng số hợp đồng thật
        Map<Integer, Integer> seq = new HashMap<>();
        for (Contract c : all) {
            int year = c.getStartDate().getYear();
            String prefix = "HD" + year + "-";
            int n = seq.computeIfAbsent(year, y -> contracts.findTopByContractNoStartingWithOrderByContractNoDesc(prefix)
                    .map(x -> x.getContractNo().substring(prefix.length())).filter(s -> s.matches("\\d+"))
                    .map(Integer::parseInt).orElse(0));
            String no;
            do {
                no = prefix + String.format("%04d", ++n);
            } while (contracts.existsByContractNoIgnoreCase(no));
            seq.put(year, n);
            c.setContractNo(no);
        }
        contracts.saveAll(all);
        log.info("Đã thêm {} hợp đồng mẫu", all.size());
    }

    private static Contract contract(User u, ContractType type, LocalDate start, LocalDate end, long salary, long allowance,
                                     ContractStatus status, LocalDate today) {
        Contract c = new Contract();
        c.setUser(u);
        c.setType(type);
        c.setPosition(u.getPosition());
        c.setStartDate(start);
        c.setEndDate(end);
        c.setSalary(salary);
        c.setAllowance(allowance);
        c.setStatus(status);
        if (status != ContractStatus.DRAFT) {
            c.setSignedDate(start.minusDays(start.getDayOfWeek().getValue() >= 6 ? start.getDayOfWeek().getValue() - 4 : 2));
            if (!start.isAfter(today)) {
                c.setAppliedAt(start.atTime(8, 0).atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toInstant());
            }
        }
        return c;
    }

    private static Company company(String name, String description, String address) {
        Company c = new Company();
        c.setName(name);
        c.setDescription(description);
        c.setAddress(address);
        return c;
    }

    private static String stripAccents(String s) {
        String n = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return n.replace('Đ', 'D').replace('đ', 'd');
    }
}
