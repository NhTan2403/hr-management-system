import { useAuth } from '../auth/AuthContext'
import Avatar from '../components/Avatar'
import CrudPage from '../components/CrudPage'
import { CheckboxGroup, SelectField, TextField } from '../components/Fields'
import ImageUpload from '../components/ImageUpload'
import useOptions from '../components/useOptions'
import { GENDER_LABELS, GENDER_OPTIONS } from '../config/format'

const EMPTY = { name: '', email: '', password: '', age: '', gender: '', address: '', avatar: '', companyId: '', roleIds: [] }

const COLUMNS = [
  {
    key: 'name',
    header: 'Người dùng',
    sortKey: 'name',
    render: (row) => (
      <span className="flex items-center gap-3">
        <Avatar src={row.avatar} name={row.name} />
        <span>
          <span className="block font-medium">{row.name}</span>
          <span className="block text-xs text-slate-500">{row.email}</span>
          {row.mustChangePassword && <span className="block text-xs text-amber-700">Chưa đổi mật khẩu tạm</span>}
        </span>
      </span>
    ),
  },
  { key: 'company', header: 'Công ty', render: (row) => row.company?.name || '—' },
  {
    key: 'roles',
    header: 'Vai trò',
    render: (row) =>
      row.roles.length ? (
        <span className="flex flex-wrap gap-1">
          {row.roles.map((role) => (
            <span key={role.id} className="rounded-full bg-brand-50 px-2 py-0.5 text-xs font-medium text-brand-700">
              {role.name}
            </span>
          ))}
        </span>
      ) : (
        '—'
      ),
  },
  { key: 'gender', header: 'Giới tính', render: (row) => GENDER_LABELS[row.gender] || '—' },
  { key: 'age', header: 'Tuổi', sortKey: 'age' },
]

function UserForm({ values, set, errors, editing }) {
  const companies = useOptions('/api/companies')
  const roles = useOptions('/api/roles')
  return (
    <div className="space-y-4">
      <ImageUpload label="Ảnh đại diện" folder="avatars" name={values.name} value={values.avatar} onChange={(v) => set('avatar', v)} />
      <div className="grid gap-4 sm:grid-cols-2">
        <TextField label="Họ tên" required maxLength={100} value={values.name} onChange={(v) => set('name', v)} error={errors.name} />
        <TextField
          label="Email"
          type="email"
          required
          maxLength={255}
          disabled={editing}
          hint={editing ? 'Email đăng nhập không đổi được.' : undefined}
          value={values.email}
          onChange={(v) => set('email', v)}
          error={errors.email}
        />
        {!editing && (
          <TextField label="Mật khẩu tạm" type="password" required minLength={8} maxLength={72} autoComplete="new-password" hint="Ít nhất 8 ký tự. Người dùng phải đổi mật khẩu này ở lần đăng nhập đầu." value={values.password} onChange={(v) => set('password', v)} error={errors.password} />
        )}
        <TextField label="Tuổi" type="number" min={0} max={150} value={values.age} onChange={(v) => set('age', v)} error={errors.age} />
        <SelectField label="Giới tính" placeholder="— Chưa chọn —" options={GENDER_OPTIONS} value={values.gender} onChange={(v) => set('gender', v)} error={errors.gender} />
        <SelectField
          label="Công ty"
          placeholder={companies.loading ? 'Đang tải…' : '— Không thuộc công ty nào —'}
          hint={companies.failed ? 'Bạn không có quyền xem danh sách công ty.' : undefined}
          options={companies.items.map((c) => ({ value: c.id, label: c.name }))}
          value={values.companyId}
          onChange={(v) => set('companyId', v)}
          error={errors.companyId}
        />
      </div>
      <TextField label="Địa chỉ" maxLength={255} value={values.address} onChange={(v) => set('address', v)} error={errors.address} />
      <CheckboxGroup
        legend="Vai trò"
        emptyText={roles.loading ? 'Đang tải…' : roles.failed ? 'Bạn không có quyền xem danh sách vai trò.' : 'Chưa có vai trò nào.'}
        options={roles.items.map((r) => ({ value: r.id, label: r.name, note: r.description }))}
        values={values.roleIds}
        onChange={(v) => set('roleIds', v)}
      />
    </div>
  )
}

function toPayload(values, editing) {
  const payload = {
    name: values.name,
    age: values.age === '' ? null : Number(values.age),
    gender: values.gender || null,
    address: values.address,
    avatar: values.avatar,
    companyId: values.companyId === '' ? null : Number(values.companyId),
    roleIds: values.roleIds,
  }
  return editing ? payload : { ...payload, email: values.email, password: values.password }
}

export default function UserPage() {
  const { user } = useAuth()
  return (
    <CrudPage
      resource="/api/users"
      names={{ title: 'Người dùng', singular: 'người dùng' }}
      description="Tài khoản đăng nhập hệ thống và vai trò của từng người."
      searchPlaceholder="Tìm theo họ tên hoặc email…"
      columns={COLUMNS}
      emptyValues={EMPTY}
      toValues={(row) => ({
        name: row.name,
        email: row.email,
        password: '',
        age: row.age ?? '',
        gender: row.gender || '',
        address: row.address || '',
        avatar: row.avatar || '',
        companyId: row.company?.id ?? '',
        roleIds: row.roles.map((r) => r.id),
      })}
      toPayload={toPayload}
      Form={UserForm}
      rowLabel={(row) => `${row.name} (${row.email})`}
      canDelete={(row) => row.id !== user.id}
      modalSize="max-w-2xl"
    />
  )
}
