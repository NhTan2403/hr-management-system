import { useCallback, useEffect, useRef, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import Avatar from '../components/Avatar'
import Button from '../components/Button'
import { Pagination } from '../components/DataTable'
import { TextAreaField, TextField } from '../components/Fields'
import Modal from '../components/Modal'
import MonthPicker from '../components/MonthPicker'
import { EmptyState, ErrorMessage, Loading } from '../components/States'
import { useToast } from '../components/Toast'
import useScopedDepartments from '../components/useScopedDepartments'
import { errorMessage, fieldErrors, http } from '../config/api'
import { daysOfMonth, formatDate, formatDays, formatTime, monthIso, monthLabel, WEEKDAY_SHORT, weekday } from '../config/format'
import { DAY_STYLE, dayInfo, Legend } from './attendanceParts'

const EDITABLE = new Set(['full', 'half', 'zero', 'missing', 'absent', 'working'])

/** Phòng nhân sự thêm / sửa công một ngày, bắt buộc ghi lý do. */
function EditDayModal({ editing, onClose, onSaved }) {
  const toast = useToast()
  const [values, setValues] = useState({ checkIn: '', checkOut: '', note: '' })
  const [errors, setErrors] = useState({})
  const [formError, setFormError] = useState('')
  const [saving, setSaving] = useState(false)

  useEffect(() => {
    if (!editing) return
    const r = editing.info.record
    setValues({ checkIn: r?.checkIn ? formatTime(r.checkIn) : '', checkOut: r?.checkOut ? formatTime(r.checkOut) : '', note: r?.note || '' })
    setErrors({})
    setFormError('')
  }, [editing])

  const set = (name, value) => {
    setValues((v) => ({ ...v, [name]: value }))
    setErrors((e) => ({ ...e, [name]: undefined }))
  }

  async function submit(event) {
    event.preventDefault()
    setSaving(true)
    setFormError('')
    const payload = { checkIn: values.checkIn || null, checkOut: values.checkOut || null, note: values.note.trim() }
    try {
      const record = editing.info.record
      if (record) await http.put(`/api/attendances/${record.id}`, payload)
      else await http.post('/api/attendances', { ...payload, userId: editing.row.employee.id, workDate: editing.date })
      toast(`Đã lưu công ngày ${formatDate(editing.date)} của ${editing.row.employee.name}.`)
      onSaved()
    } catch (e) {
      const byField = fieldErrors(e)
      setErrors(byField)
      setFormError(Object.keys(byField).length ? 'Vui lòng kiểm tra lại các ô được đánh dấu.' : errorMessage(e))
    } finally {
      setSaving(false)
    }
  }

  const r = editing?.info.record
  return (
    <Modal open={editing !== null} title={r ? 'Sửa công' : 'Thêm công'} onClose={onClose} busy={saving}>
      {editing && (
        <form onSubmit={submit} className="space-y-4">
          <dl className="grid grid-cols-[auto_1fr] gap-x-4 gap-y-1 rounded-md bg-slate-50 p-3 text-sm">
            <dt className="text-slate-500">Nhân viên</dt><dd>{editing.row.employee.name} ({editing.row.employee.employeeCode || '—'})</dd>
            <dt className="text-slate-500">Ngày</dt><dd>{WEEKDAY_SHORT[weekday(editing.date)]}, {formatDate(editing.date)} · {editing.row.shift || 'chưa có ca'}</dd>
            <dt className="text-slate-500">Hiện tại</dt>
            <dd>
              {r ? <>{formatTime(r.checkIn)} – {formatTime(r.checkOut)} · công {formatDays(r.workValue)}{r.lateMinutes ? ` · trễ ${r.lateMinutes} phút` : ''}{r.earlyMinutes ? ` · sớm ${r.earlyMinutes} phút` : ''}</> : 'Chưa chấm công'}
            </dd>
          </dl>
          <div className="grid gap-4 sm:grid-cols-2">
            <TextField label="Giờ vào" type="time" value={values.checkIn} onChange={(v) => set('checkIn', v)} error={errors.checkIn} />
            <TextField label="Giờ ra" type="time" value={values.checkOut} onChange={(v) => set('checkOut', v)} error={errors.checkOut} hint="Để trống cả hai = không tính công" />
          </div>
          <TextAreaField label="Lý do sửa công" required maxLength={255} value={values.note} onChange={(v) => set('note', v)} error={errors.note}
            hint="Ví dụ: Quên bấm ra ca, đã xác nhận với trưởng phòng" />
          {formError && <p role="alert" className="rounded-md bg-red-50 px-3 py-2 text-sm text-red-700">{formError}</p>}
          <div className="flex justify-end gap-2 pt-1">
            <Button variant="secondary" onClick={onClose} disabled={saving}>Hủy</Button>
            <Button type="submit" loading={saving} loadingText="Đang lưu…">Lưu công</Button>
          </div>
        </form>
      )}
    </Modal>
  )
}

/** Bảng công tháng: Phòng nhân sự xem toàn bộ và sửa công; Trưởng phòng xem nhân viên phòng mình. */
export default function TimesheetPage() {
  const { can, user } = useAuth()
  const toast = useToast()
  const canEdit = can('PUT', '/api/attendances/0')
  const canExport = can('GET', '/api/attendances/export')
  const departments = useScopedDepartments()

  const [params, setParams] = useSearchParams()
  const month = params.get('month') || monthIso()
  const departmentId = params.get('departmentId') || ''
  const page = Number(params.get('page') || 1)
  const [search, setSearch] = useState(params.get('keyword') || '')
  const keyword = params.get('keyword') || ''

  const update = useCallback((changes) => {
    setParams((p) => {
      const next = new URLSearchParams(p)
      Object.entries(changes).forEach(([k, v]) => (v ? next.set(k, v) : next.delete(k)))
      if (!('page' in changes)) next.delete('page')
      return next
    }, { replace: true })
  }, [setParams])

  useEffect(() => {
    const timer = setTimeout(() => { if (search.trim() !== keyword) update({ keyword: search.trim() }) }, 350)
    return () => clearTimeout(timer)
  }, [search, keyword, update])

  const [data, setData] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const requestId = useRef(0)

  const load = useCallback(async () => {
    const id = ++requestId.current
    setLoading(true)
    setError('')
    try {
      const query = { month, page, size: 15 }
      if (departmentId) query.departmentId = departmentId
      if (keyword) query.keyword = keyword
      const response = await http.get('/api/attendances', { params: query })
      if (id === requestId.current) setData(response.data)
    } catch (e) {
      if (id === requestId.current) setError(errorMessage(e))
    } finally {
      if (id === requestId.current) setLoading(false)
    }
  }, [month, page, departmentId, keyword])

  useEffect(() => { load() }, [load])

  const [exporting, setExporting] = useState(false)
  async function exportExcel() {
    setExporting(true)
    try {
      const query = { month }
      if (departmentId) query.departmentId = departmentId
      if (keyword) query.keyword = keyword
      const response = await http.get('/api/attendances/export', { params: query, responseType: 'blob' })
      const url = URL.createObjectURL(response.data)
      const a = document.createElement('a')
      a.href = url
      a.download = `bang-cong-${month}.xlsx`
      a.click()
      URL.revokeObjectURL(url)
    } catch (e) {
      toast(`Không xuất được bảng công: ${errorMessage(e)}`)
    } finally {
      setExporting(false)
    }
  }

  const [editing, setEditing] = useState(null)
  const days = daysOfMonth(month)
  const holidayCount = data ? Object.keys(data.holidays).length : 0

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 className="text-xl font-semibold">Bảng công</h1>
          <p className="mt-0.5 text-sm text-slate-500">
            {data ? <>{monthLabel(data.month)}: công chuẩn <b>{data.standardDays}</b> ngày{holidayCount ? `, ${holidayCount} ngày lễ` : ''}.</> : 'Công từng ngày của nhân viên trong tháng.'}
            {canEdit && ' Bấm vào một ô để thêm hoặc sửa công.'}
          </p>
        </div>
        {canExport && <Button variant="secondary" onClick={exportExcel} loading={exporting} loadingText="Đang xuất…">Xuất Excel</Button>}
      </div>

      <section className="rounded-lg border border-slate-200 bg-white shadow-sm">
        <div className="flex flex-wrap items-center gap-3 border-b border-slate-200 p-3">
          <MonthPicker value={month} onChange={(m) => update({ month: m })} />
          <label className="sr-only" htmlFor="ts-dept">Phòng ban</label>
          <select id="ts-dept" value={departmentId} onChange={(e) => update({ departmentId: e.target.value })}
            className="max-w-56 rounded-md border border-slate-300 px-2 py-2 text-sm outline-none focus:border-brand-500 focus:ring-2 focus:ring-brand-200">
            <option value="">Mọi phòng ban</option>
            {departments.items.map((d) => <option key={d.id} value={d.id}>{d.name}</option>)}
          </select>
          <div className="w-full sm:ml-auto sm:max-w-xs">
            <label className="sr-only" htmlFor="ts-search">Tìm nhân viên</label>
            <input id="ts-search" type="search" value={search} onChange={(e) => setSearch(e.target.value)} placeholder="Tìm theo tên hoặc mã nhân viên…"
              className="w-full rounded-md border border-slate-300 px-3 py-2 text-sm outline-none focus:border-brand-500 focus:ring-2 focus:ring-brand-200" />
          </div>
        </div>

        {error && <div className="p-4"><ErrorMessage message={error} onRetry={load} /></div>}
        {!error && !data && <Loading text="Đang tải bảng công…" />}
        {data && data.result.length === 0 && (
          <EmptyState title={keyword ? `Không có nhân viên nào khớp “${keyword}”` : 'Không có nhân viên nào trong tháng này'} />
        )}
        {data && data.result.length > 0 && (
          <div className={`overflow-x-auto ${loading ? 'opacity-60' : ''}`}>
            <table className="w-full border-separate border-spacing-0 text-xs">
              <caption className="sr-only">Bảng công {monthLabel(month)}</caption>
              <thead>
                <tr className="text-slate-500">
                  <th scope="col" className="sticky left-0 z-10 w-32 min-w-32 border-b border-slate-200 bg-white px-2 py-2 text-left text-sm font-semibold sm:w-auto sm:min-w-52 sm:px-3">Nhân viên</th>
                  {days.map((d) => {
                    const wd = weekday(d)
                    return (
                      <th key={d} scope="col" className={`w-8 min-w-8 border-b border-slate-200 px-0.5 py-1 text-center font-medium ${wd === 0 || wd === 6 ? 'bg-slate-50' : ''} ${data.holidays[d] ? 'text-violet-700' : ''}`} title={data.holidays[d]}>
                        <span className="block">{Number(d.slice(8))}</span>
                        <span className="block text-[10px] font-normal">{WEEKDAY_SHORT[wd]}</span>
                      </th>
                    )
                  })}
                  <th scope="col" className="border-b border-l border-slate-200 px-2 py-2 text-right font-semibold" title="Công chấm">Công</th>
                  <th scope="col" className="border-b border-slate-200 px-2 py-2 text-right font-semibold" title="Nghỉ phép năm">Phép</th>
                  <th scope="col" className="border-b border-slate-200 px-2 py-2 text-right font-semibold" title="Công tính lương = công + phép năm">Tính lương</th>
                  <th scope="col" className="border-b border-slate-200 px-2 py-2 text-right font-semibold" title="Số lần đi trễ (tổng phút)">Trễ</th>
                  <th scope="col" className="border-b border-slate-200 px-2 py-2 text-right font-semibold" title="Ngày vắng không có đơn nghỉ">Vắng</th>
                </tr>
              </thead>
              <tbody>
                {data.result.map((row) => (
                  <tr key={row.employee.id} className="group">
                    <th scope="row" className="sticky left-0 z-10 w-32 max-w-32 border-b border-slate-100 bg-white px-2 py-1.5 text-left font-normal group-hover:bg-slate-50 sm:w-auto sm:max-w-none sm:px-3">
                      <span className="flex items-center gap-2">
                        <span className="hidden sm:inline-flex"><Avatar src={row.employee.avatar} name={row.employee.name} size="size-7" /></span>
                        <span className="min-w-0">
                          <span className="block truncate text-sm font-medium text-slate-800">{row.employee.name}</span>
                          <span className="block truncate text-slate-500">
                            {row.employee.employeeCode || '—'} · {row.employee.department || 'Chưa có phòng'}
                            {row.status === 'ON_LEAVE' && <span className="ml-1 text-amber-700">· Tạm nghỉ</span>}
                          </span>
                        </span>
                      </span>
                    </th>
                    {days.map((d) => {
                      const info = dayInfo(d, row, data.holidays, data.today)
                      const r = info.record
                      const flag = r && (r.lateMinutes > 0 || r.earlyMinutes > 0)
                      // Không tự sửa công của chính mình
                      const editable = canEdit && EDITABLE.has(info.kind) && row.employee.id !== user.id
                      const title = [formatDate(d), info.label, r?.lateMinutes ? `trễ ${r.lateMinutes} phút` : '', r?.earlyMinutes ? `sớm ${r.earlyMinutes} phút` : '', r?.note ? `Ghi chú: ${r.note}` : ''].filter(Boolean).join(' · ')
                      const content = (
                        <>
                          {info.symbol}
                          {flag && <span className="absolute top-0.5 right-0.5 size-1.5 rounded-full bg-amber-500" aria-hidden="true" />}
                          {r?.note && <span className="absolute bottom-0.5 left-0.5 size-1.5 rounded-full bg-brand-500" aria-hidden="true" />}
                        </>
                      )
                      return (
                        <td key={d} className={`relative border-b border-slate-100 p-0 text-center font-semibold ${DAY_STYLE[info.kind]}`}>
                          {editable ? (
                            <button type="button" title={title} aria-label={`${row.employee.name}, ${title}. Sửa công`}
                              onClick={() => setEditing({ row, date: d, info })}
                              className="relative block h-8 w-full hover:bg-brand-100 focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-brand-600">
                              {content}
                            </button>
                          ) : (
                            <span title={title} className="relative block h-8 leading-8">{content}</span>
                          )}
                        </td>
                      )
                    })}
                    <td className="border-b border-l border-slate-100 px-2 text-right tabular-nums">{formatDays(row.totals.workDays)}</td>
                    <td className="border-b border-slate-100 px-2 text-right tabular-nums">{formatDays(row.totals.annualLeaveDays)}</td>
                    <td className="border-b border-slate-100 px-2 text-right font-semibold tabular-nums">{formatDays(row.totals.payableDays)}</td>
                    <td className="border-b border-slate-100 px-2 text-right whitespace-nowrap tabular-nums">
                      {row.totals.lateCount ? <span title={`${row.totals.lateMinutes} phút`}>{row.totals.lateCount}</span> : '0'}
                    </td>
                    <td className={`border-b border-slate-100 px-2 text-right tabular-nums ${row.totals.absentDays ? 'font-semibold text-red-700' : ''}`}>{row.totals.absentDays}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        {data && <Pagination meta={data.meta} disabled={loading} onPageChange={(p) => update({ page: String(p) })} />}
        <div className="border-t border-slate-200 p-3"><Legend /></div>
      </section>

      <EditDayModal editing={editing} onClose={() => setEditing(null)} onSaved={() => { setEditing(null); load() }} />
    </div>
  )
}
