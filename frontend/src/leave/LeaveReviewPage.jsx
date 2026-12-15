import { useCallback, useEffect, useRef, useState } from 'react'
import { useAuth } from '../auth/AuthContext'
import Button from '../components/Button'
import DataTable, { Pagination } from '../components/DataTable'
import { TextAreaField } from '../components/Fields'
import Modal from '../components/Modal'
import MonthPicker from '../components/MonthPicker'
import { EmptyState, ErrorMessage, Loading } from '../components/States'
import { useToast } from '../components/Toast'
import useScopedDepartments from '../components/useScopedDepartments'
import { errorMessage, http } from '../config/api'
import { daysOfMonth, formatDate, formatDateTime, LEAVE_STATUS_OPTIONS, LEAVE_TYPE_LABELS, LEAVE_TYPE_OPTIONS, monthIso } from '../config/format'
import { daysText, LeaveCalendar } from './LeaveParts'
import LeaveStatus from './LeaveStatus'

const FILTERS = [{ value: '', label: 'Tất cả' }, ...LEAVE_STATUS_OPTIONS]

/** Lịch nghỉ tháng cho người duyệt: đơn đã duyệt và đang chờ. */
function ReviewCalendar({ departments }) {
  const [month, setMonth] = useState(monthIso())
  const [departmentId, setDepartmentId] = useState('')
  const [state, setState] = useState({ loading: true })
  const load = useCallback(async () => {
    setState({ loading: true })
    try {
      const days = daysOfMonth(month)
      const [cal, pre] = await Promise.all([
        http.get('/api/leaves/calendar', { params: { month, departmentId: departmentId || undefined } }),
        http.get('/api/me/leaves/preview', { params: { startDate: days[0], endDate: days[days.length - 1] } }),
      ])
      setState({ leaves: cal.data, holidays: pre.data.holidays })
    } catch (e) {
      setState({ error: errorMessage(e) })
    }
  }, [month, departmentId])
  useEffect(() => { load() }, [load])
  return (
    <section className="space-y-3 rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
      <div className="flex flex-wrap items-center gap-3">
        <MonthPicker value={month} onChange={setMonth} id="review-month" />
        <label className="sr-only" htmlFor="review-cal-dept">Phòng ban</label>
        <select id="review-cal-dept" value={departmentId} onChange={(e) => setDepartmentId(e.target.value)}
          className="max-w-56 rounded-md border border-slate-300 px-2 py-2 text-sm outline-none focus:border-brand-500 focus:ring-2 focus:ring-brand-200">
          <option value="">Mọi phòng ban</option>
          {departments.map((d) => <option key={d.id} value={d.id}>{d.name}</option>)}
        </select>
      </div>
      {state.loading && <Loading text="Đang tải lịch nghỉ…" />}
      {state.error && <ErrorMessage message={state.error} onRetry={load} />}
      {state.leaves && <LeaveCalendar month={month} leaves={state.leaves} holidays={state.holidays} />}
    </section>
  )
}

/** Người duyệt xem đơn nghỉ (Phòng nhân sự: mọi đơn; Trưởng phòng: phòng mình) và duyệt hoặc từ chối. */
export default function LeaveReviewPage() {
  const { can, user } = useAuth()
  const toast = useToast()
  const canReview = can('PUT', '/api/leaves/0/approve')
  const allScope = can('GET', '/api/leave-balances')
  const departments = useScopedDepartments()
  const [tab, setTab] = useState('list')

  const [query, setQuery] = useState({ page: 1, status: 'PENDING', keyword: '', type: '', departmentId: '' })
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
      const params = { page: query.page, size: 10 }
      if (query.status) params.status = query.status
      if (query.keyword) params.keyword = query.keyword
      if (query.type) params.type = query.type
      if (query.departmentId) params.departmentId = query.departmentId
      const response = await http.get('/api/leaves', { params })
      if (id !== requestId.current) return
      if (response.data.result.length === 0 && query.page > 1 && response.data.meta.pages < query.page) {
        setQuery((q) => ({ ...q, page: Math.max(response.data.meta.pages, 1) }))
        return
      }
      setData(response.data)
    } catch (e) {
      if (id === requestId.current) setError(errorMessage(e))
    } finally {
      if (id === requestId.current) setLoading(false)
    }
  }, [query])

  useEffect(() => {
    load()
  }, [load])

  useEffect(() => {
    const timer = setTimeout(() => {
      setQuery((q) => (q.keyword === search.trim() ? q : { ...q, keyword: search.trim(), page: 1 }))
    }, 350)
    return () => clearTimeout(timer)
  }, [search])

  // ----- Duyệt / từ chối -----
  const [reviewing, setReviewing] = useState(null) // { leave, approve }
  const [note, setNote] = useState('')
  const [reviewError, setReviewError] = useState('')
  const [saving, setSaving] = useState(false)

  function openReview(leave, approve) {
    setReviewing({ leave, approve })
    setNote('')
    setReviewError('')
  }

  async function submitReview(event) {
    event.preventDefault()
    setSaving(true)
    setReviewError('')
    const { leave, approve } = reviewing
    try {
      await http.put(`/api/leaves/${leave.id}/${approve ? 'approve' : 'reject'}`, { note: note.trim() || null })
      setReviewing(null)
      toast(approve ? `Đã duyệt đơn của ${leave.user.name}.` : `Đã từ chối đơn của ${leave.user.name}.`)
      await load()
    } catch (e) {
      setReviewError(errorMessage(e))
    } finally {
      setSaving(false)
    }
  }

  const columns = [
    {
      key: 'user', header: 'Người gửi',
      render: (r) => (
        <span className="whitespace-nowrap">
          {r.user.name}
          <span className="block text-xs text-slate-500">{[r.user.employeeCode, r.user.department?.name].filter(Boolean).join(' · ') || r.user.email}</span>
        </span>
      ),
    },
    { key: 'type', header: 'Loại', className: 'whitespace-nowrap', render: (r) => LEAVE_TYPE_LABELS[r.type] },
    {
      key: 'range', header: 'Thời gian', className: 'whitespace-nowrap',
      render: (r) => <>{formatDate(r.startDate)} – {formatDate(r.endDate)}<span className="block text-xs text-slate-500">{daysText(r)}</span></>,
    },
    { key: 'reason', header: 'Lý do', render: (r) => <span className="line-clamp-2 min-w-40">{r.reason}</span> },
    { key: 'createdAt', header: 'Gửi lúc', className: 'whitespace-nowrap', render: (r) => formatDateTime(r.createdAt) },
    {
      key: 'status', header: 'Trạng thái',
      render: (r) => (
        <>
          <LeaveStatus status={r.status} />
          {r.reviewedBy && <span className="mt-1 block text-xs whitespace-nowrap text-slate-500">bởi {r.reviewedBy.name}</span>}
        </>
      ),
    },
  ]
  if (canReview) {
    columns.push({
      key: '_actions', header: <span className="sr-only">Thao tác</span>, className: 'text-right whitespace-nowrap',
      render: (r) => r.status === 'PENDING' && r.user.id !== user.id && (
        <>
          <Button variant="ghost" size="sm" className="text-emerald-700" onClick={() => openReview(r, true)}>Duyệt</Button>
          <Button variant="ghost" size="sm" className="text-red-600" onClick={() => openReview(r, false)}>Từ chối</Button>
        </>
      ),
    })
  }

  const statusLabel = FILTERS.find((f) => f.value === query.status)?.label.toLowerCase()

  return (
    <div className="space-y-4">
      <div>
        <h1 className="text-xl font-semibold">Duyệt nghỉ phép</h1>
        <p className="mt-0.5 text-sm text-slate-500">
          {allScope ? 'Đơn nghỉ của mọi nhân viên.' : 'Đơn nghỉ của nhân viên các phòng bạn quản lý.'} Duyệt đơn phép năm sẽ trừ vào quỹ phép của nhân viên.
        </p>
      </div>

      <div role="tablist" aria-label="Nội dung" className="flex gap-1 border-b border-slate-200">
        {[['list', 'Đơn nghỉ'], ['calendar', 'Lịch nghỉ']].map(([key, label]) => (
          <button key={key} type="button" role="tab" aria-selected={tab === key} onClick={() => setTab(key)}
            className={`-mb-px border-b-2 px-3 py-2 text-sm font-medium focus-visible:outline-2 focus-visible:outline-brand-600 ${tab === key ? 'border-brand-600 text-brand-700' : 'border-transparent text-slate-500 hover:text-slate-700'}`}>
            {label}
          </button>
        ))}
      </div>

      {tab === 'calendar' && <ReviewCalendar departments={departments.items} />}

      <section hidden={tab !== 'list'} className="rounded-lg border border-slate-200 bg-white shadow-sm">
        <div className="flex flex-wrap items-center gap-3 border-b border-slate-200 p-3">
          <div role="group" aria-label="Lọc theo trạng thái" className="flex flex-wrap gap-1">
            {FILTERS.map((f) => (
              <button
                key={f.value}
                type="button"
                aria-pressed={query.status === f.value}
                onClick={() => setQuery((q) => ({ ...q, status: f.value, page: 1 }))}
                className={`rounded-md px-3 py-1.5 text-sm font-medium focus-visible:outline-2 focus-visible:outline-brand-600 ${query.status === f.value ? 'bg-brand-600 text-white' : 'text-slate-600 hover:bg-slate-100'}`}
              >
                {f.label}
              </button>
            ))}
          </div>
          <label className="sr-only" htmlFor="leave-type">Loại nghỉ</label>
          <select id="leave-type" value={query.type} onChange={(e) => setQuery((q) => ({ ...q, type: e.target.value, page: 1 }))}
            className="rounded-md border border-slate-300 px-2 py-2 text-sm outline-none focus:border-brand-500 focus:ring-2 focus:ring-brand-200">
            <option value="">Mọi loại nghỉ</option>
            {LEAVE_TYPE_OPTIONS.map((o) => <option key={o.value} value={o.value}>{o.label}</option>)}
          </select>
          <label className="sr-only" htmlFor="leave-dept">Phòng ban</label>
          <select id="leave-dept" value={query.departmentId} onChange={(e) => setQuery((q) => ({ ...q, departmentId: e.target.value, page: 1 }))}
            className="max-w-56 rounded-md border border-slate-300 px-2 py-2 text-sm outline-none focus:border-brand-500 focus:ring-2 focus:ring-brand-200">
            <option value="">Mọi phòng ban</option>
            {departments.items.map((d) => <option key={d.id} value={d.id}>{d.name}</option>)}
          </select>
          <label className="sr-only" htmlFor="leave-search">Tìm người gửi</label>
          <input
            id="leave-search"
            type="search"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Tìm theo tên, mã nhân viên…"
            className="w-full rounded-md border border-slate-300 px-3 py-2 text-sm outline-none focus:border-brand-500 focus:ring-2 focus:ring-brand-200 sm:ml-auto sm:max-w-xs"
          />
        </div>
        <DataTable
          caption="Danh sách đơn nghỉ phép"
          columns={columns}
          rows={data.result}
          loading={loading}
          error={error}
          onRetry={load}
          empty={
            query.keyword ? (
              <EmptyState title={`Không có đơn nào của “${query.keyword}”`} action={<Button variant="secondary" onClick={() => setSearch('')}>Xóa từ khóa</Button>} />
            ) : (
              <EmptyState title={query.status ? `Không có đơn ${statusLabel} nào` : 'Chưa có đơn nghỉ phép nào'} />
            )
          }
        />
        <Pagination meta={data.meta} disabled={loading} onPageChange={(page) => setQuery((q) => ({ ...q, page }))} />
      </section>

      <Modal
        open={reviewing !== null}
        title={reviewing?.approve ? 'Duyệt đơn nghỉ phép' : 'Từ chối đơn nghỉ phép'}
        onClose={() => setReviewing(null)}
        busy={saving}
      >
        {reviewing && (
          <form onSubmit={submitReview} className="space-y-4">
            <dl className="grid grid-cols-[auto_1fr] gap-x-4 gap-y-1 rounded-md bg-slate-50 p-3 text-sm">
              <dt className="text-slate-500">Người gửi</dt><dd>{reviewing.leave.user.name}</dd>
              <dt className="text-slate-500">Loại</dt><dd>{LEAVE_TYPE_LABELS[reviewing.leave.type]}</dd>
              <dt className="text-slate-500">Thời gian</dt>
              <dd>{formatDate(reviewing.leave.startDate)} – {formatDate(reviewing.leave.endDate)} ({daysText(reviewing.leave)})</dd>
              <dt className="text-slate-500">Lý do</dt><dd className="break-words">{reviewing.leave.reason}</dd>
            </dl>
            <TextAreaField
              label={reviewing.approve ? 'Ghi chú gửi nhân viên' : 'Lý do từ chối'}
              required={!reviewing.approve}
              maxLength={255}
              value={note}
              onChange={setNote}
              hint={reviewing.approve ? 'Không bắt buộc' : 'Nhân viên sẽ thấy lý do này trên đơn của mình'}
            />
            {reviewError && <p role="alert" className="rounded-md bg-red-50 px-3 py-2 text-sm text-red-700">{reviewError}</p>}
            <div className="flex justify-end gap-2 pt-1">
              <Button variant="secondary" onClick={() => setReviewing(null)} disabled={saving}>Hủy</Button>
              <Button type="submit" variant={reviewing.approve ? 'primary' : 'danger'} loading={saving}>
                {reviewing.approve ? 'Duyệt đơn' : 'Từ chối đơn'}
              </Button>
            </div>
          </form>
        )}
      </Modal>
    </div>
  )
}
