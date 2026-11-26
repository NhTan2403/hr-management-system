import CrudPage from '../components/CrudPage'
import { formatDate } from '../config/format'

const COLUMNS = [
  { key: 'fullName', header: 'Họ tên', sortKey: 'fullName', className: 'whitespace-nowrap' },
  { key: 'email', header: 'Email', sortKey: 'email', render: (r) => <a href={`mailto:${r.email}`} className="text-brand-700 underline">{r.email}</a> },
  { key: 'department', header: 'Phòng ban', sortKey: 'department', className: 'whitespace-nowrap' },
  { key: 'position', header: 'Vị trí', className: 'whitespace-nowrap', render: (r) => r.position || '—' },
  { key: 'hireDate', header: 'Ngày vào làm', className: 'whitespace-nowrap', render: (r) => formatDate(r.hireDate) },
]

/** Danh bạ chỉ xem cho nhân viên; thêm/sửa/xóa nằm ở trang quản trị. */
export default function DirectoryPage() {
  return (
    <CrudPage
      readOnly
      resource="/api/employees"
      names={{ title: 'Danh bạ nhân viên', singular: 'nhân viên' }}
      description="Thông tin liên hệ của đồng nghiệp."
      searchPlaceholder="Tìm theo họ tên, email, phòng ban…"
      defaultSort="fullName,asc"
      columns={COLUMNS}
      rowLabel={(r) => r.fullName}
    />
  )
}
