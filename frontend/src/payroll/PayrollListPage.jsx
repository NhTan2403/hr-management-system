import { useCallback, useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import Button from '../components/Button'
import DataTable from '../components/DataTable'
import { TextField } from '../components/Fields'
import Modal from '../components/Modal'
import { EmptyState } from '../components/States'
import { useToast } from '../components/Toast'
import { errorMessage, http } from '../config/api'
import { formatDateTime, formatDays, formatMoney, monthIso } from '../config/format'
import { PayrollStatusBadge } from './PayslipParts'

/** Kỳ lương: danh sách theo năm, tạo kỳ mới (tính phiếu lương ngay từ bảng công). */
export default function PayrollListPage() {
  const { can } = useAuth()
  const toast = useToast()
  const navigate = useNavigate()
  const thisYear = new Date().getFullYear()
  const [year, setYear] = useState(thisYear)
  const [data, setData] = useState({ result: [] })
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  const load = useCallback(async () => {
    setLoading(true)
    setError('')
    try {
      setData((await http.get('/api/payroll-periods', { params: { year, size: 12 } })).data)
    } catch (e) {
      setError(errorMessage(e))
    } finally {
      setLoading(false)
    }
  }, [year])

  useEffect(() => { load() }, [load])

  const [creating, setCreating] = useState(false)
  const [month, setMonth] = useState('')
  const [formError, setFormError] = useState('')
  const [saving, setSaving] = useState(false)

  function openCreate() {
    const [y, m] = monthIso().split('-').map(Number)
    const prev = m === 1 ? `${y - 1}-12` : `${y}-${String(m - 1).padStart(2, '0')}`
    setMonth(prev)
    setFormError('')
    setCreating(true)
  }

  async function create(event) {
    event.preventDefault()
    setSaving(true)
    setFormError('')
    const [y, m] = month.split('-').map(Number)
    try {
      const { data: p } = await http.post('/api/payroll-periods', { year: y, month: m })
      toast(`Đã tạo kỳ lương tháng ${m}/${y} và tính ${p.headcount} phiếu lương.`)
      navigate(`/admin/payroll/${p.id}`)
    } catch (e) {
      setFormError(errorMessage(e))
    } finally {
      setSaving(false)
    }
  }

  const columns = [
    {
      key: 'month', header: 'Kỳ lương', className: 'whitespace-nowrap',
      render: (p) => <Link to={`/admin/payroll/${p.id}`} className="font-medium text-brand-700 hover:underline focus-visible:outline-2 focus-visible:outline-brand-600">Tháng {p.month}/{p.year}</Link>,
    },
    { key: 'status', header: 'Trạng thái', render: (p) => <PayrollStatusBadge status={p.status} /> },
    { key: 'std', header: 'Công chuẩn', className: 'text-right tabular-nums', render: (p) => formatDays(p.standardDays) },
    { key: 'headcount', header: 'Số người', className: 'text-right tabular-nums', render: (p) => p.headcount },
    { key: 'income', header: 'Tổng thu nhập', className: 'text-right tabular-nums whitespace-nowrap', render: (p) => formatMoney(p.totalIncome) },
    { key: 'ins', header: 'Bảo hiểm', className: 'text-right tabular-nums whitespace-nowrap', render: (p) => formatMoney(p.totalInsurance) },
    { key: 'tax', header: 'Thuế TNCN', className: 'text-right tabular-nums whitespace-nowrap', render: (p) => formatMoney(p.totalTax) },
    { key: 'net', header: 'Thực lĩnh', className: 'text-right font-semibold tabular-nums whitespace-nowrap', render: (p) => formatMoney(p.totalNet) },
    {
      key: 'when', header: 'Cập nhật', className: 'whitespace-nowrap text-xs text-slate-500',
      render: (p) => p.status === 'LOCKED' ? <>Chốt {formatDateTime(p.lockedAt)}<span className="block">bởi {p.lockedBy?.name}</span></> : <>Tính {formatDateTime(p.calculatedAt)}</>,
    },
  ]

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 className="text-xl font-semibold">Kỳ lương</h1>
          <p className="mt-0.5 text-sm text-slate-500">Mỗi tháng một kỳ. Phiếu lương tính từ hồ sơ (lương, phụ cấp, người phụ thuộc) và bảng công; chốt xong không sửa, không tính lại.</p>
        </div>
        {can('POST', '/api/payroll-periods') && <Button onClick={openCreate}>+ Tạo kỳ lương</Button>}
      </div>

      <section className="rounded-lg border border-slate-200 bg-white shadow-sm">
        <div role="group" aria-label="Chọn năm" className="flex gap-1 border-b border-slate-200 p-3">
          {[thisYear - 1, thisYear].map((y) => (
            <button key={y} type="button" aria-pressed={year === y} onClick={() => setYear(y)}
              className={`rounded-md px-3 py-1.5 text-sm font-medium focus-visible:outline-2 focus-visible:outline-brand-600 ${year === y ? 'bg-brand-600 text-white' : 'text-slate-600 hover:bg-slate-100'}`}>
              Năm {y}
            </button>
          ))}
        </div>
        <DataTable caption={`Kỳ lương năm ${year}`} columns={columns} rows={data.result} loading={loading} error={error} onRetry={load}
          empty={<EmptyState title={`Chưa có kỳ lương nào năm ${year}`} description="Bấm “Tạo kỳ lương” sau khi chốt bảng công tháng." />} />
      </section>

      <Modal open={creating} title="Tạo kỳ lương" onClose={() => setCreating(false)} busy={saving}>
        <form onSubmit={create} className="space-y-4">
          <TextField label="Tháng" type="month" required max={monthIso()} value={month} onChange={setMonth}
            hint="Hệ thống tính phiếu lương ngay cho mọi người có lương làm việc trong tháng (kể cả nghỉ việc giữa tháng)." />
          <p className="rounded-md bg-slate-50 px-3 py-2 text-xs text-slate-600">
            Nên tạo sau khi đã sửa xong bảng công tháng. Kỳ còn nháp thì tính lại được bất cứ lúc nào; chỉ chốt được sau ngày cuối tháng.
          </p>
          {formError && <p role="alert" className="rounded-md bg-red-50 px-3 py-2 text-sm text-red-700">{formError}</p>}
          <div className="flex justify-end gap-2">
            <Button variant="secondary" onClick={() => setCreating(false)} disabled={saving}>Hủy</Button>
            <Button type="submit" loading={saving} loadingText="Đang tính…">Tạo và tính lương</Button>
          </div>
        </form>
      </Modal>
    </div>
  )
}
