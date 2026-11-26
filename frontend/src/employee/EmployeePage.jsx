import CrudPage from '../components/CrudPage'
import { TextField } from '../components/Fields'
import { formatDate } from '../config/format'

const EMPTY = { employeeCode: '', fullName: '', email: '', department: '', position: '', hireDate: '' }

const COLUMNS = [
  { key: 'employeeCode', header: 'Mã NV', sortKey: 'employeeCode', className: 'font-mono whitespace-nowrap' },
  { key: 'fullName', header: 'Họ tên', sortKey: 'fullName', className: 'whitespace-nowrap' },
  { key: 'email', header: 'Email', sortKey: 'email' },
  { key: 'department', header: 'Phòng ban', sortKey: 'department', className: 'whitespace-nowrap' },
  { key: 'position', header: 'Vị trí', className: 'whitespace-nowrap' },
  { key: 'hireDate', header: 'Ngày vào làm', sortKey: 'hireDate', className: 'whitespace-nowrap', render: (row) => formatDate(row.hireDate) },
]

function EmployeeForm({ values, set, errors }) {
  return (
    <div className="grid gap-4 sm:grid-cols-2">
      <TextField label="Mã nhân viên" required maxLength={20} value={values.employeeCode} onChange={(v) => set('employeeCode', v)} error={errors.employeeCode} />
      <TextField label="Họ tên" required maxLength={100} value={values.fullName} onChange={(v) => set('fullName', v)} error={errors.fullName} />
      <TextField label="Email" type="email" required maxLength={100} value={values.email} onChange={(v) => set('email', v)} error={errors.email} />
      <TextField label="Phòng ban" required maxLength={100} value={values.department} onChange={(v) => set('department', v)} error={errors.department} />
      <TextField label="Vị trí" maxLength={100} value={values.position} onChange={(v) => set('position', v)} error={errors.position} />
      <TextField label="Ngày vào làm" type="date" value={values.hireDate} onChange={(v) => set('hireDate', v)} error={errors.hireDate} />
    </div>
  )
}

export default function EmployeePage() {
  return (
    <CrudPage
      resource="/api/employees"
      names={{ title: 'Nhân viên', singular: 'nhân viên' }}
      description="Hồ sơ nhân viên của doanh nghiệp."
      searchPlaceholder="Tìm theo mã, họ tên, email, phòng ban…"
      columns={COLUMNS}
      emptyValues={EMPTY}
      toValues={(row) => ({ ...row, position: row.position || '', hireDate: row.hireDate || '' })}
      toPayload={({ employeeCode, fullName, email, department, position, hireDate }) => ({
        employeeCode, fullName, email, department, position, hireDate: hireDate || null,
      })}
      Form={EmployeeForm}
      rowLabel={(row) => `${row.employeeCode} – ${row.fullName}`}
    />
  )
}
