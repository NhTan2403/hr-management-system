import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import Avatar from '../components/Avatar'
import Button from '../components/Button'
import DataTable, { Pagination } from '../components/DataTable'
import { EmptyState, ErrorMessage } from '../components/States'
import useScopedDepartments from '../components/useScopedDepartments'
import { errorMessage, http } from '../config/api'
import { DECISION_TYPE_LABELS, DECISION_TYPE_OPTIONS, formatDate } from '../config/format'
import { ChangeSummary, DecisionFormModal, DecisionStatusBadge, ReviewModal } from './DecisionParts'

const VIEWS = [
  { key: 'PENDING', label: 'Chờ duyệt', stat: 'pending', tone: 'text-amber-700' },
  { key: 'APPROVED', label: 'Chờ hiệu lực', stat: 'approved', hint: 'đã duyệt' },
  { key: 'APPLIED', label: 'Đã áp dụng', stat: 'applied' },
  { key: 'REJECTED', label: 'Từ chối', stat: 'rejected' },
  { key: 'ALL', label: 'Tất cả' },
]

/** Quyết định nhân sự: Phòng nhân sự xem mọi người, duyệt / từ chối; Trưởng phòng xem và đề xuất cho phòng mình. */
export default function DecisionListPage() {
  const { can, user } = useAuth()
  const canReview = can('PUT', '/api/decisions/0/approve')
  const canPropose = can('POST', '/api/decisions')
  const departments = useScopedDepartments()
  const [params, setParams] = useSearchParams()
  const view = params.get('view') || 'PENDING'
  const type = params.get('type') || ''
  const departmentId = params.get('departmentId') || ''
  const keyword = params.get('keyword') || ''
  const page = Number(params.get('page') || 1)
  const [search, setSearch] = useState(keyword)

  const update = useCallback((changes) => {
    setParams((p) => {
      const next = new URLSearchParams(p)
      Object.entries(changes).forEach(([k, v]) => (v ? next.set(k, v) : next.delete(k)))
      if (!('page' in changes)) next.delete('page')
      return next
    }, { replace: true })
  }, [setParams])

  useEffect(() => {
    const timer = setTimeout(() => { if (search.trim() !== keyword) update({ keyword: search.trim() }) }, 350)
    return () => clearTimeout(timer)
  }, [search, keyword, update])

  const [stats, setStats] = useState(null)
  const [data, setData] = useState({ result: [], meta: null })
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const requestId = useRef(0)

  const load = useCallback(async () => {
    const id = ++requestId.current
    setLoading(true)
    setError('')
    try {
      const query = { page, size: 15, sort: view === 'PENDING' ? 'effectiveDate,asc' : 'id,desc' }
      if (view !== 'ALL') query.status = view
      if (type) query.type = type
      if (departmentId) query.departmentId = departmentId
      if (keyword) query.keyword = keyword
      const [list, s] = await Promise.all([http.get('/api/decisions', { params: query }), http.get('/api/decisions/stats')])
      if (id !== requestId.current) return
      setData(list.data)
      setStats(s.data)
    } catch (e) {
      if (id === requestId.current) setError(errorMessage(e))
    } finally {
      if (id === requestId.current) setLoading(false)
    }
  }, [page, view, type, departmentId, keyword])

  useEffect(() => { load() }, [load])

  const [proposing, setProposing] = useState(false)
  const [reviewing, setReviewing] = useState(null)

  const columns = [
    {
      key: 'employee', header: 'Nhân viên',
      render: (d) => (
        <Link to={`/admin/employees/${d.employee.id}`} className="group flex min-w-44 items-center gap-2.5 focus-visible:outline-2 focus-visible:outline-brand-600">
          <Avatar src={d.employee.avatar} name={d.employee.name} />
          <span>
            <span className="block font-medium text-slate-900 group-hover:text-brand-700 group-hover:underline">{d.employee.name}</span>
            <span className="block text-xs text-slate-500">{[d.employee.employeeCode, d.employee.department?.name].filter(Boolean).join(' · ')}</span>
          </span>
        </Link>
      ),
    },
    {
      key: 'type', header: 'Quyết định', className: 'whitespace-nowrap',
      render: (d) => (
        <>
          <span className="font-medium">{DECISION_TYPE_LABELS[d.type]}</span>
          <span className="block text-xs text-slate-500">{d.decisionNo || 'Chưa cấp số'}</span>
        </>
      ),
    },
    { key: 'change', header: 'Thay đổi', render: (d) => <span className="block min-w-52"><ChangeSummary d={d} /></span> },
    { key: 'effectiveDate', header: 'Hiệu lực', className: 'whitespace-nowrap', render: (d) => formatDate(d.effectiveDate) },
    {
      key: 'reason', header: 'Lý do',
      render: (d) => (
        <span className="block min-w-40 text-sm">
          <span className="line-clamp-2">{d.reason}</span>
          <span className="block text-xs text-slate-500">Đề xuất: {d.proposedBy?.name}</span>
        </span>
      ),
    },
    {
      key: 'status', header: 'Trạng thái',
      render: (d) => (
        <>
          <DecisionStatusBadge status={d.status} />
          {d.reviewNote && <span className="mt-1 block max-w-48 text-xs text-slate-500" title={d.reviewNote}>{d.reviewNote}</span>}
        </>
      ),
    },
  ]
  if (canReview) {
    columns.push({
      key: '_actions', header: <span className="sr-only">Thao tác</span>, className: 'text-right whitespace-nowrap',
      render: (d) => d.status === 'PENDING' && d.employee.id !== user.id && (
        <>
          <Button variant="ghost" size="sm" className="text-emerald-700" onClick={() => setReviewing({ d, approve: true })}>Duyệt</Button>
          <Button variant="ghost" size="sm" className="text-red-600" onClick={() => setReviewing({ d, approve: false })}>Từ chối</Button>
        </>
      ),
    })
  }

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 className="text-xl font-semibold">Quyết định nhân sự</h1>
          <p className="mt-0.5 text-sm text-slate-500">
            Bổ nhiệm, tăng lương, điều chuyển, giáng chức. {canReview ? 'Duyệt xong, tới ngày hiệu lực hồ sơ nhân viên tự cập nhật.' : 'Đề xuất cho nhân viên phòng bạn; Phòng nhân sự duyệt.'}
          </p>
        </div>
        {canPropose && <Button onClick={() => setProposing(true)}>+ Đề xuất quyết định</Button>}
      </div>

      <div className="grid grid-cols-2 gap-3 sm:grid-cols-5" role="group" aria-label="Lọc theo trạng thái">
        {VIEWS.map((v) => (
          <button key={v.key} type="button" aria-pressed={view === v.key} onClick={() => update({ view: v.key === 'PENDING' ? '' : v.key })}
            className={`rounded-lg border px-3 py-2.5 text-left shadow-sm focus-visible:outline-2 focus-visible:outline-brand-600 ${view === v.key ? 'border-brand-500 bg-brand-50 ring-1 ring-brand-500' : 'border-slate-200 bg-white hover:border-brand-200'}`}>
            <span className="block text-xs text-slate-500">{v.label}</span>
            <span className={`mt-1 block text-2xl font-semibold tabular-nums ${stats?.[v.stat] && v.tone ? v.tone : 'text-slate-900'}`}>
              {v.stat ? (stats ? stats[v.stat] : '…') : '—'}
            </span>
            {v.hint && <span className="block text-xs text-slate-400">{v.hint}</span>}
          </button>
        ))}
      </div>

      <section className="rounded-lg border border-slate-200 bg-white shadow-sm">
        <div className="flex flex-wrap items-center gap-3 border-b border-slate-200 p-3">
          <label className="sr-only" htmlFor="dec-type">Loại quyết định</label>
          <select id="dec-type" value={type} onChange={(e) => update({ type: e.target.value })}
            className="rounded-md border border-slate-300 px-2 py-2 text-sm outline-none focus:border-brand-500 focus:ring-2 focus:ring-brand-200">
            <option value="">Mọi loại</option>
            {DECISION_TYPE_OPTIONS.map((o) => <option key={o.value} value={o.value}>{o.label}</option>)}
          </select>
          <label className="sr-only" htmlFor="dec-dept">Phòng ban</label>
          <select id="dec-dept" value={departmentId} onChange={(e) => update({ departmentId: e.target.value })}
            className="max-w-56 rounded-md border border-slate-300 px-2 py-2 text-sm outline-none focus:border-brand-500 focus:ring-2 focus:ring-brand-200">
            <option value="">Mọi phòng ban</option>
            {departments.items.map((d) => <option key={d.id} value={d.id}>{d.name}</option>)}
          </select>
          <label className="sr-only" htmlFor="dec-search">Tìm kiếm</label>
          <input id="dec-search" type="search" value={search} onChange={(e) => setSearch(e.target.value)} placeholder="Tìm theo tên, mã nhân viên, số quyết định…"
            className="w-full rounded-md border border-slate-300 px-3 py-2 text-sm outline-none focus:border-brand-500 focus:ring-2 focus:ring-brand-200 sm:ml-auto sm:max-w-xs" />
        </div>
        {error && !data.meta ? (
          <div className="p-4"><ErrorMessage message={error} onRetry={load} /></div>
        ) : (
          <DataTable
            caption="Danh sách quyết định nhân sự"
            columns={columns}
            rows={data.result}
            loading={loading}
            error={error}
            onRetry={load}
            empty={keyword
              ? <EmptyState title={`Không có quyết định nào khớp “${keyword}”`} action={<Button variant="secondary" onClick={() => setSearch('')}>Xóa từ khóa</Button>} />
              : <EmptyState title="Không có quyết định nào" description={canPropose ? 'Bấm “Đề xuất quyết định” để lập đề xuất mới.' : undefined} />}
          />
        )}
        <Pagination meta={data.meta} disabled={loading} onPageChange={(p) => update({ page: String(p) })} />
      </section>

      <DecisionFormModal open={proposing} onClose={() => setProposing(false)} onSaved={() => { setProposing(false); update({ view: '' }); load() }} />
      <ReviewModal reviewing={reviewing} onClose={() => setReviewing(null)} onDone={() => { setReviewing(null); load() }} />
    </div>
  )
}
