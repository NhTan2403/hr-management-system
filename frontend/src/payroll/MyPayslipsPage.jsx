import { useCallback, useEffect, useState } from 'react'
import { EmptyState, ErrorMessage, Loading } from '../components/States'
import { errorMessage, http } from '../config/api'
import { formatMoney } from '../config/format'
import { PayslipBreakdown } from './PayslipParts'

/** Phiếu lương của tôi: các kỳ đã chốt, xem chi tiết từng tháng. */
export default function MyPayslipsPage() {
  const [items, setItems] = useState(null)
  const [error, setError] = useState('')
  const [selected, setSelected] = useState(null)

  const load = useCallback(async () => {
    setError('')
    try {
      const { data } = await http.get('/api/me/payslips')
      setItems(data)
      setSelected((s) => s ?? data[0]?.id ?? null)
    } catch (e) {
      setError(errorMessage(e))
    }
  }, [])

  useEffect(() => { load() }, [load])

  const current = items?.find((p) => p.id === selected)

  return (
    <div className="space-y-4">
      <div>
        <h1 className="text-xl font-semibold">Phiếu lương</h1>
        <p className="mt-0.5 text-sm text-slate-500">Phiếu lương các tháng Phòng nhân sự đã chốt. Có thắc mắc về số công, thưởng, phạt hãy liên hệ Phòng nhân sự.</p>
      </div>
      {error && <ErrorMessage message={error} onRetry={load} />}
      {!error && !items && <Loading text="Đang tải phiếu lương…" />}
      {items && items.length === 0 && <EmptyState title="Chưa có phiếu lương nào" description="Phiếu lương hiện ở đây sau khi Phòng nhân sự chốt kỳ lương tháng." />}
      {items && items.length > 0 && (
        <div className="grid gap-4 md:grid-cols-[14rem_1fr]">
          <nav aria-label="Chọn tháng" className="flex gap-2 overflow-x-auto md:flex-col">
            {items.map((p) => (
              <button key={p.id} type="button" aria-pressed={p.id === selected} onClick={() => setSelected(p.id)}
                className={`shrink-0 rounded-lg border px-4 py-2.5 text-left focus-visible:outline-2 focus-visible:outline-brand-600 ${p.id === selected ? 'border-brand-500 bg-brand-50 ring-1 ring-brand-500' : 'border-slate-200 bg-white hover:border-brand-200'}`}>
                <span className="block text-sm font-medium">Tháng {p.month}/{p.year}</span>
                <span className="block text-xs text-slate-500 tabular-nums">Thực lĩnh {formatMoney(p.netSalary)}</span>
              </button>
            ))}
          </nav>
          {current && (
            <section aria-labelledby="slip-title" className="rounded-lg border border-slate-200 bg-white p-5 shadow-sm">
              <h2 id="slip-title" className="mb-3 font-semibold">Phiếu lương tháng {current.month}/{current.year}</h2>
              <PayslipBreakdown p={current} />
            </section>
          )}
        </div>
      )}
    </div>
  )
}
