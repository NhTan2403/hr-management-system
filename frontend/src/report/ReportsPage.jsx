import { useCallback, useEffect, useState } from 'react'
import Button from '../components/Button'
import DataTable from '../components/DataTable'
import MonthPicker from '../components/MonthPicker'
import { EmptyState, ErrorMessage, Loading } from '../components/States'
import { useToast } from '../components/Toast'
import { errorMessage, http } from '../config/api'
import { formatDate, formatMoney, monthIso } from '../config/format'
import { BarList, ColumnChart } from './Charts'

const TABS = [
  { key: 'payroll-cost', label: 'Chi phí lương' },
  { key: 'headcount', label: 'Cơ cấu nhân sự' },
  { key: 'turnover', label: 'Biến động' },
  { key: 'contracts-expiring', label: 'Hợp đồng sắp hết hạn' },
  { key: 'lateness', label: 'Đi trễ' },
]
const GROUPS = { department: 'Phòng ban', company: 'Công ty', employmentType: 'Loại nhân sự' }
const millions = (v) => `${(v / 1e6).toLocaleString('vi-VN', { maximumFractionDigits: 1 })} tr`
const card = 'rounded-lg border border-slate-200 bg-white p-4 shadow-sm'
const pill = (on) => `rounded-md px-3 py-1.5 text-sm font-medium focus-visible:outline-2 focus-visible:outline-brand-600 ${on ? 'bg-brand-600 text-white' : 'text-slate-600 hover:bg-slate-100'}`

function Stat({ label, value, hint }) {
  return (
    <div className={card}>
      <p className="text-xs text-slate-500">{label}</p>
      <p className="mt-1 text-xl font-semibold tabular-nums text-slate-900">{value}</p>
      {hint && <p className="mt-0.5 text-xs text-slate-500">{hint}</p>}
    </div>
  )
}

/** Tải dữ liệu một báo cáo; params đổi thì tải lại. */
function useReport(name, params) {
  const key = JSON.stringify(params)
  const [state, setState] = useState({ data: null, loading: true, error: '' })
  const load = useCallback(async () => {
    setState((s) => ({ ...s, loading: true, error: '' }))
    try {
      setState({ data: (await http.get(`/api/reports/${name}`, { params: JSON.parse(key) })).data, loading: false, error: '' })
    } catch (e) {
      setState({ data: null, loading: false, error: errorMessage(e) })
    }
  }, [name, key])
  useEffect(() => { load() }, [load])
  return { ...state, reload: load }
}

function Body({ report, children }) {
  if (report.loading && !report.data) return <Loading />
  if (report.error) return <ErrorMessage message={report.error} onRetry={report.reload} />
  return children(report.data)
}

function YearPicker({ year, onChange }) {
  const thisYear = new Date().getFullYear()
  return (
    <div role="group" aria-label="Chọn năm" className="flex gap-1">
      {[thisYear - 1, thisYear].map((y) => <button key={y} type="button" aria-pressed={year === y} onClick={() => onChange(y)} className={pill(year === y)}>Năm {y}</button>)}
    </div>
  )
}

function PayrollCost({ year, setYear, setExport }) {
  const [groupBy, setGroupBy] = useState('department')
  const report = useReport('payroll-cost', { year, groupBy })
  useEffect(() => setExport({ year, groupBy }), [year, groupBy, setExport])
  return (
    <>
      <div className="flex flex-wrap items-center gap-3">
        <YearPicker year={year} onChange={setYear} />
        <label className="flex items-center gap-2 text-sm text-slate-600">Chia theo
          <select value={groupBy} onChange={(e) => setGroupBy(e.target.value)} className="rounded-md border border-slate-300 px-2 py-1.5 text-sm">
            {Object.entries(GROUPS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
          </select>
        </label>
      </div>
      <Body report={report}>{(d) => {
        if (!d.months.length) return <EmptyState title={`Chưa có kỳ lương nào năm ${year}`} description="Báo cáo lấy số liệu từ các kỳ lương đã tạo." />
        const months = Array.from({ length: 12 }, (_, i) => d.months.find((m) => m.month === i + 1) || { month: i + 1, cost: 0 })
        const byGroup = d.groups.map((g) => ({ label: g, count: d.months.reduce((s, m) => s + (m.byGroup[g] || 0), 0) })).sort((a, b) => b.count - a.count)
        const sum = (k) => d.months.reduce((s, m) => s + m[k], 0)
        return (
          <>
            <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
              <Stat label="Tổng chi phí lương" value={formatMoney(d.totalCost)} hint={`${d.months.length} kỳ lương`} />
              <Stat label="Tổng thu nhập trả người lao động" value={formatMoney(sum('income'))} />
              <Stat label="Bảo hiểm công ty đóng" value={formatMoney(sum('employerInsurance'))} />
              <Stat label="Thuế TNCN đã khấu trừ" value={formatMoney(sum('tax'))} />
            </div>
            <section className={card}>
              <h2 className="font-semibold">Chi phí lương theo tháng năm {year}</h2>
              <p className="mb-3 text-xs text-slate-500">Chi phí = tổng thu nhập + bảo hiểm phần công ty đóng. Rê chuột vào cột để xem số.</p>
              <ColumnChart data={months.map((m) => ({ label: `T${m.month}`, cost: m.cost }))} series={[{ key: 'cost', name: 'Chi phí' }]} format={formatMoney} ariaLabel={`Chi phí lương theo tháng năm ${year}`} />
            </section>
            <section className={card}>
              <h2 className="mb-3 font-semibold">Chi phí cả năm theo {GROUPS[groupBy].toLowerCase()}</h2>
              <BarList items={byGroup} unit="" format={formatMoney} />
            </section>
            <section className="rounded-lg border border-slate-200 bg-white shadow-sm">
              <DataTable caption={`Bảng chi phí lương năm ${year}`} rowKey="month" rows={d.months} columns={[
                { key: 'm', header: 'Tháng', className: 'whitespace-nowrap', render: (m) => `Tháng ${m.month}` },
                { key: 'h', header: 'Số người', className: 'text-right tabular-nums', render: (m) => m.headcount },
                { key: 'i', header: 'Thu nhập', className: 'text-right tabular-nums whitespace-nowrap', render: (m) => formatMoney(m.income) },
                { key: 'e', header: 'BH công ty', className: 'text-right tabular-nums whitespace-nowrap', render: (m) => formatMoney(m.employerInsurance) },
                { key: 't', header: 'Thuế TNCN', className: 'text-right tabular-nums whitespace-nowrap', render: (m) => formatMoney(m.tax) },
                { key: 'n', header: 'Thực lĩnh', className: 'text-right tabular-nums whitespace-nowrap', render: (m) => formatMoney(m.net) },
                { key: 'c', header: 'Chi phí', className: 'text-right font-semibold tabular-nums whitespace-nowrap', render: (m) => formatMoney(m.cost) },
                { key: 's', header: 'Kỳ lương', render: (m) => m.status === 'LOCKED' ? 'Đã chốt' : 'Nháp' },
              ]} />
            </section>
          </>
        )
      }}</Body>
    </>
  )
}

function Headcount() {
  const report = useReport('headcount', {})
  return (
    <Body report={report}>{(d) => (
      <>
        <div className="grid gap-3 sm:grid-cols-3">
          <Stat label="Nhân sự đang làm việc" value={d.total} hint={`Tính đến ${formatDate(d.date)}`} />
          <Stat label="Số phòng ban có người" value={d.byDepartment.filter((c) => c.count > 0).length} />
          <Stat label="Số công ty" value={d.byCompany.length} />
        </div>
        <div className="grid gap-4 lg:grid-cols-2">
          {[['Theo phòng ban', d.byDepartment], ['Theo loại nhân sự', d.byEmploymentType], ['Theo công ty', d.byCompany], ['Theo độ tuổi', d.byAge], ['Theo giới tính', d.byGender]].map(([title, items]) => (
            <section key={title} className={card}>
              <h2 className="mb-3 font-semibold">{title}</h2>
              {items.length ? <BarList items={items} total={d.total} /> : <p className="text-sm text-slate-500">Chưa có dữ liệu.</p>}
            </section>
          ))}
        </div>
      </>
    )}</Body>
  )
}

function Turnover({ year, setYear, setExport }) {
  const report = useReport('turnover', { year })
  useEffect(() => setExport({ year }), [year, setExport])
  return (
    <>
      <YearPicker year={year} onChange={setYear} />
      <Body report={report}>{(d) => (
        <>
          <div className="grid gap-3 sm:grid-cols-3">
            <Stat label="Tuyển mới trong năm" value={d.totalHires} />
            <Stat label="Nghỉ việc trong năm" value={d.totalLeaves} />
            <Stat label="Tỷ lệ nghỉ việc" value={`${d.rate.toLocaleString('vi-VN')}%`} hint="Số người nghỉ ÷ nhân sự bình quân cuối tháng" />
          </div>
          <section className={card}>
            <h2 className="mb-3 font-semibold">Tuyển mới và nghỉ việc theo tháng năm {year}</h2>
            <ColumnChart data={d.months.map((m) => ({ label: `T${m.month}`, hires: m.hires, leaves: m.leaves }))}
              series={[{ key: 'hires', name: 'Tuyển mới' }, { key: 'leaves', name: 'Nghỉ việc' }]} format={(v) => `${v} người`} ariaLabel={`Tuyển mới và nghỉ việc theo tháng năm ${year}`} />
          </section>
          <section className="rounded-lg border border-slate-200 bg-white shadow-sm">
            <DataTable caption={`Biến động nhân sự năm ${year}`} rowKey="month" rows={d.months} columns={[
              { key: 'm', header: 'Tháng', className: 'whitespace-nowrap', render: (m) => `Tháng ${m.month}` },
              { key: 'h', header: 'Tuyển mới', className: 'text-right tabular-nums', render: (m) => m.hires },
              { key: 'l', header: 'Nghỉ việc', className: 'text-right tabular-nums', render: (m) => m.leaves },
              { key: 'e', header: 'Nhân sự cuối tháng', className: 'text-right tabular-nums', render: (m) => m.headcountEnd },
            ]} />
          </section>
        </>
      )}</Body>
    </>
  )
}

function Expiring({ setExport }) {
  const [days, setDays] = useState(60)
  const report = useReport('contracts-expiring', { days })
  useEffect(() => setExport({ days }), [days, setExport])
  return (
    <>
      <div role="group" aria-label="Khoảng thời gian" className="flex gap-1">
        {[30, 60, 90].map((n) => <button key={n} type="button" aria-pressed={days === n} onClick={() => setDays(n)} className={pill(days === n)}>{n} ngày tới</button>)}
      </div>
      <section className="rounded-lg border border-slate-200 bg-white shadow-sm">
        <DataTable caption={`Hợp đồng hết hạn trong ${days} ngày tới`} rowKey="contractId" rows={report.data || []} loading={report.loading} error={report.error} onRetry={report.reload}
          empty={<EmptyState title="Không có hợp đồng nào sắp hết hạn" description={`Trong ${days} ngày tới không có hợp đồng đang hiệu lực nào hết hạn.`} />}
          columns={[
            { key: 'c', header: 'Nhân sự', render: (c) => <><span className="font-medium">{c.name}</span><span className="block text-xs text-slate-500">{c.employeeCode} · {c.department || 'Chưa có phòng ban'}</span></> },
            { key: 'n', header: 'Hợp đồng', render: (c) => <>{c.contractNo}<span className="block text-xs text-slate-500">{c.type}</span></> },
            { key: 'e', header: 'Hết hạn', className: 'whitespace-nowrap', render: (c) => formatDate(c.endDate) },
            { key: 'd', header: 'Còn lại', className: 'text-right tabular-nums whitespace-nowrap', render: (c) => <span className={c.daysLeft <= 15 ? 'font-semibold text-red-700' : ''}>{c.daysLeft} ngày</span> },
            { key: 'r', header: 'Gia hạn', render: (c) => c.hasDraftRenewal ? 'Đã có bản nháp' : <span className="text-amber-700">Chưa soạn</span> },
          ]} />
      </section>
    </>
  )
}

function Lateness({ setExport }) {
  const [month, setMonth] = useState(monthIso())
  const report = useReport('lateness', { month })
  useEffect(() => setExport({ month }), [month, setExport])
  return (
    <>
      <MonthPicker value={month} onChange={setMonth} max={monthIso()} />
      <Body report={report}>{(d) => !d.workDays ? <EmptyState title="Chưa có chấm công trong tháng" description="Chọn tháng khác để xem." /> : (
        <>
          <div className="grid gap-3 sm:grid-cols-3">
            <Stat label="Ngày công có chấm" value={d.workDays} />
            <Stat label="Số lần đi trễ" value={d.lateCount} />
            <Stat label="Tỷ lệ đi trễ" value={`${d.rate.toLocaleString('vi-VN')}%`} hint="Số lần trễ ÷ ngày có chấm công" />
          </div>
          <div className="grid gap-4 lg:grid-cols-2">
            <section className={card}>
              <h2 className="mb-3 font-semibold">Số lần đi trễ theo phòng ban</h2>
              <BarList items={d.byDepartment.map((x) => ({ label: x.department, count: x.lateCount })).sort((a, b) => b.count - a.count)} unit="lần" />
            </section>
            <section className="rounded-lg border border-slate-200 bg-white shadow-sm">
              <DataTable caption="Đi trễ nhiều nhất" rowKey="employeeId" rows={d.top} columns={[
                { key: 'n', header: 'Nhân sự', render: (p) => <><span className="font-medium">{p.name}</span><span className="block text-xs text-slate-500">{p.employeeCode} · {p.department || '—'}</span></> },
                { key: 'c', header: 'Số lần', className: 'text-right tabular-nums', render: (p) => p.lateCount },
                { key: 'm', header: 'Tổng phút', className: 'text-right tabular-nums', render: (p) => p.lateMinutes },
              ]} empty={<EmptyState title="Không ai đi trễ" />} />
            </section>
          </div>
        </>
      )}</Body>
    </>
  )
}

/** Báo cáo nhân sự: 5 báo cáo, mỗi báo cáo có biểu đồ / bảng và nút xuất Excel. */
export default function ReportsPage() {
  const toast = useToast()
  const [tab, setTab] = useState('payroll-cost')
  const [year, setYear] = useState(new Date().getFullYear())
  const [exportParams, setExport] = useState({})
  const [exporting, setExporting] = useState(false)

  async function exportXlsx() {
    setExporting(true)
    try {
      const response = await http.get(`/api/reports/${tab}/export`, { params: exportParams, responseType: 'blob' })
      const url = URL.createObjectURL(response.data)
      const a = document.createElement('a')
      a.href = url
      a.download = `bao-cao-${tab}.xlsx`
      a.click()
      URL.revokeObjectURL(url)
    } catch (e) {
      toast(`Không xuất được báo cáo: ${errorMessage(e)}`)
    } finally {
      setExporting(false)
    }
  }

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 className="text-xl font-semibold">Báo cáo</h1>
          <p className="mt-0.5 text-sm text-slate-500">Số liệu của toàn bộ nhân viên (không tính tài khoản hệ thống). Mỗi báo cáo xuất được ra Excel.</p>
        </div>
        <Button variant="secondary" onClick={exportXlsx} loading={exporting} loadingText="Đang xuất…">Xuất Excel</Button>
      </div>
      <div role="tablist" aria-label="Loại báo cáo" className="flex flex-wrap gap-1 border-b border-slate-200">
        {TABS.map((t) => (
          <button key={t.key} type="button" role="tab" aria-selected={tab === t.key} onClick={() => { setExport({}); setTab(t.key) }}
            className={`-mb-px border-b-2 px-3 py-2 text-sm font-medium focus-visible:outline-2 focus-visible:outline-brand-600 ${tab === t.key ? 'border-brand-600 text-brand-700' : 'border-transparent text-slate-600 hover:text-slate-900'}`}>
            {t.label}
          </button>
        ))}
      </div>
      <div role="tabpanel" className="space-y-4">
        {tab === 'payroll-cost' && <PayrollCost year={year} setYear={setYear} setExport={setExport} />}
        {tab === 'headcount' && <Headcount />}
        {tab === 'turnover' && <Turnover year={year} setYear={setYear} setExport={setExport} />}
        {tab === 'contracts-expiring' && <Expiring setExport={setExport} />}
        {tab === 'lateness' && <Lateness setExport={setExport} />}
      </div>
    </div>
  )
}
