import CrudPage from '../components/CrudPage'
import { CheckboxGroup, TextField } from '../components/Fields'
import useOptions from '../components/useOptions'

const SUPER_ADMIN = 'SUPER_ADMIN'
const EMPTY = { name: '', description: '', permissionIds: [] }

const COLUMNS = [
  { key: 'name', header: 'Vai trò', sortKey: 'name', className: 'font-medium whitespace-nowrap' },
  { key: 'description', header: 'Mô tả' },
  {
    key: 'permissions',
    header: 'Số quyền',
    className: 'whitespace-nowrap',
    render: (row) => (row.name === SUPER_ADMIN ? 'Toàn quyền' : row.permissions.length),
  },
]

function RoleForm({ values, set, errors, editing }) {
  const permissions = useOptions('/api/permissions')
  const isSuperAdmin = editing && values.name === SUPER_ADMIN

  // Gom quyền theo nhóm chức năng để dễ chọn
  const groups = new Map()
  for (const p of permissions.items) {
    if (!groups.has(p.module)) groups.set(p.module, [])
    groups.get(p.module).push({ value: p.id, label: p.name, note: `${p.method} ${p.apiPath}` })
  }

  return (
    <div className="space-y-4">
      <TextField
        label="Tên vai trò"
        required
        maxLength={100}
        pattern="[A-Za-z][A-Za-z0-9_]*"
        disabled={isSuperAdmin}
        hint="Chữ không dấu, số và dấu gạch dưới; sẽ được lưu ở dạng chữ hoa. Ví dụ: HR_MANAGER"
        value={values.name}
        onChange={(v) => set('name', v)}
        error={errors.name}
      />
      <TextField label="Mô tả" maxLength={255} value={values.description} onChange={(v) => set('description', v)} error={errors.description} />
      {isSuperAdmin ? (
        <p className="rounded-md bg-brand-50 px-3 py-2 text-sm text-brand-700">SUPER_ADMIN luôn có toàn quyền, không cần gán từng quyền.</p>
      ) : permissions.loading ? (
        <p className="text-sm text-slate-500">Đang tải danh sách quyền…</p>
      ) : permissions.failed ? (
        <p className="text-sm text-slate-500">Bạn không có quyền xem danh sách quyền nên không gán được quyền cho vai trò.</p>
      ) : (
        <div className="space-y-4">
          <p className="text-sm font-medium text-slate-700">Quyền của vai trò ({values.permissionIds.length} đã chọn)</p>
          {[...groups].map(([module, options]) => (
            <div key={module} className="rounded-md border border-slate-200 p-3">
              <CheckboxGroup
                legend={module}
                options={options}
                // Mỗi nhóm chỉ đổi phần của mình, giữ nguyên lựa chọn ở các nhóm khác
                values={values.permissionIds.filter((id) => options.some((o) => o.value === id))}
                onChange={(selected) =>
                  set('permissionIds', [...values.permissionIds.filter((id) => !options.some((o) => o.value === id)), ...selected])
                }
              />
            </div>
          ))}
        </div>
      )}
    </div>
  )
}

export default function RolePage() {
  return (
    <CrudPage
      resource="/api/roles"
      names={{ title: 'Vai trò', singular: 'vai trò' }}
      description="Vai trò gom các quyền lại để gán cho người dùng. Thay đổi có hiệu lực ngay, không cần đăng nhập lại."
      searchPlaceholder="Tìm theo tên hoặc mô tả…"
      defaultSort="id,asc"
      columns={COLUMNS}
      emptyValues={EMPTY}
      toValues={(row) => ({ name: row.name, description: row.description || '', permissionIds: row.permissions.map((p) => p.id) })}
      toPayload={(values) => values}
      Form={RoleForm}
      rowLabel={(row) => row.name}
      canDelete={(row) => row.name !== SUPER_ADMIN}
      modalSize="max-w-2xl"
    />
  )
}
