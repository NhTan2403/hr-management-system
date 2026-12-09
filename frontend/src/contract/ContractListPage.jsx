import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import Avatar from '../components/Avatar'
import Button from '../components/Button'
import DataTable, { Pagination } from '../components/DataTable'
import { EmptyState, ErrorMessage } from '../components/States'
import useOptions from '../components/useOptions'
import { errorMessage, http } from '../config/api'
import { CONTRACT_TYPE_LABELS, CONTRACT_TYPE_OPTIONS, EMPLOYMENT_TYPE_LABELS, formatDate, formatMoney } from '../config/format'
import { ContractDetailModal, ContractFormModal, ContractStatusBadge, DaysLeft, termText } from './ContractParts'

const PAGE_SIZE = 15

/** Các nhóm lọc nhanh (tab) — khóa trùng với tham số view của API, riêng "uncovered" là danh sách nhân viên. */
const VIEWS = [
  { key: '', label: 'Tất cả' },
  { key: 'ACTIVE', label: 'Đang hiệu lực', stat: 'active' },
  { key: 'PROBATION', label: 'Thử việc', stat: 'probation' },
  { key: 'EXPIRING', label: 'Sắp hết hạn', stat: 'expiringSoon', hint: 'trong 30 ngày', tone: 'text-amber-700' },
  { key: 'EXPIRED', label: 'Hết hạn', stat: 'expired' },
  { key: 'TERMINATED', label: 'Đã chấm dứt' },
  { key: 'DRAFT', label: 'Nháp', stat: 'draft' },
  { key: 'uncovered', label: 'Chưa có hợp đồng', stat: 'withoutContract', hint: 'nhân viên đang làm', tone: 'text-red-700' },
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

function Person({ id, name, code, avatar }) {
  return (
    <Link to={`/admin/employees/${id}`} className="group flex min-w-44 items-center gap-2.5 focus-visible:outline-2 focus-visible:outline-brand-600">
      <Avatar src={avatar} name={name} />
      <span>
        <span className="block font-medium text-slate-900 group-hover:text-brand-700 group-hover:underline">{name}</span>
        {code && <span className="block text-xs text-slate-500">{code}</span>}
      </span>
    </Link>
  )
}

/** Hợp đồng lao động: thẻ số liệu, lọc nhanh theo tình trạng, danh sách nhân viên chưa có hợp đồng. */
export default function ContractListPage() {
  const { can } = useAuth()
  const [params, setParams] = useSearchParams()
  const departments = useOptions('/api/departments')
  const view = params.get('view') || ''
  const type = params.get('type') || ''
  const departmentId = params.get('departmentId') || ''
  const keyword = params.get('q') || ''
  const [search, setSearch] = useState(keyword)
  const [page, setPage] = useState(1)
  const [sort, setSort] = useState('startDate,desc')
  const [data, setData] = useState({ result: [], meta: null })
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [stats, setStats] = useState(null)
  const [statsError, setStatsError] = useState('')
  const [detail, setDetail] = useState(null)
  const [form, setForm] = useState(null) // { contract?, employee? }
  const request = useRef(0)

  const setParam = useCallback((name, value) => {
    setParams((p) => {
      const next = new URLSearchParams(p)
      if (value) next.set(name, value)
      else next.delete(name)
      return next
    }, { replace: true })
    setPage(1)
  }, [setParams])

  // Gõ tìm kiếm: chờ người dùng ngừng gõ rồi mới gọi API
  useEffect(() => {
    const t = setTimeout(() => { if (search !== keyword) setParam('q', search.trim()) }, 350)
    return () => clearTimeout(t)
  }, [search, keyword, setParam])

  const uncovered = view === 'uncovered'
  const load = useCallback(async () => {
    const id = ++request.current
    setLoading(true)
    setError('')
    try {
      const res = uncovered
        ? await http.get('/api/contracts/uncovered', { params: { page, size: PAGE_SIZE, sort: 'name,asc' } })
        : await http.get('/api/contracts', {
          params: { page, size: PAGE_SIZE, sort, view: view || undefined, type: type || undefined, departmentId: departmentId || undefined, keyword: keyword || undefined },
        })
      if (id === request.current) setData(res.data)
    } catch (e) {
      if (id === request.current) setError(errorMessage(e))
    } finally {
      if (id === request.current) setLoading(false)
    }
  }, [uncovered, page, sort, view, type, departmentId, keyword])

  const loadStats = useCallback(async () => {
    setStatsError('')
    try {
      setStats((await http.get('/api/contracts/stats')).data)
    } catch (e) {
      setStatsError(errorMessage(e))
    }
  }, [])

  useEffect(() => { load() }, [load])
  useEffect(() => { loadStats() }, [loadStats])

  function refresh() {
    load()
    loadStats()
  }

  // Nạp hồ sơ đầy đủ để form điền sẵn phòng ban, chức danh, lương hiện tại
  const [opening, setOpening] = useState(null)
  async function openFor(userId) {
    setOpening(userId)
    try {
      setForm({ employee: (await http.get(`/api/users/${userId}`)).data })
    } catch (e) {
      setError(errorMessage(e))
    } finally {
      setOpening(null)
    }
  }

  const canCreate = can('POST', '/api/contracts')
  const columns = uncovered
    ? [
      { key: 'name', header: 'Nhân viên', render: (r) => <Person id={r.id} name={r.name} code={r.employeeCode} avatar={r.avatar} /> },
      { key: 'department', header: 'Phòng ban', render: (r) => r.department || '—' },
      { key: 'position', header: 'Chức danh', render: (r) => r.position || '—' },
      { key: 'type', header: 'Loại nhân sự', className: 'whitespace-nowrap', render: (r) => EMPLOYMENT_TYPE_LABELS[r.employmentType] || '—' },
      { key: 'start', header: 'Ngày vào làm', className: 'whitespace-nowrap', render: (r) => formatDate(r.startDate) },
      {
        key: 'action', header: <span className="sr-only">Thao tác</span>, className: 'text-right',
        render: (r) => canCreate && (
          <Button size="sm" variant="secondary" className="whitespace-nowrap" loading={opening === r.id} loadingText="Đang mở…" onClick={() => openFor(r.id)}>Lập hợp đồng</Button>
        ),
      },
    ]
    : [
      {
        key: 'contractNo', header: 'Số hợp đồng', sortKey: 'contractNo', className: 'whitespace-nowrap',
        render: (r) => (
          <button type="button" onClick={() => setDetail(r)} className="font-medium text-brand-700 hover:underline focus-visible:outline-2 focus-visible:outline-brand-600">{r.contractNo}</button>
        ),
      },
      { key: 'employee', header: 'Nhân viên', render: (r) => <Person id={r.employee.id} name={r.employee.name} code={r.employee.employeeCode} avatar={r.employee.avatar} /> },
      { key: 'type', header: 'Loại', className: 'whitespace-nowrap', render: (r) => CONTRACT_TYPE_LABELS[r.type] },
      { key: 'position', header: 'Chức danh', render: (r) => r.position?.name || r.employee.position?.name || '—' },
      { key: 'term', header: 'Thời hạn', sortKey: 'startDate', className: 'whitespace-nowrap', render: termText },
      { key: 'left', header: 'Còn lại', sortKey: 'endDate', render: (r) => <DaysLeft contract={r} /> },
      { key: 'salary', header: 'Lương', sortKey: 'salary', className: 'whitespace-nowrap text-right tabular-nums', render: (r) => formatMoney(r.salary) },
      { key: 'status', header: 'Trạng thái', render: (r) => <ContractStatusBadge status={r.status} /> },
    ]
  const filtered = keyword || type || departmentId || view

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 className="text-xl font-semibold">Hợp đồng lao động</h1>
          <p className="mt-0.5 text-sm text-slate-500">Hợp đồng đang hiệu lực là nguồn của lương, phụ cấp và chức danh trong hồ sơ nhân viên.</p>
        </div>
        {canCreate && <Button onClick={() => setForm({})}>+ Lập hợp đồng</Button>}
      </div>

      {statsError && <ErrorMessage message={statsError} onRetry={loadStats} />}
      <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-6">
        {VIEWS.filter((v) => v.stat).map((v) => (
          <button
            key={v.key}
            type="button"
            onClick={() => setParam('view', view === v.key ? '' : v.key)}
            aria-pressed={view === v.key}
            className={`rounded-lg border bg-white p-3 text-left shadow-sm transition-colors focus-visible:outline-2 focus-visible:outline-brand-600 ${view === v.key ? 'border-brand-500 ring-1 ring-brand-500' : 'border-slate-200 hover:border-slate-300'}`}
          >
            <span className="block text-xs font-medium text-slate-500">{v.label}</span>
            <span className={`mt-1 block text-2xl font-semibold tabular-nums ${stats?.[v.stat] && v.tone ? v.tone : 'text-slate-900'}`}>
              {stats ? stats[v.stat] : '…'}
            </span>
            {v.hint && <span className="block text-xs text-slate-400">{v.hint}</span>}
          </button>
        ))}
      </div>

      <section className="rounded-lg border border-slate-200 bg-white shadow-sm">
        <div role="tablist" aria-label="Lọc hợp đồng" className="flex gap-1 overflow-x-auto border-b border-slate-200 px-3">
          {VIEWS.map((v) => (
            <button
              key={v.key || 'all'}
              type="button"
              role="tab"
              aria-selected={view === v.key}
              onClick={() => setParam('view', v.key)}
              className={`shrink-0 border-b-2 px-3 py-2.5 text-sm font-medium focus-visible:outline-2 focus-visible:outline-brand-600 ${view === v.key ? 'border-brand-600 text-brand-700' : 'border-transparent text-slate-500 hover:text-slate-800'}`}
            >
              {v.label}
            </button>
          ))}
        </div>

        {!uncovered && (
          <div className="grid gap-3 border-b border-slate-200 p-3 sm:grid-cols-3">
            <label className="flex flex-col gap-1 text-xs font-medium text-slate-600">
              Tìm kiếm
              <input type="search" value={search} onChange={(e) => setSearch(e.target.value)} placeholder="Số hợp đồng, tên, mã nhân viên…" className="rounded-md border border-slate-300 px-3 py-2 text-sm font-normal outline-none focus:border-brand-500 focus:ring-2 focus:ring-brand-200" />
            </label>
            <FilterSelect label="Loại hợp đồng" value={type} onChange={(v) => setParam('type', v)} options={CONTRACT_TYPE_OPTIONS} allLabel="Tất cả loại" />
            <FilterSelect label="Phòng ban" value={departmentId} onChange={(v) => setParam('departmentId', v)} options={departments.items.map((d) => ({ value: String(d.id), label: d.name }))} allLabel="Tất cả phòng ban" />
          </div>
        )}
        {uncovered && (
          <p className="border-b border-slate-200 px-4 py-3 text-sm text-slate-600">
            Nhân viên đang làm việc chưa có hợp đồng nào có hiệu lực tới hôm nay (thực tập sinh, người mới, hợp đồng đã hết hạn chưa gia hạn).
          </p>
        )}

        <DataTable
          caption={uncovered ? 'Nhân viên chưa có hợp đồng' : 'Danh sách hợp đồng'}
          columns={columns}
          rows={data.result}
          loading={loading}
          error={error}
          onRetry={load}
          sort={uncovered ? undefined : sort}
          onSortChange={(s) => { setSort(s); setPage(1) }}
          empty={uncovered
            ? <EmptyState title="Mọi nhân viên đều có hợp đồng hiệu lực" />
            : (
              <EmptyState
                title={filtered ? 'Không có hợp đồng phù hợp' : 'Chưa có hợp đồng nào'}
                description={filtered ? 'Thử đổi bộ lọc hoặc từ khóa tìm kiếm.' : 'Bấm "Lập hợp đồng" để tạo hợp đồng đầu tiên.'}
              />
            )}
        />
        <Pagination meta={data.meta} onPageChange={setPage} disabled={loading} />
      </section>

      <ContractDetailModal
        contract={detail}
        onClose={() => setDetail(null)}
        onEdit={(c) => { setDetail(null); setForm({ contract: c }) }}
        onChanged={(c) => { setDetail(c); refresh() }}
      />
      <ContractFormModal
        open={form !== null}
        contract={form?.contract}
        employee={form?.employee}
        onClose={() => setForm(null)}
        onSaved={(c) => { setForm(null); setDetail(c); refresh() }}
      />
    </div>
  )
}
