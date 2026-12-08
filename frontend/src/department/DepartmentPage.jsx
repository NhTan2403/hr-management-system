import { Link } from 'react-router-dom'
import Avatar from '../components/Avatar'
import CrudPage from '../components/CrudPage'
import { SelectField, TextAreaField, TextField } from '../components/Fields'
import useOptions from '../components/useOptions'

const EMPTY = { code: '', name: '', description: '', parentId: '', managerId: '', companyId: '' }

const COLUMNS = [
  {
    key: 'name',
    header: 'Phòng ban',
    sortKey: 'name',
    render: (row) => (
      <span>
        <span className="block font-medium">{row.name}</span>
        <span className="block text-xs text-slate-500">
          {row.code}
          {row.parent && <> · thuộc {row.parent.name}</>}
        </span>
      </span>
    ),
  },
  {
    key: 'manager',
    header: 'Trưởng phòng',
    render: (row) =>
      row.manager ? (
        <span className="flex items-center gap-2">
          <Avatar name={row.manager.name} size="size-7" />
          {row.manager.name}
        </span>
      ) : (
        <span className="text-slate-400">Chưa có</span>
      ),
  },
  {
    key: 'employeeCount',
    header: 'Nhân sự',
    className: 'whitespace-nowrap tabular-nums',
    render: (row) => (
      <Link to={`/admin/employees?departmentId=${row.id}`} className="text-brand-700 hover:underline">
        {row.employeeCount} người
      </Link>
    ),
  },
  { key: 'company', header: 'Công ty', render: (row) => row.company?.name || '—' },
]

function DepartmentForm({ values, set, errors, row }) {
  const departments = useOptions('/api/departments')
  const people = useOptions('/api/users')
  const companies = useOptions('/api/companies')
  // Không cho chọn chính phòng đang sửa làm phòng cha (backend còn chặn cả phòng con, cháu)
  const parents = departments.items.filter((d) => d.id !== row?.id)
  // Trưởng phòng phải là nhân viên đang làm việc thuộc chính phòng này
  const members = row?.id ? people.items.filter((u) => u.status !== 'RESIGNED' && u.department?.id === row.id) : []
  return (
    <div className="space-y-4">
      <div className="grid gap-4 sm:grid-cols-3">
        <TextField label="Mã phòng" required maxLength={20} hint="Ví dụ: KD-HN" value={values.code} onChange={(v) => set('code', v)} error={errors.code} />
        <div className="sm:col-span-2">
          <TextField label="Tên phòng ban" required maxLength={100} value={values.name} onChange={(v) => set('name', v)} error={errors.name} />
        </div>
      </div>
      <div className="grid gap-4 sm:grid-cols-2">
        <SelectField
          label="Thuộc phòng"
          placeholder={departments.loading ? 'Đang tải…' : '— Cấp cao nhất —'}
          options={parents.map((d) => ({ value: d.id, label: `${d.name} (${d.code})` }))}
          value={values.parentId}
          onChange={(v) => set('parentId', v)}
          error={errors.parentId}
        />
        <SelectField
          label="Trưởng phòng"
          disabled={!row?.id}
          placeholder={people.loading ? 'Đang tải…' : '— Chưa có —'}
          hint={
            people.failed ? 'Bạn không có quyền xem danh sách nhân sự.'
              : !row?.id ? 'Tạo phòng xong, chuyển nhân viên vào phòng rồi chọn trưởng phòng.'
                : members.length === 0 ? 'Phòng chưa có nhân viên nào để chọn.' : 'Chỉ chọn được nhân viên thuộc phòng này.'
          }
          options={members.map((u) => ({ value: u.id, label: u.employeeCode ? `${u.name} (${u.employeeCode})` : u.name }))}
          value={values.managerId}
          onChange={(v) => set('managerId', v)}
          error={errors.managerId}
        />
        <SelectField
          label="Công ty"
          placeholder={companies.loading ? 'Đang tải…' : '— Không chọn —'}
          options={companies.items.map((c) => ({ value: c.id, label: c.name }))}
          value={values.companyId}
          onChange={(v) => set('companyId', v)}
          error={errors.companyId}
        />
      </div>
      <TextAreaField label="Mô tả" maxLength={500} value={values.description} onChange={(v) => set('description', v)} error={errors.description} />
    </div>
  )
}

const num = (v) => (v === '' || v === null || v === undefined ? null : Number(v))

export default function DepartmentPage() {
  return (
    <CrudPage
      resource="/api/departments"
      names={{ title: 'Phòng ban', singular: 'phòng ban' }}
      description="Cơ cấu phòng ban nhiều cấp và trưởng phòng. Xem dạng cây ở trang Sơ đồ tổ chức."
      searchPlaceholder="Tìm theo tên hoặc mã phòng…"
      defaultSort="code,asc"
      columns={COLUMNS}
      emptyValues={EMPTY}
      toValues={(row) => ({
        code: row.code,
        name: row.name,
        description: row.description || '',
        parentId: row.parent?.id ?? '',
        managerId: row.manager?.id ?? '',
        companyId: row.company?.id ?? '',
      })}
      toPayload={(v) => ({ code: v.code, name: v.name, description: v.description, parentId: num(v.parentId), managerId: num(v.managerId), companyId: num(v.companyId) })}
      Form={DepartmentForm}
      rowLabel={(row) => `${row.name} (${row.code})`}
      modalSize="max-w-2xl"
    />
  )
}
