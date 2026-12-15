import { useCallback, useEffect, useRef, useState } from 'react'
import { useAuth } from '../auth/AuthContext'
import Avatar from '../components/Avatar'
import Button from '../components/Button'
import DataTable, { Pagination } from '../components/DataTable'
import { TextField } from '../components/Fields'
import Modal from '../components/Modal'
import { EmptyState } from '../components/States'
import { useToast } from '../components/Toast'
import useScopedDepartments from '../components/useScopedDepartments'
import { errorMessage, fieldErrors, http } from '../config/api'
import { formatDays } from '../config/format'

/** Phòng nhân sự xem quỹ phép năm của từng nhân viên và chỉnh số ngày được cấp. */
export default function LeaveBalancePage() {
  const { can, user } = useAuth()
  const toast = useToast()
  const canEdit = can('PUT', '/api/leave-balances/0')
  const departments = useScopedDepartments()
  const thisYear = new Date().getFullYear()

  const [query, setQuery] = useState({ page: 1, year: thisYear, keyword: '', departmentId: '' })
  const [search, setSearch] = useState('')
  const [data, setData] = useState({ result: [], meta: null })
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const requestId = useRef(0)

  const load = useCallback(async () => {
    const id = ++requestId.current
    setLoading(true)
    setError('')
    try {
      const params = { page: query.page, size: 20, year: query.year }
      if (query.keyword) params.keyword = query.keyword
      if (query.departmentId) params.departmentId = query.departmentId
      const response = await http.get('/api/leave-balances', { params })
      if (id === requestId.current) setData(response.data)
    } catch (e) {
      if (id === requestId.current) setError(errorMessage(e))
    } finally {
      if (id === requestId.current) setLoading(false)
    }
  }, [query])

  useEffect(() => { load() }, [load])
  useEffect(() => {
    const timer = setTimeout(() => setQuery((q) => (q.keyword === search.trim() ? q : { ...q, keyword: search.trim(), page: 1 })), 350)
    return () => clearTimeout(timer)
  }, [search])

  // ----- Sửa số ngày được cấp -----
  const [editing, setEditing] = useState(null)
  const [days, setDays] = useState('')
  const [formError, setFormError] = useState('')
  const [fieldError, setFieldError] = useState('')
  const [saving, setSaving] = useState(false)

  function open(row) {
    setEditing(row)
    setDays(String(row.entitledDays))
    setFormError('')
    setFieldError('')
  }

  async function save(event) {
    event.preventDefault()
    setSaving(true)
    setFormError('')
    setFieldError('')
    try {
      await http.put(`/api/leave-balances/${editing.id}`, { entitledDays: days === '' ? null : Number(days) })
      toast(`Đã cập nhật phép năm ${editing.year} của ${editing.user.name}.`)
      setEditing(null)
      await load()
    } catch (e) {
      const byField = fieldErrors(e)
      if (byField.entitledDays) setFieldError(byField.entitledDays)
      else setFormError(errorMessage(e))
    } finally {
      setSaving(false)
    }
  }

  const columns = [
    {
      key: 'user', header: 'Nhân viên',
      render: (r) => (
        <span className="flex items-center gap-2">
          <Avatar src={r.user.avatar} name={r.user.name} />
          <span className="min-w-0">
            <span className="block font-medium">{r.user.name}</span>
            <span className="block text-xs text-slate-500">{[r.user.employeeCode, r.user.department?.name].filter(Boolean).join(' · ')}</span>
          </span>
        </span>
      ),
    },
    {
      key: 'entitled', header: 'Được cấp', className: 'text-right tabular-nums whitespace-nowrap',
      render: (r) => (
        <>
          {formatDays(r.entitledDays)}
          {Number(r.entitledDays) !== Number(r.defaultDays) && <span className="block text-xs text-amber-700">theo chính sách: {formatDays(r.defaultDays)}</span>}
        </>
      ),
    },
    { key: 'used', header: 'Đã nghỉ', className: 'text-right tabular-nums', render: (r) => formatDays(r.usedDays) },
    { key: 'pending', header: 'Đang chờ duyệt', className: 'text-right tabular-nums', render: (r) => (Number(r.pendingDays) ? formatDays(r.pendingDays) : '—') },
    {
      key: 'remaining', header: 'Còn lại', className: 'text-right tabular-nums',
      render: (r) => <span className={`font-semibold ${Number(r.remainingDays) <= 2 ? 'text-amber-700' : 'text-emerald-700'}`}>{formatDays(r.remainingDays)}</span>,
    },
  ]
  if (canEdit) {
    columns.push({
      key: '_actions', header: <span className="sr-only">Thao tác</span>, className: 'text-right',
      // Không tự sửa số ngày phép của chính mình
      render: (r) => r.user.id !== user.id && <Button variant="ghost" size="sm" className="text-brand-700" onClick={() => open(r)}>Sửa</Button>,
    })
  }

  return (
    <div className="space-y-4">
      <div>
        <h1 className="text-xl font-semibold">Quỹ phép năm</h1>
        <p className="mt-0.5 text-sm text-slate-500">
          Mặc định 12 ngày, cộng 1 ngày cho mỗi đủ 5 năm làm việc; người vào làm trong năm tính theo số tháng còn lại. Thực tập sinh không có phép năm.
          Số ngày đã nghỉ tự tính từ đơn phép năm đã duyệt.
        </p>
      </div>

      <section className="rounded-lg border border-slate-200 bg-white shadow-sm">
        <div className="flex flex-wrap items-center gap-3 border-b border-slate-200 p-3">
          <div role="group" aria-label="Chọn năm" className="flex gap-1">
            {[thisYear - 1, thisYear, thisYear + 1].map((y) => (
              <button key={y} type="button" aria-pressed={query.year === y} onClick={() => setQuery((q) => ({ ...q, year: y, page: 1 }))}
                className={`rounded-md px-3 py-1.5 text-sm font-medium focus-visible:outline-2 focus-visible:outline-brand-600 ${query.year === y ? 'bg-brand-600 text-white' : 'text-slate-600 hover:bg-slate-100'}`}>
                Năm {y}
              </button>
            ))}
          </div>
          <label className="sr-only" htmlFor="balance-dept">Phòng ban</label>
          <select id="balance-dept" value={query.departmentId} onChange={(e) => setQuery((q) => ({ ...q, departmentId: e.target.value, page: 1 }))}
            className="max-w-56 rounded-md border border-slate-300 px-2 py-2 text-sm outline-none focus:border-brand-500 focus:ring-2 focus:ring-brand-200">
            <option value="">Mọi phòng ban</option>
            {departments.items.map((d) => <option key={d.id} value={d.id}>{d.name}</option>)}
          </select>
          <label className="sr-only" htmlFor="balance-search">Tìm nhân viên</label>
          <input id="balance-search" type="search" value={search} onChange={(e) => setSearch(e.target.value)} placeholder="Tìm theo tên, mã nhân viên…"
            className="w-full rounded-md border border-slate-300 px-3 py-2 text-sm outline-none focus:border-brand-500 focus:ring-2 focus:ring-brand-200 sm:ml-auto sm:max-w-xs" />
        </div>
        <DataTable
          caption={`Quỹ phép năm ${query.year}`}
          columns={columns}
          rows={data.result}
          loading={loading}
          error={error}
          onRetry={load}
          empty={
            query.keyword
              ? <EmptyState title={`Không có nhân viên nào khớp “${query.keyword}”`} action={<Button variant="secondary" onClick={() => setSearch('')}>Xóa từ khóa</Button>} />
              : <EmptyState title={`Chưa có quỹ phép năm ${query.year}`} description={query.year > thisYear ? 'Quỹ phép năm sau được tạo tự động vào ngày 1/1, hoặc khi nhân viên gửi đơn nghỉ cho năm đó.' : undefined} />
          }
        />
        <Pagination meta={data.meta} disabled={loading} onPageChange={(page) => setQuery((q) => ({ ...q, page }))} />
      </section>

      <Modal open={editing !== null} title="Sửa số ngày phép được cấp" onClose={() => setEditing(null)} busy={saving}>
        {editing && (
          <form onSubmit={save} className="space-y-4">
            <dl className="grid grid-cols-[auto_1fr] gap-x-4 gap-y-1 rounded-md bg-slate-50 p-3 text-sm">
              <dt className="text-slate-500">Nhân viên</dt><dd>{editing.user.name}</dd>
              <dt className="text-slate-500">Năm</dt><dd>{editing.year}</dd>
              <dt className="text-slate-500">Theo chính sách</dt><dd>{formatDays(editing.defaultDays)} ngày</dd>
              <dt className="text-slate-500">Đã nghỉ / đang chờ</dt><dd>{formatDays(editing.usedDays)} / {formatDays(editing.pendingDays)} ngày</dd>
            </dl>
            <TextField label="Số ngày được cấp" type="number" required min={0} max={60} step={0.5} value={days} onChange={setDays} error={fieldError}
              hint="Ví dụ cộng thêm ngày phép thưởng, hoặc phép năm trước chuyển sang. Không nhỏ hơn số đã nghỉ + đang chờ." />
            {formError && <p role="alert" className="rounded-md bg-red-50 px-3 py-2 text-sm text-red-700">{formError}</p>}
            <div className="flex justify-end gap-2 pt-1">
              <Button variant="secondary" onClick={() => setEditing(null)} disabled={saving}>Hủy</Button>
              <Button type="submit" loading={saving} loadingText="Đang lưu…">Lưu</Button>
            </div>
          </form>
        )}
      </Modal>
    </div>
  )
}
