import { daysOfMonth, formatDays, LEAVE_SYMBOL, LEAVE_TYPE_LABELS, monthLabel, WEEKDAY_SHORT, weekday } from '../config/format'
import Avatar from '../components/Avatar'

/** Thẻ quỹ phép năm: được cấp, đã dùng, đang chờ duyệt, còn lại. */
export function BalanceCards({ balance }) {
  if (!balance.eligible) {
    return (
      <p className="rounded-lg border border-slate-200 bg-white px-4 py-3 text-sm text-slate-600 shadow-sm">
        Bạn chưa có phép năm {balance.year} (thực tập sinh hoặc chưa vào làm). Bạn vẫn gửi được đơn nghỉ ốm, nghỉ không lương.
      </p>
    )
  }
  const items = [
    ['Được cấp năm ' + balance.year, balance.entitledDays, ''],
    ['Đã nghỉ', balance.usedDays, 'đơn đã duyệt'],
    ['Đang chờ duyệt', balance.pendingDays, 'đã giữ chỗ'],
    ['Còn có thể xin', balance.availableDays, `còn lại ${formatDays(balance.remainingDays)} ngày trước khi trừ đơn chờ`],
  ]
  return (
    <dl className="grid grid-cols-2 gap-3 sm:grid-cols-4">
      {items.map(([label, value, hint], i) => (
        <div key={label} className={`rounded-lg border px-4 py-3 shadow-sm ${i === 3 ? 'border-brand-200 bg-brand-50' : 'border-slate-200 bg-white'}`}>
          <dt className="text-xs text-slate-500">{label}</dt>
          <dd className={`mt-0.5 text-2xl font-semibold tabular-nums ${i === 3 ? 'text-brand-700' : ''}`}>{formatDays(value)} <span className="text-sm font-normal text-slate-500">ngày</span></dd>
          {hint && <dd className="text-xs text-slate-400">{hint}</dd>}
        </div>
      ))}
    </dl>
  )
}

const TYPE_STYLE = {
  ANNUAL: 'bg-sky-100 text-sky-800',
  SICK: 'bg-rose-100 text-rose-800',
  UNPAID: 'bg-slate-200 text-slate-700',
}

/**
 * Lịch nghỉ tháng dạng bảng: mỗi dòng một người, mỗi cột một ngày.
 * leaves: [{ id, user: { id, name, avatar? } , avatar?, type, startDate, endDate, status? }]
 * Đơn đang chờ duyệt vẽ viền gạch để phân biệt với đơn đã duyệt.
 */
export function LeaveCalendar({ month, leaves, holidays = {} }) {
  const days = daysOfMonth(month)
  const people = []
  const byPerson = new Map()
  for (const l of leaves) {
    if (!byPerson.has(l.user.id)) {
      byPerson.set(l.user.id, [])
      people.push({ ...l.user, avatar: l.user.avatar ?? l.avatar })
    }
    byPerson.get(l.user.id).push(l)
  }
  if (people.length === 0) {
    return <p className="px-4 py-8 text-center text-sm text-slate-500">Không có ai nghỉ trong {monthLabel(month).toLowerCase()}.</p>
  }
  return (
    <div className="space-y-3">
      <div className="overflow-x-auto">
        <table className="w-full border-separate border-spacing-0 text-xs">
          <caption className="sr-only">Lịch nghỉ {monthLabel(month)}</caption>
          <thead>
            <tr className="text-slate-500">
              <th scope="col" className="sticky left-0 z-10 min-w-44 border-b border-slate-200 bg-white px-3 py-2 text-left text-sm font-semibold">Nhân viên</th>
              {days.map((d) => {
                const wd = weekday(d)
                return (
                  <th key={d} scope="col" title={holidays[d]} className={`w-7 min-w-7 border-b border-slate-200 py-1 text-center font-medium ${wd === 0 || wd === 6 ? 'bg-slate-50' : ''} ${holidays[d] ? 'text-violet-700' : ''}`}>
                    <span className="block">{Number(d.slice(8))}</span>
                    <span className="block text-[10px] font-normal">{WEEKDAY_SHORT[wd]}</span>
                  </th>
                )
              })}
            </tr>
          </thead>
          <tbody>
            {people.map((p) => (
              <tr key={p.id}>
                <th scope="row" className="sticky left-0 z-10 border-b border-slate-100 bg-white px-3 py-1.5 text-left font-normal">
                  <span className="flex items-center gap-2">
                    <Avatar src={p.avatar} name={p.name} size="size-6" />
                    <span className="truncate text-sm">{p.name}</span>
                  </span>
                </th>
                {days.map((d) => {
                  const wd = weekday(d)
                  const off = wd === 0 || wd === 6 || holidays[d]
                  const l = byPerson.get(p.id).find((x) => x.startDate <= d && d <= x.endDate)
                  const pending = l?.status === 'PENDING'
                  const label = l ? `${LEAVE_TYPE_LABELS[l.type]}${pending ? ' (chờ duyệt)' : ''}` : ''
                  return (
                    <td key={d} className={`border-b border-slate-100 p-0.5 text-center ${off ? 'bg-slate-50' : ''}`}>
                      {l && !off && (
                        <span title={label} className={`block h-6 rounded leading-6 font-semibold ${TYPE_STYLE[l.type]} ${pending ? 'opacity-70 outline-1 outline-current outline-dashed -outline-offset-1' : ''}`}>
                          {LEAVE_SYMBOL[l.type]}
                          <span className="sr-only">{label}</span>
                        </span>
                      )}
                    </td>
                  )
                })}
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <ul className="flex flex-wrap gap-x-4 gap-y-1 text-xs text-slate-600" aria-label="Chú thích">
        {Object.keys(TYPE_STYLE).map((t) => (
          <li key={t} className="flex items-center gap-1.5">
            <span className={`inline-flex h-5 min-w-5 items-center justify-center rounded px-1 font-semibold ${TYPE_STYLE[t]}`}>{LEAVE_SYMBOL[t]}</span>
            {LEAVE_TYPE_LABELS[t]}
          </li>
        ))}
        {leaves.some((l) => l.status === 'PENDING') && (
          <li className="flex items-center gap-1.5">
            <span className="inline-flex h-5 w-5 rounded bg-sky-100 opacity-70 outline-1 outline-sky-800 outline-dashed -outline-offset-1" /> Đang chờ duyệt
          </li>
        )}
      </ul>
    </div>
  )
}

/** "3 ngày làm việc" kèm số ngày theo lịch khi khác nhau. */
export function daysText(leave) {
  const working = leave.workingDays ?? leave.days
  return Number(working) === leave.days
    ? `${formatDays(working)} ngày`
    : `${formatDays(working)} ngày làm việc (${leave.days} ngày theo lịch)`
}
