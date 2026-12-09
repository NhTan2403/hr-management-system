import { useCallback, useEffect, useRef, useState } from 'react'
import Button from '../components/Button'
import DataTable, { Pagination } from '../components/DataTable'
import { SelectField, TextAreaField, TextField } from '../components/Fields'
import Modal, { ConfirmDialog } from '../components/Modal'
import MonthPicker from '../components/MonthPicker'
import { EmptyState, ErrorMessage, Loading } from '../components/States'
import { useToast } from '../components/Toast'
import { errorMessage, fieldErrors, http } from '../config/api'
import { daysOfMonth, formatDate, formatDays, LEAVE_TYPE_LABELS, LEAVE_TYPE_OPTIONS, monthIso, todayIso } from '../config/format'
import { BalanceCards, daysText, LeaveCalendar } from './LeaveParts'
import LeaveStatus from './LeaveStatus'

const EMPTY = { type: 'ANNUAL', startDate: '', endDate: '', reason: '' }

/** Số ngày làm việc của khoảng đang chọn (không tính thứ Bảy, Chủ nhật, ngày lễ) để người gửi thấy trước. */
function DaysPreview({ values, balance }) {
  const [preview, setPreview] = useState(null)
  const { startDate, endDate, type } = values
  useEffect(() => {
    setPreview(null)
    if (!startDate || !endDate || endDate < startDate) return undefined
    let active = true
    const timer = setTimeout(() => {
      http.get('/api/me/leaves/preview', { params: { startDate, endDate } })
        .then((r) => active && setPreview(r.data))
        .catch(() => {})
    }, 200)
    return () => { active = false; clearTimeout(timer) }
  }, [startDate, endDate])
  if (!preview) return null
  const holidays = Object.entries(preview.holidays)
  const over = type === 'ANNUAL' && balance?.eligible && startDate.slice(0, 4) === String(balance.year)
    && preview.workingDays > Number(balance.availableDays)
  return (
    <div role="status" className={`rounded-md px-3 py-2 text-sm ${over || preview.workingDays === 0 ? 'bg-amber-50 text-amber-900' : 'bg-slate-50 text-slate-700'}`}>
      {preview.workingDays === 0
        ? 'Khoảng ngày này chỉ có thứ Bảy, Chủ nhật hoặc ngày lễ, bạn không cần xin nghỉ.'
        : <>Đơn này tính <b>{preview.workingDays} ngày làm việc</b> (không tính thứ Bảy, Chủ nhật, ngày lễ).</>}
      {holidays.length > 0 && <span className="block text-xs">Ngày lễ trong khoảng: {holidays.map(([d, n]) => `${formatDate(d)} – ${n}`).join('; ')}.</span>}
      {over && <span className="block font-medium">Bạn chỉ còn có thể xin {formatDays(balance.availableDays)} ngày phép năm. Hãy rút ngắn đơn hoặc chọn nghỉ không lương.</span>}
    </div>
  )
}

/** Lịch nghỉ của phòng mình (đơn đã duyệt của đồng nghiệp). */
function TeamCalendar() {
  const [month, setMonth] = useState(monthIso())
  const [state, setState] = useState({ loading: true })
  const load = useCallback(async () => {
    setState({ loading: true })
    try {
      const days = daysOfMonth(month)
      const [team, cal] = await Promise.all([
        http.get('/api/me/leaves/team', { params: { month } }),
        http.get('/api/me/leaves/preview', { params: { startDate: days[0], endDate: days[days.length - 1] } }),
      ])
      setState({ leaves: team.data, holidays: cal.data.holidays })
    } catch (e) {
      setState({ error: errorMessage(e) })
    }
  }, [month])
  useEffect(() => { load() }, [load])
  return (
    <section className="space-y-3 rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <p className="text-sm text-slate-600">Đơn nghỉ đã duyệt của đồng nghiệp cùng phòng, để sắp xếp công việc.</p>
        <MonthPicker value={month} onChange={setMonth} id="team-month" />
      </div>
      {state.loading && <Loading text="Đang tải lịch nghỉ…" />}
      {state.error && <ErrorMessage message={state.error} onRetry={load} />}
      {state.leaves && <LeaveCalendar month={month} leaves={state.leaves} holidays={state.holidays} />}
    </section>
  )
}

/** Nhân viên xem quỹ phép, gửi / rút đơn nghỉ và xem lịch nghỉ của phòng. */
export default function MyLeavesPage() {
  const toast = useToast()
  const [tab, setTab] = useState('mine')
  const [balance, setBalance] = useState(null)
  const loadBalance = useCallback(() => {
    http.get('/api/me/leave-balance').then((r) => setBalance(r.data)).catch(() => setBalance(null))
  }, [])
  useEffect(() => { loadBalance() }, [loadBalance])
  const [page, setPage] = useState(1)
  const [data, setData] = useState({ result: [], meta: null })
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const requestId = useRef(0)

  const load = useCallback(async () => {
    const id = ++requestId.current
    setLoading(true)
    setError('')
    try {
      const response = await http.get('/api/me/leaves', { params: { page, size: 10 } })
      if (id === requestId.current) setData(response.data)
    } catch (e) {
      if (id === requestId.current) setError(errorMessage(e))
    } finally {
      if (id === requestId.current) setLoading(false)
    }
  }, [page])

  useEffect(() => {
    load()
  }, [load])

  // ----- Gửi đơn -----
  const [open, setOpen] = useState(false)
  const [values, setValues] = useState(EMPTY)
  const [errors, setErrors] = useState({})
  const [formError, setFormError] = useState('')
  const [saving, setSaving] = useState(false)

  function openForm() {
    setValues(EMPTY)
    setErrors({})
    setFormError('')
    setOpen(true)
  }

  function set(name, value) {
    setValues((v) => ({ ...v, [name]: value }))
    setErrors((e) => (e[name] ? { ...e, [name]: undefined } : e))
  }

  async function submit(event) {
    event.preventDefault()
    setSaving(true)
    setFormError('')
    try {
      await http.post('/api/me/leaves', { ...values, reason: values.reason.trim() })
      setOpen(false)
      toast('Đã gửi đơn nghỉ phép. Đơn đang chờ duyệt.')
      loadBalance()
      if (page === 1) await load()
      else setPage(1)
    } catch (e) {
      const byField = fieldErrors(e)
      setErrors(byField)
      setFormError(Object.keys(byField).length ? 'Vui lòng kiểm tra lại các ô được đánh dấu.' : errorMessage(e))
    } finally {
      setSaving(false)
    }
  }

  // ----- Rút đơn -----
  const [cancelling, setCancelling] = useState(null)
  const [cancelError, setCancelError] = useState('')
  const [busy, setBusy] = useState(false)

  async function cancel() {
    setBusy(true)
    setCancelError('')
    try {
      await http.delete(`/api/me/leaves/${cancelling.id}`)
      setCancelling(null)
      toast('Đã rút đơn nghỉ phép.')
      loadBalance()
      await load()
    } catch (e) {
      setCancelError(errorMessage(e))
    } finally {
      setBusy(false)
    }
  }

  const columns = [
    { key: 'type', header: 'Loại', className: 'whitespace-nowrap', render: (r) => LEAVE_TYPE_LABELS[r.type] },
    {
      key: 'range', header: 'Thời gian', className: 'whitespace-nowrap',
      render: (r) => <>{formatDate(r.startDate)} – {formatDate(r.endDate)}<span className="block text-xs text-slate-500">{daysText(r)}</span></>,
    },
    { key: 'reason', header: 'Lý do', render: (r) => <span className="line-clamp-2 min-w-40">{r.reason}</span> },
    { key: 'status', header: 'Trạng thái', render: (r) => <LeaveStatus status={r.status} /> },
    {
      key: 'note', header: 'Phản hồi',
      render: (r) => r.reviewedBy
        ? <span className="text-slate-600">{r.reviewNote || 'Không có ghi chú'}<span className="block text-xs text-slate-400">{r.reviewedBy.name}</span></span>
        : <span className="text-slate-400">—</span>,
    },
    {
      key: '_actions', header: <span className="sr-only">Thao tác</span>, className: 'text-right whitespace-nowrap',
      render: (r) => r.status === 'PENDING' && (
        <Button variant="ghost" size="sm" className="text-red-600" onClick={() => { setCancelError(''); setCancelling(r) }}>
          Rút đơn
        </Button>
      ),
    },
  ]

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 className="text-xl font-semibold">Nghỉ phép của tôi</h1>
          <p className="mt-0.5 text-sm text-slate-500">Phép năm: 12 ngày, thêm 1 ngày cho mỗi 5 năm làm việc. Số ngày của đơn chỉ tính ngày làm việc.</p>
        </div>
        <Button onClick={openForm}>+ Tạo đơn nghỉ</Button>
      </div>

      {balance && <BalanceCards balance={balance} />}

      <div role="tablist" aria-label="Nội dung" className="flex gap-1 border-b border-slate-200">
        {[['mine', 'Đơn của tôi'], ['team', 'Lịch nghỉ của phòng']].map(([key, label]) => (
          <button key={key} type="button" role="tab" aria-selected={tab === key} onClick={() => setTab(key)}
            className={`-mb-px border-b-2 px-3 py-2 text-sm font-medium focus-visible:outline-2 focus-visible:outline-brand-600 ${tab === key ? 'border-brand-600 text-brand-700' : 'border-transparent text-slate-500 hover:text-slate-700'}`}>
            {label}
          </button>
        ))}
      </div>

      {tab === 'team' && <TeamCalendar />}

      <section hidden={tab !== 'mine'} className="rounded-lg border border-slate-200 bg-white shadow-sm">
        <DataTable
          caption="Danh sách đơn nghỉ phép của tôi"
          columns={columns}
          rows={data.result}
          loading={loading}
          error={error}
          onRetry={load}
          empty={
            <EmptyState
              title="Bạn chưa có đơn nghỉ phép nào"
              description="Bấm “Tạo đơn nghỉ” khi cần xin nghỉ."
              action={<Button onClick={openForm}>+ Tạo đơn nghỉ</Button>}
            />
          }
        />
        <Pagination meta={data.meta} disabled={loading} onPageChange={setPage} />
      </section>

      <Modal open={open} title="Tạo đơn nghỉ phép" onClose={() => setOpen(false)} busy={saving}>
        <form onSubmit={submit} className="space-y-4">
          <SelectField label="Loại nghỉ" required value={values.type} onChange={(v) => set('type', v)} options={LEAVE_TYPE_OPTIONS} error={errors.type} />
          <div className="grid gap-4 sm:grid-cols-2">
            <TextField label="Từ ngày" type="date" required min={todayIso()} value={values.startDate}
              onChange={(v) => { set('startDate', v); if (!values.endDate || values.endDate < v) set('endDate', v) }} error={errors.startDate} />
            <TextField label="Đến ngày" type="date" required min={values.startDate || todayIso()} value={values.endDate}
              onChange={(v) => set('endDate', v)} error={errors.endDate} hint="Tối đa 30 ngày mỗi đơn" />
          </div>
          <DaysPreview values={values} balance={balance} />
          <TextAreaField label="Lý do" required maxLength={500} value={values.reason} onChange={(v) => set('reason', v)} error={errors.reason} />
          {formError && <p role="alert" className="rounded-md bg-red-50 px-3 py-2 text-sm text-red-700">{formError}</p>}
          <div className="flex justify-end gap-2 pt-1">
            <Button variant="secondary" onClick={() => setOpen(false)} disabled={saving}>Hủy</Button>
            <Button type="submit" loading={saving} loadingText="Đang gửi…">Gửi đơn</Button>
          </div>
        </form>
      </Modal>

      <ConfirmDialog
        open={cancelling !== null}
        title="Rút đơn nghỉ phép?"
        message={cancelling ? `Đơn nghỉ ${formatDate(cancelling.startDate)} – ${formatDate(cancelling.endDate)} sẽ bị xóa.` : ''}
        confirmText="Rút đơn"
        busy={busy}
        error={cancelError}
        onConfirm={cancel}
        onClose={() => setCancelling(null)}
      />
    </div>
  )
}
