import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import Avatar from '../components/Avatar'
import Button from '../components/Button'
import DataTable, { Pagination } from '../components/DataTable'
import Modal from '../components/Modal'
import { EmptyState } from '../components/States'
import { useToast } from '../components/Toast'
import useScopedDepartments from '../components/useScopedDepartments'
import { errorMessage, fieldErrors, http } from '../config/api'
import {
  EMPLOYEE_STATUS_DOT, EMPLOYEE_STATUS_LABELS, EMPLOYEE_STATUS_OPTIONS, EMPLOYMENT_TYPE_LABELS, EMPLOYMENT_TYPE_OPTIONS,
  GENDER_LABELS, MARITAL_LABELS, age, formatDate, formatMoney, seniority,
} from '../config/format'
import EmployeeForm, { EMPTY_EMPLOYEE, employeeToPayload } from './EmployeeForm'

const PAGE_SIZE = 15

export function StatusDot({ status }) {
  return (
    <span className="inline-flex items-center gap-1.5 whitespace-nowrap">
      <span aria-hidden="true" className={`size-2 rounded-full ${EMPLOYEE_STATUS_DOT[status]}`} />
      {EMPLOYEE_STATUS_LABELS[status]}
    </span>
  )
}

const nameColumn = {
  key: 'name',
  header: 'Nhân sự',
  sortKey: 'name',
  render: (row) => (
    <Link to={`/admin/employees/${row.id}`} className="group flex min-w-48 items-center gap-3 focus-visible:outline-2 focus-visible:outline-brand-600">
      <Avatar src={row.avatar} name={row.name} />
      <span>
        <span className="block font-medium text-slate-900 group-hover:text-brand-700 group-hover:underline">{row.name}</span>
        <span className="block text-xs text-slate-500">{row.email}</span>
      </span>
    </Link>
  ),
}

const dash = (v) => v || '—'

/** Các nhóm cột như danh sách nhân sự của Base: mỗi tab đổi bộ cột hiển thị. */
const TABS = [
  {
    key: 'overview',
    label: 'Tổng quan',
    columns: [
      nameColumn,
      { key: 'employeeCode', header: 'Mã NV', sortKey: 'employeeCode', className: 'whitespace-nowrap', render: (r) => dash(r.employeeCode) },
      { key: 'status', header: 'Tình trạng', render: (r) => <StatusDot status={r.status} /> },
      { key: 'seniority', header: 'Thâm niên', sortKey: 'startDate', className: 'whitespace-nowrap', render: (r) => seniority(r.startDate, r.resignDate) },
      { key: 'position', header: 'Chức danh', render: (r) => dash(r.position?.name) },
      { key: 'department', header: 'Phòng ban', render: (r) => dash(r.department?.name) },
      { key: 'type', header: 'Loại', className: 'whitespace-nowrap', render: (r) => dash(EMPLOYMENT_TYPE_LABELS[r.employmentType]) },
    ],
  },
  {
    key: 'salary',
    label: 'Lương và phúc lợi',
    columns: [
      nameColumn,
      { key: 'baseSalary', header: 'Lương cơ bản', sortKey: 'baseSalary', className: 'whitespace-nowrap text-right tabular-nums', render: (r) => formatMoney(r.baseSalary) },
      { key: 'allowance', header: 'Phụ cấp', className: 'whitespace-nowrap text-right tabular-nums', render: (r) => formatMoney(r.allowance) },
      { key: 'start', header: 'Ngày bắt đầu', sortKey: 'startDate', className: 'whitespace-nowrap', render: (r) => formatDate(r.startDate) },
      { key: 'official', header: 'Ngày chính thức', className: 'whitespace-nowrap', render: (r) => formatDate(r.officialDate) },
      { key: 'type', header: 'Loại', className: 'whitespace-nowrap', render: (r) => dash(EMPLOYMENT_TYPE_LABELS[r.employmentType]) },
    ],
  },
  {
    key: 'tax',
    label: 'Thuế, bảo hiểm, hành chính',
    columns: [
      nameColumn,
      { key: 'taxCode', header: 'Mã số thuế', className: 'whitespace-nowrap tabular-nums', render: (r) => dash(r.taxCode) },
      { key: 'si', header: 'Số sổ BHXH', className: 'whitespace-nowrap tabular-nums', render: (r) => dash(r.socialInsuranceNo) },
      { key: 'deps', header: 'Người phụ thuộc', className: 'whitespace-nowrap', render: (r) => (r.dependentsCount ? `${r.dependentsCount} người` : '—') },
      { key: 'idNumber', header: 'Số CCCD', className: 'whitespace-nowrap tabular-nums', render: (r) => dash(r.idNumber) },
      { key: 'idIssue', header: 'Ngày cấp', className: 'whitespace-nowrap', render: (r) => formatDate(r.idIssueDate) },
    ],
  },
  {
    key: 'personal',
    label: 'Cá nhân và liên lạc',
    columns: [
      nameColumn,
      { key: 'phone', header: 'Điện thoại', className: 'whitespace-nowrap', render: (r) => (r.phone ? <a href={`tel:${r.phone.replace(/\s/g, '')}`} className="text-brand-700 hover:underline">{r.phone}</a> : '—') },
      { key: 'gender', header: 'Giới tính', render: (r) => dash(GENDER_LABELS[r.gender]) },
      { key: 'dob', header: 'Ngày sinh', sortKey: 'dateOfBirth', className: 'whitespace-nowrap', render: (r) => (r.dateOfBirth ? `${formatDate(r.dateOfBirth)} (${age(r.dateOfBirth)} tuổi)` : '—') },
      { key: 'marital', header: 'Hôn nhân', className: 'whitespace-nowrap', render: (r) => dash(MARITAL_LABELS[r.maritalStatus]) },
      { key: 'address', header: 'Địa chỉ', render: (r) => dash(r.address) },
    ],
  },
]

function FilterSelect({ label, value, onChange, options, allLabel }) {
  return (
    <label className="flex flex-col gap-1 text-xs font-medium text-slate-600">
      {label}
      <select value={value} onChange={(e) => onChange(e.target.value)} className="rounded-md border border-slate-300 bg-white px-2.5 py-2 text-sm font-normal text-slate-800 outline-none focus:border-brand-500 focus:ring-2 focus:ring-brand-200">
        <option value="">{allLabel}</option>
        {options.map((o) => (
          <option key={o.value} value={o.value}>{o.label}</option>
        ))}
      </select>
    </label>
  )
}

/** Danh sách nhân sự: lọc theo tình trạng, phòng ban, loại; nhiều bộ cột; bấm tên để mở hồ sơ. */
export default function EmployeeListPage() {
  const { can } = useAuth()
  const toast = useToast()
  const navigate = useNavigate()
  const [params, setParams] = useSearchParams()
  const departments = useScopedDepartments()

  const filters = {
    status: params.get('status') ?? 'ACTIVE',
    departmentId: params.get('departmentId') ?? '',
    employmentType: params.get('employmentType') ?? '',
  }
  const [tab, setTab] = useState('overview')
  const [search, setSearch] = useState('')
  const [keyword, setKeyword] = useState('')
  const [page, setPage] = useState(1)
  const [sort, setSort] = useState('name,asc')
  const [data, setData] = useState({ result: [], meta: null })
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const requestId = useRef(0)

  const setFilter = (name, value) => {
    const next = new URLSearchParams(params)
    if (value === '' && name !== 'status') next.delete(name)
    else next.set(name, value)
    setParams(next, { replace: true })
    setPage(1)
  }

  const load = useCallback(async () => {
    const id = ++requestId.current
    setLoading(true)
    setError('')
    try {
      const query = { page, size: PAGE_SIZE, sort }
      if (keyword) query.keyword = keyword
      if (filters.status) query.status = filters.status
      if (filters.departmentId) query.departmentId = filters.departmentId
      if (filters.employmentType) query.employmentType = filters.employmentType
      const response = await http.get('/api/users', { params: query })
      if (id === requestId.current) setData(response.data)
    } catch (e) {
      if (id === requestId.current) setError(errorMessage(e))
    } finally {
      if (id === requestId.current) setLoading(false)
    }
  }, [page, sort, keyword, filters.status, filters.departmentId, filters.employmentType])

  useEffect(() => {
    load()
  }, [load])

  useEffect(() => {
    const timer = setTimeout(() => {
      setKeyword((k) => (k === search.trim() ? k : search.trim()))
      setPage(1)
    }, 350)
    return () => clearTimeout(timer)
  }, [search])

  // ----- Thêm nhân sự -----
  const [creating, setCreating] = useState(false)
  const [values, setValues] = useState(EMPTY_EMPLOYEE)
  const [errors, setErrors] = useState({})
  const [formError, setFormError] = useState('')
  const [saving, setSaving] = useState(false)

  function set(name, value) {
    setValues((current) => ({ ...current, [name]: value }))
    setErrors((current) => (current[name] ? { ...current, [name]: undefined } : current))
  }

  async function handleCreate(event) {
    event.preventDefault()
    setSaving(true)
    setFormError('')
    setErrors({})
    try {
      const { data: created } = await http.post('/api/users', employeeToPayload(values, false))
      setCreating(false)
      toast(`Đã thêm ${created.name}. Gửi email và mật khẩu tạm cho nhân viên để đăng nhập lần đầu.`)
      navigate(`/admin/employees/${created.id}`)
    } catch (e) {
      const byField = fieldErrors(e)
      setErrors(byField)
      setFormError(Object.keys(byField).length ? 'Vui lòng kiểm tra lại các ô được đánh dấu.' : errorMessage(e))
    } finally {
      setSaving(false)
    }
  }

  const columns = TABS.find((t) => t.key === tab).columns
  const filtered = keyword || filters.departmentId || filters.employmentType || filters.status

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 className="text-xl font-semibold">Nhân sự</h1>
          <p className="mt-0.5 text-sm text-slate-500">Hồ sơ nhân viên kèm tài khoản đăng nhập. Bấm vào tên để xem hồ sơ đầy đủ.</p>
        </div>
        {can('POST', '/api/users') && (
          <Button onClick={() => { setValues(EMPTY_EMPLOYEE); setErrors({}); setFormError(''); setCreating(true) }}>+ Thêm nhân sự</Button>
        )}
      </div>

      <section className="rounded-lg border border-slate-200 bg-white shadow-sm">
        <div className="grid gap-3 border-b border-slate-200 p-3 sm:grid-cols-2 lg:grid-cols-4">
          <label className="flex flex-col gap-1 text-xs font-medium text-slate-600">
            Tìm kiếm
            <input type="search" value={search} onChange={(e) => setSearch(e.target.value)} placeholder="Tên, email, mã NV, số điện thoại…" className="rounded-md border border-slate-300 px-3 py-2 text-sm font-normal outline-none focus:border-brand-500 focus:ring-2 focus:ring-brand-200" />
          </label>
          <FilterSelect label="Tình trạng" value={filters.status} onChange={(v) => setFilter('status', v)} options={EMPLOYEE_STATUS_OPTIONS} allLabel="Tất cả tình trạng" />
          <FilterSelect label="Phòng ban" value={filters.departmentId} onChange={(v) => setFilter('departmentId', v)} options={departments.items.map((d) => ({ value: String(d.id), label: d.name }))} allLabel="Tất cả phòng ban" />
          <FilterSelect label="Loại nhân sự" value={filters.employmentType} onChange={(v) => setFilter('employmentType', v)} options={EMPLOYMENT_TYPE_OPTIONS} allLabel="Tất cả loại" />
        </div>

        <div role="tablist" aria-label="Nhóm cột" className="flex gap-1 overflow-x-auto border-b border-slate-200 px-3">
          {TABS.map((t) => (
            <button
              key={t.key}
              type="button"
              role="tab"
              aria-selected={tab === t.key}
              onClick={() => setTab(t.key)}
              className={`shrink-0 border-b-2 px-3 py-2.5 text-sm font-medium focus-visible:outline-2 focus-visible:outline-brand-600 ${tab === t.key ? 'border-brand-600 text-brand-700' : 'border-transparent text-slate-500 hover:text-slate-800'}`}
            >
              {t.label}
            </button>
          ))}
        </div>

        <DataTable
          caption="Danh sách nhân sự"
          columns={columns}
          rows={data.result}
          loading={loading}
          error={error}
          onRetry={load}
          sort={sort}
          onSortChange={(s) => { setSort(s); setPage(1) }}
          empty={
            <EmptyState
              title={filtered ? 'Không có nhân sự phù hợp' : 'Chưa có nhân sự nào'}
              description={filtered ? 'Thử đổi bộ lọc hoặc từ khóa tìm kiếm.' : 'Bấm "Thêm nhân sự" để tạo hồ sơ đầu tiên.'}
            />
          }
        />
        <Pagination meta={data.meta} onPageChange={setPage} disabled={loading} />
      </section>

      <Modal open={creating} title="Thêm nhân sự" onClose={() => setCreating(false)} busy={saving} size="max-w-3xl">
        <form onSubmit={handleCreate} className="space-y-4" noValidate>
          <EmployeeForm values={values} set={set} errors={errors} editing={null} />
          {formError && <p role="alert" className="rounded-md bg-red-50 px-3 py-2 text-sm text-red-700">{formError}</p>}
          <div className="flex justify-end gap-2 border-t border-slate-200 pt-4">
            <Button variant="secondary" onClick={() => setCreating(false)} disabled={saving}>Hủy</Button>
            <Button type="submit" loading={saving} loadingText="Đang lưu…">Thêm nhân sự</Button>
          </div>
        </form>
      </Modal>
    </div>
  )
}
