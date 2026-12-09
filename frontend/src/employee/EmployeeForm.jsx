import { CheckboxGroup, SelectField, TextField } from '../components/Fields'
import ImageUpload from '../components/ImageUpload'
import useOptions from '../components/useOptions'
import { useAuth } from '../auth/AuthContext'
import { EMPLOYMENT_TYPE_OPTIONS, GENDER_OPTIONS, MARITAL_OPTIONS } from '../config/format'

export const EMPTY_EMPLOYEE = {
  name: '', email: '', password: '', employeeCode: '', gender: '', dateOfBirth: '', phone: '', address: '', avatar: '',
  maritalStatus: '', idNumber: '', idIssueDate: '', idIssuePlace: '', companyId: '', departmentId: '', positionId: '',
  managerId: '', shiftId: '', employmentType: '', startDate: '', officialDate: '', baseSalary: '', allowance: '', taxCode: '',
  socialInsuranceNo: '', roleIds: [],
}

const s = (v) => v ?? ''

export function employeeToValues(row) {
  return {
    ...EMPTY_EMPLOYEE,
    name: row.name, email: row.email, employeeCode: s(row.employeeCode), gender: s(row.gender), dateOfBirth: s(row.dateOfBirth),
    phone: s(row.phone), address: s(row.address), avatar: s(row.avatar), maritalStatus: s(row.maritalStatus), idNumber: s(row.idNumber),
    idIssueDate: s(row.idIssueDate), idIssuePlace: s(row.idIssuePlace), companyId: s(row.company?.id), departmentId: s(row.department?.id),
    positionId: s(row.position?.id), managerId: s(row.manager?.id), shiftId: s(row.shift?.id), employmentType: s(row.employmentType), startDate: s(row.startDate),
    officialDate: s(row.officialDate), baseSalary: s(row.baseSalary), allowance: s(row.allowance), taxCode: s(row.taxCode),
    socialInsuranceNo: s(row.socialInsuranceNo), roleIds: row.roles.map((r) => r.id),
  }
}

const nul = (v) => (v === '' ? null : v)
const num = (v) => (v === '' || v === null ? null : Number(v))

export function employeeToPayload(v, editing) {
  const payload = {
    name: v.name, employeeCode: v.employeeCode, gender: nul(v.gender), dateOfBirth: nul(v.dateOfBirth), phone: v.phone,
    address: v.address, avatar: v.avatar, maritalStatus: nul(v.maritalStatus), idNumber: v.idNumber, idIssueDate: nul(v.idIssueDate),
    idIssuePlace: v.idIssuePlace, companyId: num(v.companyId), departmentId: num(v.departmentId), positionId: num(v.positionId),
    managerId: num(v.managerId), shiftId: num(v.shiftId), employmentType: nul(v.employmentType), startDate: nul(v.startDate), officialDate: nul(v.officialDate),
    baseSalary: num(v.baseSalary), allowance: num(v.allowance), taxCode: v.taxCode, socialInsuranceNo: v.socialInsuranceNo,
    roleIds: v.roleIds,
  }
  return editing ? payload : { ...payload, email: v.email, password: v.password }
}

/**
 * Vị trí giao được cho nhân viên của một phòng: vị trí dùng chung và vị trí gắn với phòng đó hoặc phòng cha của nó.
 * keepId: giữ lại vị trí đang chọn để ô chọn không bị trống.
 */
export function positionsForDepartment(positions, departments, departmentId, keepId) {
  const lineage = new Set()
  for (let d = departments.find((x) => String(x.id) === String(departmentId)); d; d = departments.find((x) => x.id === d.parent?.id)) lineage.add(d.id)
  return positions.filter((p) => !p.department || lineage.has(p.department.id) || String(p.id) === String(keepId))
}

function Section({ title, children }) {
  return (
    <fieldset className="space-y-4">
      <legend className="mb-3 w-full border-b border-slate-200 pb-1 text-sm font-semibold text-slate-700">{title}</legend>
      {children}
    </fieldset>
  )
}

/** Form hồ sơ nhân viên đầy đủ: dùng trong hộp thoại thêm mới và sửa hồ sơ. */
export default function EmployeeForm({ values, set, errors, editing }) {
  const { superAdmin } = useAuth()
  const departments = useOptions('/api/departments')
  const positions = useOptions('/api/positions')
  const people = useOptions('/api/users')
  const companies = useOptions('/api/companies')
  const roles = useOptions('/api/roles')
  const shifts = useOptions('/api/shifts')
  const position = positions.items.find((p) => String(p.id) === String(values.positionId))
  const department = departments.items.find((d) => String(d.id) === String(values.departmentId))
  const positionOptions = positionsForDepartment(positions.items, departments.items, values.departmentId, values.positionId)
  // Đã có hợp đồng: lương, phụ cấp, vị trí lấy theo hợp đồng, không sửa tay ở đây
  const locked = Boolean(editing?.contractManaged)
  const lockedHint = 'Lấy theo hợp đồng lao động. Muốn thay đổi, hãy lập hợp đồng mới.'
  const rangeHint = position && (position.minSalary != null || position.maxSalary != null)
    ? `Khung lương của vị trí: ${position.minSalary?.toLocaleString('vi-VN') ?? '…'} – ${position.maxSalary?.toLocaleString('vi-VN') ?? '…'} ₫`
    : undefined
  // Phòng nhân sự chỉ gán được vai trò Nhân viên, Trưởng phòng
  const roleOptions = roles.items
    .filter((r) => superAdmin || ['USER', 'MANAGER'].includes(r.name))
    .map((r) => ({ value: r.id, label: r.name, note: r.description }))

  return (
    <div className="space-y-6">
      <Section title="Thông tin chung">
        <ImageUpload label="Ảnh đại diện" folder="avatars" name={values.name} value={values.avatar} onChange={(v) => set('avatar', v)} />
        <div className="grid gap-4 sm:grid-cols-3">
          <div className="sm:col-span-2">
            <TextField label="Họ và tên" required maxLength={100} value={values.name} onChange={(v) => set('name', v)} error={errors.name} />
          </div>
          <TextField label="Mã nhân viên" maxLength={20} hint="Ví dụ: NV028" value={values.employeeCode} onChange={(v) => set('employeeCode', v)} error={errors.employeeCode} />
          <TextField label="Email công ty" type="email" required maxLength={255} disabled={editing} hint={editing ? 'Email đăng nhập không đổi được.' : undefined} value={values.email} onChange={(v) => set('email', v)} error={errors.email} />
          {!editing && (
            <TextField label="Mật khẩu tạm" type="password" required minLength={8} maxLength={72} autoComplete="new-password" hint="Nhân viên phải đổi ở lần đăng nhập đầu." value={values.password} onChange={(v) => set('password', v)} error={errors.password} />
          )}
          <TextField label="Số điện thoại" maxLength={20} value={values.phone} onChange={(v) => set('phone', v)} error={errors.phone} />
        </div>
      </Section>

      <Section title="Công việc">
        <div className="grid gap-4 sm:grid-cols-3">
          <SelectField label="Phòng ban" placeholder={departments.loading ? 'Đang tải…' : '— Chưa chọn —'} options={departments.items.map((d) => ({ value: d.id, label: d.name }))} value={values.departmentId} onChange={(v) => set('departmentId', v)} error={errors.departmentId} />
          <SelectField label="Vị trí / chức danh" placeholder={positions.loading ? 'Đang tải…' : '— Chưa chọn —'} disabled={locked} hint={locked ? lockedHint : values.departmentId ? undefined : 'Chọn phòng ban để thấy vị trí riêng của phòng.'} options={positionOptions.map((p) => ({ value: p.id, label: p.department ? `${p.name} (${p.department.name})` : p.name }))} value={values.positionId} onChange={(v) => set('positionId', v)} error={errors.positionId} />
          <SelectField label="Quản lý trực tiếp" placeholder={people.loading ? 'Đang tải…' : '— Không có —'} options={people.items.filter((u) => u.status !== 'RESIGNED' && u.id !== editing?.id).map((u) => ({ value: u.id, label: u.name }))} value={values.managerId} onChange={(v) => set('managerId', v)} error={errors.managerId} />
          <SelectField label="Loại nhân sự" placeholder="— Chưa chọn —" options={EMPLOYMENT_TYPE_OPTIONS} value={values.employmentType} onChange={(v) => set('employmentType', v)} error={errors.employmentType} />
          <SelectField label="Ca làm việc" placeholder={shifts.loading ? 'Đang tải…' : '— Ca mặc định —'} hint="Để trống: dùng ca đầu tiên trong danh mục ca" options={shifts.items.map((x) => ({ value: x.id, label: `${x.name} (${x.startTime.slice(0, 5)}–${x.endTime.slice(0, 5)})` }))} value={values.shiftId} onChange={(v) => set('shiftId', v)} error={errors.shiftId} />
          <TextField label="Ngày bắt đầu" type="date" value={values.startDate} onChange={(v) => set('startDate', v)} error={errors.startDate} />
          <TextField label="Ngày chính thức" type="date" min={values.startDate || undefined} value={values.officialDate} onChange={(v) => set('officialDate', v)} error={errors.officialDate} />
          {department?.company ? (
            <TextField label="Công ty" value={department.company.name} onChange={() => {}} disabled hint="Lấy theo công ty của phòng ban." />
          ) : (
            <SelectField label="Công ty" placeholder={companies.loading ? 'Đang tải…' : '— Không chọn —'} options={companies.items.map((c) => ({ value: c.id, label: c.name }))} value={values.companyId} onChange={(v) => set('companyId', v)} error={errors.companyId} />
          )}
        </div>
      </Section>

      <Section title="Lương">
        <div className="grid gap-4 sm:grid-cols-2">
          <TextField label="Lương cơ bản (₫/tháng)" type="number" min={0} step={100000} disabled={locked} hint={locked ? lockedHint : rangeHint} value={values.baseSalary} onChange={(v) => set('baseSalary', v)} error={errors.baseSalary} />
          <TextField label="Phụ cấp cố định (₫/tháng)" type="number" min={0} step={100000} disabled={locked} value={values.allowance} onChange={(v) => set('allowance', v)} error={errors.allowance} />
        </div>
      </Section>

      <Section title="Thông tin cá nhân">
        <div className="grid gap-4 sm:grid-cols-3">
          <SelectField label="Giới tính" placeholder="— Chưa chọn —" options={GENDER_OPTIONS} value={values.gender} onChange={(v) => set('gender', v)} error={errors.gender} />
          <TextField label="Ngày sinh" type="date" value={values.dateOfBirth} onChange={(v) => set('dateOfBirth', v)} error={errors.dateOfBirth} />
          <SelectField label="Tình trạng hôn nhân" placeholder="— Chưa chọn —" options={MARITAL_OPTIONS} value={values.maritalStatus} onChange={(v) => set('maritalStatus', v)} error={errors.maritalStatus} />
          <TextField label="Số CCCD" maxLength={20} inputMode="numeric" value={values.idNumber} onChange={(v) => set('idNumber', v)} error={errors.idNumber} />
          <TextField label="Ngày cấp" type="date" value={values.idIssueDate} onChange={(v) => set('idIssueDate', v)} error={errors.idIssueDate} />
          <TextField label="Nơi cấp" maxLength={100} value={values.idIssuePlace} onChange={(v) => set('idIssuePlace', v)} error={errors.idIssuePlace} />
        </div>
        <TextField label="Địa chỉ" maxLength={255} value={values.address} onChange={(v) => set('address', v)} error={errors.address} />
      </Section>

      <Section title="Thuế và bảo hiểm">
        <div className="grid gap-4 sm:grid-cols-2">
          <TextField label="Mã số thuế cá nhân" maxLength={20} value={values.taxCode} onChange={(v) => set('taxCode', v)} error={errors.taxCode} />
          <TextField label="Số sổ BHXH" maxLength={20} value={values.socialInsuranceNo} onChange={(v) => set('socialInsuranceNo', v)} error={errors.socialInsuranceNo} />
        </div>
      </Section>

      <Section title="Vai trò trên hệ thống">
        <CheckboxGroup
          legend="Vai trò"
          emptyText={roles.loading ? 'Đang tải…' : roles.failed ? 'Bạn không có quyền xem danh sách vai trò.' : 'Chưa có vai trò nào.'}
          options={roleOptions}
          values={values.roleIds}
          onChange={(v) => set('roleIds', v)}
        />
        {!superAdmin && <p className="text-xs text-slate-500">Vai trò khác (Phòng nhân sự, Quản trị viên) do quản trị viên gán.</p>}
      </Section>
    </div>
  )
}
