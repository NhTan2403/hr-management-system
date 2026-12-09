import { formatDays, formatTime, LEAVE_SYMBOL, LEAVE_TYPE_LABELS, weekday } from '../config/format'

/**
 * Trạng thái một ngày của một nhân viên trên bảng công.
 * row: { records, leaves, startDate, resignDate, status }; holidays: { 'yyyy-MM-dd': tên }; today: 'yyyy-MM-dd'.
 */
export function dayInfo(date, row, holidays, today) {
  const record = row.records.find((r) => r.date === date) || null
  if (holidays[date]) return { kind: 'holiday', symbol: 'L', label: holidays[date], record }
  const wd = weekday(date)
  if (wd === 0 || wd === 6) return { kind: 'weekend', symbol: '', label: wd === 6 ? 'Thứ Bảy' : 'Chủ nhật', record }
  const leave = row.leaves[date]
  if (leave) return { kind: 'leave', symbol: LEAVE_SYMBOL[leave], label: LEAVE_TYPE_LABELS[leave], leave, record }
  const employed = (!row.startDate || date >= row.startDate) && (!row.resignDate || date <= row.resignDate)
  if (record?.checkIn) {
    if (!record.checkOut) {
      return date < today
        ? { kind: 'missing', symbol: '!', label: `Vào ${formatTime(record.checkIn)}, quên ra ca`, record }
        : { kind: 'working', symbol: '…', label: `Đã vào ca lúc ${formatTime(record.checkIn)}`, record }
    }
    const value = Number(record.workValue)
    return {
      kind: value >= 1 ? 'full' : value > 0 ? 'half' : 'zero',
      symbol: formatDays(value),
      label: `${formatTime(record.checkIn)} – ${formatTime(record.checkOut)}`,
      record,
    }
  }
  if (date >= today) return { kind: 'future', symbol: '', label: date === today ? 'Hôm nay' : '', record }
  if (!employed) return { kind: 'out', symbol: '', label: 'Chưa vào làm / đã nghỉ việc', record }
  if (row.status === 'ON_LEAVE') return { kind: 'out', symbol: '', label: 'Đang tạm nghỉ', record }
  return { kind: 'absent', symbol: 'V', label: 'Vắng, không có đơn nghỉ', record }
}

/** Màu ô theo trạng thái (luôn kèm chữ / ký hiệu, không chỉ dựa vào màu). */
export const DAY_STYLE = {
  holiday: 'bg-violet-50 text-violet-700',
  weekend: 'bg-slate-100 text-slate-400',
  leave: 'bg-sky-50 text-sky-700',
  full: 'text-slate-800',
  half: 'bg-amber-50 text-amber-800',
  zero: 'bg-red-50 text-red-700',
  missing: 'bg-red-50 text-red-700',
  working: 'bg-emerald-50 text-emerald-700',
  absent: 'bg-red-50 text-red-700',
  future: 'text-slate-300',
  out: 'bg-slate-50 text-slate-300',
}

export const LEGEND = [
  ['full', '1', 'Đủ công'],
  ['half', '0,5', 'Nửa công'],
  ['missing', '!', 'Quên ra ca'],
  ['absent', 'V', 'Vắng'],
  ['leave', 'P / Ô / KL', 'Phép năm / ốm / không lương'],
  ['holiday', 'L', 'Ngày lễ'],
  ['weekend', '', 'Thứ Bảy, Chủ nhật'],
]

export function Legend() {
  return (
    <ul className="flex flex-wrap gap-x-4 gap-y-1 text-xs text-slate-600" aria-label="Chú thích">
      {LEGEND.map(([kind, symbol, label]) => (
        <li key={kind} className="flex items-center gap-1.5">
          <span className={`inline-flex h-5 min-w-5 items-center justify-center rounded px-1 font-semibold ring-1 ring-slate-200 ring-inset ${DAY_STYLE[kind]}`}>{symbol}</span>
          {label}
        </li>
      ))}
      <li className="flex items-center gap-1.5"><span className="size-1.5 rounded-full bg-amber-500" aria-hidden="true" /> Đi trễ / về sớm</li>
    </ul>
  )
}

/** Thẻ số liệu tổng hợp tháng. */
export function TotalsCards({ totals, standardDays }) {
  const items = [
    ['Công chuẩn', formatDays(standardDays), 'ngày làm việc trong tháng'],
    ['Công chấm', formatDays(totals.workDays), 'theo giờ vào / ra'],
    ['Nghỉ phép năm', formatDays(totals.annualLeaveDays), 'có hưởng lương'],
    ['Công tính lương', formatDays(totals.payableDays), 'công chấm + phép năm'],
    ['Đi trễ', `${totals.lateCount} lần`, totals.lateMinutes ? `${totals.lateMinutes} phút` : 'không có'],
    ['Về sớm', `${totals.earlyCount} lần`, totals.earlyMinutes ? `${totals.earlyMinutes} phút` : 'không có'],
    ['Vắng / quên ra ca', `${totals.absentDays} / ${totals.missingCheckOut}`, 'ngày đã qua'],
  ]
  return (
    <dl className="grid grid-cols-2 gap-3 sm:grid-cols-4 lg:grid-cols-7">
      {items.map(([label, value, hint]) => (
        <div key={label} className="rounded-lg border border-slate-200 bg-white px-3 py-2.5 shadow-sm">
          <dt className="text-xs text-slate-500">{label}</dt>
          <dd className="mt-0.5 text-lg font-semibold tabular-nums">{value}</dd>
          <dd className="text-xs text-slate-400">{hint}</dd>
        </div>
      ))}
    </dl>
  )
}
