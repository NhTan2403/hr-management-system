import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import Avatar from '../components/Avatar'
import Button from '../components/Button'
import DataTable, { Pagination } from '../components/DataTable'
import Modal, { ConfirmDialog } from '../components/Modal'
import { EmptyState, ErrorMessage, FullPageMessage, Loading } from '../components/States'
import { useToast } from '../components/Toast'
import useOptions from '../components/useOptions'
import { errorMessage, http } from '../config/api'
import { formatDays, formatMoney } from '../config/format'
import { PayrollStatusBadge, PayslipBreakdown } from './PayslipParts'

const pct = (v) => `${(Number(v) * 100).toLocaleString('vi-VN', { maximumFractionDigits: 2 })}%`

function brackets(text) {
  let lower = 0
  return text.split(',').map((part) => {
    const [up, rate] = part.split(':')
    const label = up ? `${(lower / 1e6).toLocaleString('vi-VN')}–${(Number(up) / 1e6).toLocaleString('vi-VN')} tr: ${pct(rate)}` : `trên ${(lower / 1e6).toLocaleString('vi-VN')} tr: ${pct(rate)}`
    if (up) lower = Number(up)
    return label
  }).join(' · ')
}

/** Chi tiết kỳ lương: tổng, thông số đã dùng, danh sách phiếu, tính lại / chốt / xóa / xuất Excel. */
export default function PayrollDetailPage() {
  const { id } = useParams()
  const { can } = useAuth()
  const toast = useToast()
  const navigate = useNavigate()
  const departments = useOptions('/api/departments')
  const [period, setPeriod] = useState(null)
  const [error, setError] = useState('')
  const [notFound, setNotFound] = useState(false)

  const loadPeriod = useCallback(async () => {
    setError('')
    try {
      setPeriod((await http.get(`/api/payroll-periods/${id}`)).data)
    } catch (e) {
      if (e.response?.status === 404) setNotFound(true)
      else setError(errorMessage(e))
    }
  }, [id])

  const [query, setQuery] = useState({ page: 1, keyword: '', departmentId: '' })
  const [search, setSearch] = useState('')
  const [slips, setSlips] = useState({ result: [], meta: null })
  const [loading, setLoading] = useState(true)
  const [slipError, setSlipError] = useState('')
  const requestId = useRef(0)

  const loadSlips = useCallback(async () => {
    const rid = ++requestId.current
    setLoading(true)
    setSlipError('')
    try {
      const params = { page: query.page, size: 20 }
      if (query.keyword) params.keyword = query.keyword
      if (query.departmentId) params.departmentId = query.departmentId
      const { data } = await http.get(`/api/payroll-periods/${id}/payslips`, { params })
      if (rid === requestId.current) setSlips(data)
    } catch (e) {
      if (rid === requestId.current) setSlipError(errorMessage(e))
    } finally {
      if (rid === requestId.current) setLoading(false)
    }
  }, [id, query])

  useEffect(() => { loadPeriod() }, [loadPeriod])
  useEffect(() => { loadSlips() }, [loadSlips])
  useEffect(() => {
    const t = setTimeout(() => setQuery((q) => (q.keyword === search.trim() ? q : { ...q, keyword: search.trim(), page: 1 })), 350)
    return () => clearTimeout(t)
  }, [search])

  const [busy, setBusy] = useState('')
  const [confirm, setConfirm] = useState(null) // 'lock' | 'delete'
  const [actionError, setActionError] = useState('')
  const [detail, setDetail] = useState(null)

  async function act(kind) {
    setBusy(kind)
    setActionError('')
    try {
      if (kind === 'delete') {
        await http.delete(`/api/payroll-periods/${id}`)
        toast(`Đã xóa kỳ lương tháng ${period.month}/${period.year}.`)
        navigate('/admin/payroll')
        return
      }
      const { data } = await http.put(`/api/payroll-periods/${id}/${kind}`)
      setPeriod(data)
      setConfirm(null)
      toast(kind === 'lock' ? `Đã chốt kỳ lương tháng ${data.month}/${data.year}. Nhân viên xem được phiếu lương.` : `Đã tính lại ${data.headcount} phiếu lương.`)
      loadSlips()
    } catch (e) {
      if (confirm) setActionError(errorMessage(e))
      else toast(errorMessage(e))
    } finally {
      setBusy('')
    }
  }

  async function exportExcel() {
    setBusy('export')
    try {
      const response = await http.get(`/api/payroll-periods/${id}/export`, { responseType: 'blob' })
      const url = URL.createObjectURL(response.data)
      const a = document.createElement('a')
      a.href = url
      a.download = `bang-luong-${period.year}-${String(period.month).padStart(2, '0')}.xlsx`
      a.click()
      URL.revokeObjectURL(url)
    } catch {
      toast('Không xuất được bảng lương, hãy thử lại.')
    } finally {
      setBusy('')
    }
  }

  if (notFound) return <FullPageMessage code={404} title="Không tìm thấy kỳ lương" action={<Link to="/admin/payroll" className="text-sm font-medium text-brand-700 underline">Về danh sách kỳ lương</Link>} />
  if (error) return <ErrorMessage message={error} onRetry={loadPeriod} />
  if (!period) return <Loading text="Đang tải kỳ lương…" />

  const draft = period.status === 'DRAFT'
  const canAct = can('PUT', '/api/payroll-periods/0/lock')
  const s = period.settings
  const cards = [
    ['Số người', period.headcount],
    ['Tổng thu nhập', formatMoney(period.totalIncome)],
    ['Bảo hiểm người lao động', formatMoney(period.totalInsurance)],
    ['Thuế TNCN', formatMoney(period.totalTax)],
    ['Tổng thực lĩnh', formatMoney(period.totalNet)],
  ]

  const columns = [
    {
      key: 'employee', header: 'Nhân viên',
      render: (p) => (
        <span className="flex min-w-48 items-center gap-2">
          <Avatar src={p.employee.avatar} name={p.employee.name} />
          <span className="min-w-0">
            <button type="button" onClick={() => setDetail(p)} className="block text-left font-medium text-brand-700 hover:underline focus-visible:outline-2 focus-visible:outline-brand-600">{p.employee.name}</button>
            <span className="block text-xs text-slate-500">{[p.employee.employeeCode, p.employee.department].filter(Boolean).join(' · ')}</span>
          </span>
        </span>
      ),
    },
    { key: 'base', header: 'Lương', className: 'text-right tabular-nums whitespace-nowrap', render: (p) => formatMoney(p.baseSalary) },
    { key: 'days', header: 'Công', className: 'text-right tabular-nums whitespace-nowrap', render: (p) => `${formatDays(p.actualDays)}/${formatDays(p.standardDays)}` },
    { key: 'gross', header: 'Tổng thu nhập', className: 'text-right tabular-nums whitespace-nowrap', render: (p) => formatMoney(p.grossSalary + p.bonus - p.penalty) },
    { key: 'ins', header: 'Bảo hiểm', className: 'text-right tabular-nums whitespace-nowrap', render: (p) => (p.taxMethod === 'FLAT' ? <span className="text-slate-400" title="Thử việc / thực tập">Không đóng</span> : formatMoney(p.insurance)) },
    { key: 'tax', header: 'Thuế', className: 'text-right tabular-nums whitespace-nowrap', render: (p) => <>{formatMoney(p.personalIncomeTax)}{p.taxMethod === 'FLAT' && <span className="block text-xs text-slate-400">khấu trừ cố định</span>}</> },
    { key: 'net', header: 'Thực lĩnh', className: 'text-right font-semibold tabular-nums whitespace-nowrap', render: (p) => formatMoney(p.netSalary) },
  ]

  return (
    <div className="space-y-4">
      <Link to="/admin/payroll" className="text-sm font-medium text-brand-700 hover:underline">← Kỳ lương</Link>
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 className="flex flex-wrap items-center gap-2 text-xl font-semibold">Kỳ lương tháng {period.month}/{period.year} <PayrollStatusBadge status={period.status} /></h1>
          <p className="mt-0.5 text-sm text-slate-500">
            Công chuẩn {formatDays(period.standardDays)} ngày.{' '}
            {draft ? 'Đang là nháp: sửa bảng công / hồ sơ xong bấm “Tính lại”.' : `Đã chốt bởi ${period.lockedBy?.name}; nhân viên xem được phiếu lương.`}
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          <Button variant="secondary" onClick={exportExcel} loading={busy === 'export'} loadingText="Đang xuất…">Xuất Excel</Button>
          {draft && canAct && (
            <>
              <Button variant="secondary" onClick={() => act('recalculate')} loading={busy === 'recalculate'} loadingText="Đang tính…">Tính lại</Button>
              <Button onClick={() => { setActionError(''); setConfirm('lock') }}>Chốt kỳ lương</Button>
              {can('DELETE', '/api/payroll-periods/0') && <Button variant="ghost" className="text-red-600" onClick={() => { setActionError(''); setConfirm('delete') }}>Xóa</Button>}
            </>
          )}
        </div>
      </div>

      <dl className="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-5">
        {cards.map(([label, value], i) => (
          <div key={label} className={`rounded-lg border px-4 py-3 shadow-sm ${i === 4 ? 'border-brand-200 bg-brand-50' : 'border-slate-200 bg-white'}`}>
            <dt className="text-xs text-slate-500">{label}</dt>
            <dd className={`mt-0.5 text-base font-semibold whitespace-nowrap tabular-nums xl:text-lg ${i === 4 ? 'text-brand-800' : ''}`}>{value}</dd>
          </div>
        ))}
      </dl>

      <details className="rounded-lg border border-slate-200 bg-white px-4 py-3 text-sm shadow-sm">
        <summary className="cursor-pointer font-medium">Thông số đã dùng khi tính</summary>
        <ul className="mt-2 space-y-1 text-slate-600">
          <li>Giảm trừ gia cảnh: bản thân {formatMoney(s.personalDeduction)}/tháng, mỗi người phụ thuộc {formatMoney(s.dependentDeduction)}/tháng.</li>
          <li>Bảo hiểm người lao động {pct(s.insuranceRate)} lương, tối đa trên {formatMoney(s.insuranceSalaryCap)}; người không thuộc diện đóng được trả thêm {pct(s.employerInsuranceRate)}.</li>
          <li>Biểu thuế lũy tiến: {brackets(s.taxBrackets)}.</li>
          <li>Thử việc / thực tập: khấu trừ {pct(s.flatTaxRate)} khi thu nhập từ {formatMoney(s.flatTaxThreshold)}.</li>
        </ul>
      </details>

      <section className="rounded-lg border border-slate-200 bg-white shadow-sm">
        <div className="flex flex-wrap items-center gap-3 border-b border-slate-200 p-3">
          <label className="sr-only" htmlFor="pay-dept">Phòng ban</label>
          <select id="pay-dept" value={query.departmentId} onChange={(e) => setQuery((q) => ({ ...q, departmentId: e.target.value, page: 1 }))}
            className="max-w-56 rounded-md border border-slate-300 px-2 py-2 text-sm outline-none focus:border-brand-500 focus:ring-2 focus:ring-brand-200">
            <option value="">Mọi phòng ban</option>
            {departments.items.map((d) => <option key={d.id} value={d.id}>{d.name}</option>)}
          </select>
          <label className="sr-only" htmlFor="pay-search">Tìm nhân viên</label>
          <input id="pay-search" type="search" value={search} onChange={(e) => setSearch(e.target.value)} placeholder="Tìm theo tên, mã nhân viên…"
            className="w-full rounded-md border border-slate-300 px-3 py-2 text-sm outline-none focus:border-brand-500 focus:ring-2 focus:ring-brand-200 sm:ml-auto sm:max-w-xs" />
        </div>
        <DataTable caption="Phiếu lương" columns={columns} rows={slips.result} loading={loading} error={slipError} onRetry={loadSlips}
          empty={<EmptyState title={query.keyword ? `Không có phiếu lương nào khớp “${query.keyword}”` : 'Kỳ này chưa có phiếu lương nào'} />} />
        <Pagination meta={slips.meta} disabled={loading} onPageChange={(page) => setQuery((q) => ({ ...q, page }))} />
      </section>

      <Modal open={detail !== null} title={detail ? `Phiếu lương ${period.month}/${period.year} – ${detail.employee.name}` : ''} onClose={() => setDetail(null)}>
        {detail && <PayslipBreakdown p={detail} settings={s} />}
      </Modal>

      <ConfirmDialog
        open={confirm !== null}
        title={confirm === 'lock' ? 'Chốt kỳ lương?' : 'Xóa kỳ lương nháp?'}
        message={confirm === 'lock'
          ? `Sau khi chốt, ${period.headcount} phiếu lương tháng ${period.month}/${period.year} không sửa, không tính lại được nữa và nhân viên sẽ xem được phiếu lương của mình.`
          : `Kỳ lương tháng ${period.month}/${period.year} và ${period.headcount} phiếu lương nháp sẽ bị xóa.`}
        confirmText={confirm === 'lock' ? 'Chốt kỳ lương' : 'Xóa kỳ lương'}
        busy={busy === 'lock' || busy === 'delete'}
        error={actionError}
        onConfirm={() => act(confirm)}
        onClose={() => setConfirm(null)}
      />
    </div>
  )
}
