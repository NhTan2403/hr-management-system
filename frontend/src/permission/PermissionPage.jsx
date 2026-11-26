import CrudPage from '../components/CrudPage'
import { SelectField, TextField } from '../components/Fields'

const METHODS = ['GET', 'POST', 'PUT', 'PATCH', 'DELETE']
const EMPTY = { name: '', apiPath: '/api/', method: 'GET', module: '' }

const METHOD_STYLES = {
  GET: 'bg-emerald-50 text-emerald-700',
  POST: 'bg-brand-50 text-brand-700',
  PUT: 'bg-amber-50 text-amber-700',
  PATCH: 'bg-amber-50 text-amber-700',
  DELETE: 'bg-red-50 text-red-700',
}

export function MethodBadge({ method }) {
  return <span className={`rounded px-1.5 py-0.5 font-mono text-xs font-semibold ${METHOD_STYLES[method] || 'bg-slate-100'}`}>{method}</span>
}

const COLUMNS = [
  { key: 'name', header: 'Tên quyền', sortKey: 'name' },
  { key: 'module', header: 'Nhóm', sortKey: 'module' },
  { key: 'method', header: 'Phương thức', sortKey: 'method', render: (row) => <MethodBadge method={row.method} /> },
  { key: 'apiPath', header: 'Đường dẫn API', sortKey: 'apiPath', className: 'font-mono text-xs' },
]

function PermissionForm({ values, set, errors }) {
  return (
    <div className="space-y-4">
      <TextField label="Tên quyền" required maxLength={100} value={values.name} onChange={(v) => set('name', v)} error={errors.name} />
      <div className="grid gap-4 sm:grid-cols-3">
        <SelectField label="Phương thức" required options={METHODS.map((m) => ({ value: m, label: m }))} value={values.method} onChange={(v) => set('method', v)} error={errors.method} />
        <div className="sm:col-span-2">
          <TextField label="Đường dẫn API" required maxLength={255} hint="Ví dụ /api/employees hoặc /api/employees/{id}" value={values.apiPath} onChange={(v) => set('apiPath', v)} error={errors.apiPath} />
        </div>
      </div>
      <TextField label="Nhóm chức năng" required maxLength={100} hint="Ví dụ EMPLOYEE, USER. Dùng để gom nhóm khi gán quyền cho vai trò." value={values.module} onChange={(v) => set('module', v)} error={errors.module} />
    </div>
  )
}

export default function PermissionPage() {
  return (
    <CrudPage
      resource="/api/permissions"
      names={{ title: 'Quyền', singular: 'quyền' }}
      description="Mỗi quyền cho phép gọi một đường dẫn API bằng một phương thức. Xóa quyền sẽ gỡ quyền đó khỏi mọi vai trò."
      searchPlaceholder="Tìm theo tên, đường dẫn hoặc nhóm…"
      defaultSort="module,asc"
      columns={COLUMNS}
      emptyValues={EMPTY}
      toValues={({ name, apiPath, method, module }) => ({ name, apiPath, method, module })}
      toPayload={(values) => values}
      Form={PermissionForm}
      rowLabel={(row) => `${row.name} (${row.method} ${row.apiPath})`}
    />
  )
}
