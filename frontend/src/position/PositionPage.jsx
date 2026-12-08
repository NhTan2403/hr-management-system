import CrudPage from '../components/CrudPage'
import { SelectField, TextAreaField, TextField } from '../components/Fields'
import useOptions from '../components/useOptions'
import { formatSalaryRange } from '../config/format'

const EMPTY = { code: '', name: '', description: '', minSalary: '', maxSalary: '', departmentId: '' }

const COLUMNS = [
  {
    key: 'name',
    header: 'Vị trí',
    sortKey: 'name',
    render: (row) => (
      <span>
        <span className="block font-medium">{row.name}</span>
        <span className="block text-xs text-slate-500">{row.code}</span>
      </span>
    ),
  },
  { key: 'salary', header: 'Khung lương', sortKey: 'minSalary', className: 'whitespace-nowrap tabular-nums', render: (row) => formatSalaryRange(row.minSalary, row.maxSalary) },
  { key: 'department', header: 'Phòng ban', render: (row) => row.department?.name || <span className="text-slate-400">Dùng chung</span> },
  { key: 'employeeCount', header: 'Đang giữ', className: 'whitespace-nowrap tabular-nums', render: (row) => `${row.employeeCount} người` },
]

function PositionForm({ values, set, errors }) {
  const departments = useOptions('/api/departments')
  return (
    <div className="space-y-4">
      <div className="grid gap-4 sm:grid-cols-3">
        <TextField label="Mã vị trí" required maxLength={20} hint="Ví dụ: LTV" value={values.code} onChange={(v) => set('code', v)} error={errors.code} />
        <div className="sm:col-span-2">
          <TextField label="Tên vị trí" required maxLength={100} value={values.name} onChange={(v) => set('name', v)} error={errors.name} />
        </div>
      </div>
      <div className="grid gap-4 sm:grid-cols-3">
        <TextField label="Lương tối thiểu (₫)" type="number" min={0} step={100000} value={values.minSalary} onChange={(v) => set('minSalary', v)} error={errors.minSalary} />
        <TextField label="Lương tối đa (₫)" type="number" min={0} step={100000} value={values.maxSalary} onChange={(v) => set('maxSalary', v)} error={errors.maxSalary} />
        <SelectField
          label="Thuộc phòng ban"
          placeholder={departments.loading ? 'Đang tải…' : '— Dùng chung —'}
          options={departments.items.map((d) => ({ value: d.id, label: d.name }))}
          value={values.departmentId}
          onChange={(v) => set('departmentId', v)}
        />
      </div>
      <p className="text-xs text-slate-500">Lương của nhân viên giữ vị trí này phải nằm trong khung. Để trống nếu chưa áp dụng khung lương.</p>
      <TextAreaField label="Mô tả, yêu cầu công việc" rows={4} value={values.description} onChange={(v) => set('description', v)} error={errors.description} />
    </div>
  )
}

const num = (v) => (v === '' || v === null || v === undefined ? null : Number(v))

export default function PositionPage() {
  return (
    <CrudPage
      resource="/api/positions"
      names={{ title: 'Vị trí công việc', singular: 'vị trí' }}
      description="Chức danh, mô tả công việc và khung lương tối thiểu – tối đa."
      searchPlaceholder="Tìm theo tên hoặc mã vị trí…"
      defaultSort="code,asc"
      columns={COLUMNS}
      emptyValues={EMPTY}
      toValues={(row) => ({
        code: row.code,
        name: row.name,
        description: row.description || '',
        minSalary: row.minSalary ?? '',
        maxSalary: row.maxSalary ?? '',
        departmentId: row.department?.id ?? '',
      })}
      toPayload={(v) => ({ code: v.code, name: v.name, description: v.description, minSalary: num(v.minSalary), maxSalary: num(v.maxSalary), departmentId: num(v.departmentId) })}
      Form={PositionForm}
      rowLabel={(row) => `${row.name} (${row.code})`}
      modalSize="max-w-2xl"
    />
  )
}
