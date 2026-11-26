import Avatar from '../components/Avatar'
import CrudPage from '../components/CrudPage'
import { TextAreaField, TextField } from '../components/Fields'
import ImageUpload from '../components/ImageUpload'
import { formatDateTime } from '../config/format'

const EMPTY = { name: '', address: '', description: '', logo: '' }

const COLUMNS = [
  {
    key: 'name',
    header: 'Công ty',
    sortKey: 'name',
    render: (row) => (
      <span className="flex items-center gap-3">
        <Avatar src={row.logo} name={row.name} square />
        <span className="font-medium">{row.name}</span>
      </span>
    ),
  },
  { key: 'address', header: 'Địa chỉ', sortKey: 'address' },
  { key: 'description', header: 'Mô tả', render: (row) => <span className="line-clamp-2 max-w-sm">{row.description || '—'}</span> },
  { key: 'createdAt', header: 'Ngày tạo', sortKey: 'createdAt', className: 'whitespace-nowrap', render: (row) => formatDateTime(row.createdAt) },
]

function CompanyForm({ values, set, errors }) {
  return (
    <div className="space-y-4">
      <ImageUpload label="Logo" folder="logos" square name={values.name} value={values.logo} onChange={(v) => set('logo', v)} />
      <TextField label="Tên công ty" required maxLength={255} value={values.name} onChange={(v) => set('name', v)} error={errors.name} />
      <TextField label="Địa chỉ" maxLength={255} value={values.address} onChange={(v) => set('address', v)} error={errors.address} />
      <TextAreaField label="Mô tả" maxLength={5000} value={values.description} onChange={(v) => set('description', v)} error={errors.description} />
    </div>
  )
}

export default function CompanyPage() {
  return (
    <CrudPage
      resource="/api/companies"
      names={{ title: 'Công ty', singular: 'công ty' }}
      description="Xóa công ty không xóa người dùng thuộc công ty đó."
      searchPlaceholder="Tìm theo tên hoặc địa chỉ…"
      columns={COLUMNS}
      emptyValues={EMPTY}
      toValues={(row) => ({ name: row.name, address: row.address || '', description: row.description || '', logo: row.logo || '' })}
      toPayload={(values) => values}
      Form={CompanyForm}
      rowLabel={(row) => row.name}
    />
  )
}
