import { useCallback, useEffect, useRef, useState } from 'react'
import Button from '../components/Button'
import MonthPicker from '../components/MonthPicker'
import { ErrorMessage, Loading } from '../components/States'
import { useToast } from '../components/Toast'
import { errorMessage, http } from '../config/api'
import { daysOfMonth, formatDate, formatTime, monthIso, monthLabel, weekday } from '../config/format'
import { DAY_STYLE, dayInfo, Legend, TotalsCards } from './attendanceParts'

const WEEK_HEAD = ['T2', 'T3', 'T4', 'T5', 'T6', 'T7', 'CN']
const WEEKDAY_FULL = ['Chủ nhật', 'Thứ Hai', 'Thứ Ba', 'Thứ Tư', 'Thứ Năm', 'Thứ Sáu', 'Thứ Bảy']

function Clock() {
  const [now, setNow] = useState(() => new Date())
  useEffect(() => {
    const timer = setInterval(() => setNow(new Date()), 1000)
    return () => clearInterval(timer)
  }, [])
  return (
    <time className="block text-4xl font-semibold tabular-nums tracking-tight" dateTime={now.toISOString()}>
      {now.toLocaleTimeString('vi-VN', { hour: '2-digit', minute: '2-digit', second: '2-digit' })}
    </time>
  )
}

/** Thẻ hôm nay: giờ hiện tại, ca, nút Vào ca / Ra ca. */
function TodayCard({ today, onCheck, busy }) {
  const r = today.record
  const shift = today.shift
  let status
  if (!today.workingDay) status = today.offReason
  else if (!r?.checkIn) status = 'Bạn chưa vào ca hôm nay.'
  else if (!r.checkOut) status = `Đã vào ca lúc ${formatTime(r.checkIn)}${r.lateMinutes ? ` (trễ ${r.lateMinutes} phút)` : ''}.`
  else status = `Vào ${formatTime(r.checkIn)} – ra ${formatTime(r.checkOut)}${r.earlyMinutes ? ` (về sớm ${r.earlyMinutes} phút)` : ''}. Bấm Ra ca lần nữa nếu bạn làm thêm.`

  return (
    <section aria-labelledby="today-title" className="grid gap-4 rounded-lg border border-slate-200 bg-white p-5 shadow-sm sm:grid-cols-[1fr_auto] sm:items-center">
      <div>
        <h2 id="today-title" className="text-sm font-medium text-slate-500">
          {WEEKDAY_FULL[weekday(today.date)]}, {formatDate(today.date)}
        </h2>
        <Clock />
        <p className="mt-1 text-sm text-slate-600">
          {shift ? <>Ca <b>{shift.name}</b>: {formatTime(shift.startTime)} – {formatTime(shift.endTime)}, cho phép trễ {shift.lateGraceMinutes} phút</> : 'Chưa có ca làm việc, liên hệ Phòng nhân sự.'}
        </p>
        <p role="status" className={`mt-2 text-sm ${today.workingDay ? 'text-slate-800' : 'text-slate-500'}`}>{status}</p>
      </div>
      {today.workingDay && (
        <div className="flex gap-2 sm:flex-col">
          <Button className="flex-1 sm:w-36" disabled={!today.canCheckIn} loading={busy === 'in'} loadingText="Đang ghi…" onClick={() => onCheck('in')}>
            Vào ca
          </Button>
          <Button className="flex-1 sm:w-36" variant="secondary" disabled={!today.canCheckOut} loading={busy === 'out'} loadingText="Đang ghi…" onClick={() => onCheck('out')}>
            Ra ca
          </Button>
        </div>
      )}
    </section>
  )
}

/** Lịch tháng: mỗi ô một ngày với giờ vào / ra, công hoặc loại nghỉ. */
function MonthCalendar({ month, row, holidays, today }) {
  const days = daysOfMonth(month)
  const lead = (weekday(days[0]) + 6) % 7 // số ô trống trước ngày 1 (tuần bắt đầu thứ Hai)
  return (
    <div className="overflow-x-auto">
      <div className="grid min-w-[42rem] grid-cols-7 gap-1.5" role="table" aria-label={`Lịch chấm công ${monthLabel(month)}`}>
        {WEEK_HEAD.map((d) => <div key={d} role="columnheader" className="pb-1 text-center text-xs font-semibold text-slate-500">{d}</div>)}
        {Array.from({ length: lead }, (_, i) => <div key={`e${i}`} aria-hidden="true" />)}
        {days.map((date) => {
          const info = dayInfo(date, row, holidays, today)
          const r = info.record
          const late = r && (r.lateMinutes > 0 || r.earlyMinutes > 0)
          return (
            <div key={date} role="cell"
              className={`min-h-20 rounded-md border p-1.5 text-xs ${date === today ? 'border-brand-500 ring-1 ring-brand-500' : 'border-slate-200'} ${DAY_STYLE[info.kind]}`}>
              <div className="flex items-center justify-between">
                <span className="font-semibold">{Number(date.slice(8))}</span>
                {info.symbol && <span className="rounded bg-white/70 px-1 font-semibold">{info.symbol}</span>}
              </div>
              {info.label && <p className="mt-1 leading-snug">{info.label}</p>}
              {late && (
                <p className="mt-0.5 flex items-center gap-1 text-amber-700">
                  <span className="size-1.5 rounded-full bg-amber-500" aria-hidden="true" />
                  {r.lateMinutes > 0 && `trễ ${r.lateMinutes}′`}{r.lateMinutes > 0 && r.earlyMinutes > 0 && ', '}{r.earlyMinutes > 0 && `sớm ${r.earlyMinutes}′`}
                </p>
              )}
              {r?.note && <p className="mt-0.5 text-slate-500 italic" title={r.note}>Đã sửa: {r.note}</p>}
            </div>
          )
        })}
      </div>
    </div>
  )
}

/** Trang "Chấm công" của nhân viên: vào / ra ca hôm nay và xem công từng tháng. */
export default function MyAttendancePage() {
  const toast = useToast()
  const [month, setMonth] = useState(monthIso())
  const [data, setData] = useState(null)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(null)
  const [checkError, setCheckError] = useState('')
  const requestId = useRef(0)

  const load = useCallback(async () => {
    const id = ++requestId.current
    setError('')
    try {
      const { data } = await http.get('/api/me/attendance', { params: { month } })
      if (id === requestId.current) setData(data)
    } catch (e) {
      if (id === requestId.current) setError(errorMessage(e))
    }
  }, [month])

  useEffect(() => { load() }, [load])

  async function check(kind) {
    setBusy(kind)
    setCheckError('')
    try {
      const { data: r } = await http.post(`/api/me/attendance/check-${kind}`)
      toast(kind === 'in'
        ? `Đã vào ca lúc ${formatTime(r.checkIn)}${r.lateMinutes ? `, trễ ${r.lateMinutes} phút` : ''}.`
        : `Đã ra ca lúc ${formatTime(r.checkOut)}.`)
      await load()
    } catch (e) {
      setCheckError(errorMessage(e))
    } finally {
      setBusy(null)
    }
  }

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 className="text-xl font-semibold">Chấm công</h1>
          <p className="mt-0.5 text-sm text-slate-500">Bấm Vào ca khi bắt đầu làm và Ra ca khi về. Quên chấm thì báo Phòng nhân sự để sửa công.</p>
        </div>
        <MonthPicker value={month} onChange={setMonth} />
      </div>

      {error && <ErrorMessage message={error} onRetry={load} />}
      {!error && !data && <Loading text="Đang tải bảng công…" />}
      {data && (
        <>
          <TodayCard today={data.today} onCheck={check} busy={busy} />
          {checkError && <p role="alert" className="rounded-md bg-red-50 px-3 py-2 text-sm text-red-700">{checkError}</p>}
          <TotalsCards totals={data.row.totals} standardDays={data.standardDays} />
          <section aria-labelledby="calendar-title" className="space-y-3 rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
            <h2 id="calendar-title" className="font-semibold">{monthLabel(data.month)}</h2>
            <MonthCalendar month={data.month} row={data.row} holidays={data.holidays} today={data.today.date} />
            <Legend />
          </section>
        </>
      )}
    </div>
  )
}
