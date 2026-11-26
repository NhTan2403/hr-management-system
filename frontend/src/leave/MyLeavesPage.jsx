import { useCallback, useEffect, useRef, useState } from 'react'
import Button from '../components/Button'
import DataTable, { Pagination } from '../components/DataTable'
import { SelectField, TextAreaField, TextField } from '../components/Fields'
import Modal, { ConfirmDialog } from '../components/Modal'
import { EmptyState } from '../components/States'
import { useToast } from '../components/Toast'
import { errorMessage, fieldErrors, http } from '../config/api'
import { formatDate, LEAVE_TYPE_LABELS, LEAVE_TYPE_OPTIONS } from '../config/format'
import LeaveStatus from './LeaveStatus'

const today = () => new Date().toLocaleDateString('sv-SE') // yyyy-mm-dd theo giờ máy
const EMPTY = { type: 'ANNUAL', startDate: '', endDate: '', reason: '' }

/** Nhân viên xem, gửi và rút đơn nghỉ phép của chính mình. */
export default function MyLeavesPage() {
  const toast = useToast()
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
      render: (r) => `${formatDate(r.startDate)} – ${formatDate(r.endDate)} (${r.days} ngày)`,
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
      key: '_actions', header: <span className="sr-only">Thao tác</span>, className: 'text-right',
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
          <p className="mt-0.5 text-sm text-slate-500">Gửi đơn và theo dõi kết quả duyệt.</p>
        </div>
        <Button onClick={openForm}>+ Tạo đơn nghỉ</Button>
      </div>

      <section className="rounded-lg border border-slate-200 bg-white shadow-sm">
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
            <TextField label="Từ ngày" type="date" required min={today()} value={values.startDate}
              onChange={(v) => set('startDate', v)} error={errors.startDate} />
            <TextField label="Đến ngày" type="date" required min={values.startDate || today()} value={values.endDate}
              onChange={(v) => set('endDate', v)} error={errors.endDate} hint="Tối đa 30 ngày mỗi đơn" />
          </div>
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
