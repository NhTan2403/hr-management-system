import { addMonths, monthLabel } from '../config/format'

/** Chọn tháng: nút lùi / tới và ô chọn tháng của trình duyệt. value dạng yyyy-MM. */
export default function MonthPicker({ value, onChange, max, id = 'month-picker' }) {
  const next = addMonths(value, 1)
  const button = 'inline-flex size-9 items-center justify-center rounded-md text-slate-600 hover:bg-slate-100 focus-visible:outline-2 focus-visible:outline-brand-600 disabled:opacity-40'
  return (
    <div className="flex items-center gap-1" role="group" aria-label="Chọn tháng">
      <button type="button" className={button} onClick={() => onChange(addMonths(value, -1))} aria-label="Tháng trước">‹</button>
      <label htmlFor={id} className="sr-only">Tháng</label>
      <input
        id={id}
        type="month"
        value={value}
        max={max}
        onChange={(e) => e.target.value && onChange(e.target.value)}
        className="rounded-md border border-slate-300 px-2 py-1.5 text-sm outline-none focus:border-brand-500 focus:ring-2 focus:ring-brand-200"
        title={monthLabel(value)}
      />
      <button type="button" className={button} onClick={() => onChange(next)} disabled={Boolean(max) && next > max} aria-label="Tháng sau">›</button>
    </div>
  )
}
