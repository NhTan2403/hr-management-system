import { useEffect, useMemo, useState } from 'react'
import Button from '../components/Button'
import { SelectField, TextAreaField, TextField } from '../components/Fields'
import Modal from '../components/Modal'
import { useToast } from '../components/Toast'
import useOptions from '../components/useOptions'
import { errorMessage, fieldErrors, http } from '../config/api'
import {
  DECISION_STATUS_LABELS, DECISION_STATUS_STYLE, DECISION_TYPE_LABELS, DECISION_TYPE_OPTIONS,
  formatDate, formatMoney, formatSalaryRange, todayIso,
} from '../config/format'
import { positionsForDepartment } from '../employee/EmployeeForm'

export function DecisionStatusBadge({ status }) {
  return (
    <span className={`inline-flex rounded-full px-2 py-0.5 text-xs font-medium whitespace-nowrap ring-1 ring-inset ${DECISION_STATUS_STYLE[status]}`}>
      {DECISION_STATUS_LABELS[status]}
    </span>
  )
}

function Change({ label, from, to }) {
  return (
    <span className="block">
      <span className="text-slate-500">{label}: </span>
      {from || '—'} <span aria-hidden="true">→</span><span className="sr-only">thành</span> <b className="font-medium text-slate-900">{to || '—'}</b>
    </span>
  )
}

/** Những gì quyết định thay đổi (phòng ban, vị trí, lương). Lương ẩn với người không được xem. */
export function ChangeSummary({ d }) {
  const salary = d.newSalary != null
    ? <Change label="Lương" from={d.salaryVisible ? formatMoney(d.oldSalary) : 'ẩn'} to={formatMoney(d.newSalary)} />
    : null
  return (
    <span className="text-sm">
      {d.newDepartment && <Change label="Phòng" from={d.oldDepartment?.name} to={d.newDepartment.name} />}
      {d.newPosition && <Change label="Vị trí" from={d.oldPosition?.name} to={d.newPosition.name} />}
      {salary}
      {!d.newDepartment && !d.newPosition && d.newSalary == null && <span className="text-slate-400">Không đổi</span>}
    </span>
  )
}

/** Gợi ý theo loại quyết định: trường nào bắt buộc. */
const TYPE_HINT = {
  APPOINTMENT: 'Chọn vị trí mới; có thể đổi phòng ban, lương cùng lúc.',
  SALARY_INCREASE: 'Chỉ đổi lương: lương mới phải cao hơn lương hiện tại và trong khung lương của vị trí.',
  TRANSFER: 'Chọn phòng ban mới; vị trí phải dùng chung hoặc thuộc phòng mới.',
  DEMOTION: 'Lương mới phải thấp hơn lương hiện tại; có thể đổi vị trí.',
}

/**
 * Hộp thoại lập đề xuất.
 * - employee: chọn sẵn người (tab hồ sơ); không có thì cho chọn trong danh sách (trong phạm vi người gọi)
 * - self: nhân viên tự đề xuất qua /api/me/decisions
 */
export function DecisionFormModal({ open, employee, self = false, onClose, onSaved }) {
  const toast = useToast()
  const people = useOptions(open && !employee && !self ? '/api/users' : null)
  const departments = useOptions(open ? '/api/departments' : null)
  const positions = useOptions(open ? '/api/positions' : null)
  const [values, setValues] = useState({})
  const [target, setTarget] = useState(null)
  const [errors, setErrors] = useState({})
  const [formError, setFormError] = useState('')
  const [saving, setSaving] = useState(false)

  useEffect(() => {
    if (!open) return
    setValues({ userId: employee ? String(employee.id) : '', type: 'SALARY_INCREASE', newDepartmentId: '', newPositionId: '', newSalary: '', effectiveDate: todayIso(), reason: '' })
    setTarget(employee || null)
    setErrors({})
    setFormError('')
  }, [open, employee])

  // Chọn nhân viên trong danh sách thì nạp hồ sơ để biết phòng, vị trí, lương hiện tại
  useEffect(() => {
    if (!open || employee || self || !values.userId) return undefined
    let active = true
    http.get(`/api/users/${values.userId}`).then((r) => active && setTarget(r.data)).catch(() => active && setTarget(null))
    return () => { active = false }
  }, [open, employee, self, values.userId])

  const set = (name, value) => {
    setValues((v) => ({ ...v, [name]: value }))
    setErrors((e) => ({ ...e, [name]: undefined }))
  }

  const deptId = values.newDepartmentId || target?.department?.id || ''
  const posOptions = useMemo(
    () => positionsForDepartment(positions.items, departments.items, deptId, values.newPositionId),
    [positions.items, departments.items, deptId, values.newPositionId],
  )
  const chosenPos = positions.items.find((p) => String(p.id) === String(values.newPositionId || target?.position?.id))
  const needDept = values.type === 'TRANSFER'
  const needPos = values.type === 'APPOINTMENT'
  const salaryOnly = values.type === 'SALARY_INCREASE'

  async function submit(event) {
    event.preventDefault()
    setSaving(true)
    setFormError('')
    const num = (v) => (v === '' || v == null ? null : Number(v))
    const payload = {
      userId: self ? null : num(values.userId), type: values.type,
      newDepartmentId: salaryOnly ? null : num(values.newDepartmentId),
      newPositionId: salaryOnly ? null : num(values.newPositionId),
      newSalary: num(values.newSalary), effectiveDate: values.effectiveDate, reason: values.reason.trim(),
    }
    try {
      const { data } = await http.post(self ? '/api/me/decisions' : '/api/decisions', payload)
      toast(`Đã gửi đề xuất ${DECISION_TYPE_LABELS[data.type].toLowerCase()} cho ${data.employee.name}. Đề xuất đang chờ duyệt.`)
      onSaved(data)
    } catch (e) {
      const byField = fieldErrors(e)
      setErrors(byField)
      setFormError(Object.keys(byField).length ? 'Vui lòng kiểm tra lại các ô được đánh dấu.' : errorMessage(e))
    } finally {
      setSaving(false)
    }
  }

  return (
    <Modal open={open} title={self ? 'Đề xuất cho bản thân' : 'Đề xuất quyết định nhân sự'} onClose={onClose} busy={saving} size="max-w-2xl">
      <form onSubmit={submit} className="space-y-4">
        {!employee && !self && (
          <SelectField label="Nhân viên" required placeholder={people.loading ? 'Đang tải…' : '— Chọn nhân viên —'} value={values.userId}
            options={people.items.filter((u) => u.status !== 'RESIGNED').map((u) => ({ value: String(u.id), label: `${u.name}${u.employeeCode ? ` (${u.employeeCode})` : ''}` }))}
            onChange={(v) => set('userId', v)} error={errors.userId} />
        )}
        {target && (
          <dl className="grid grid-cols-[auto_1fr] gap-x-4 gap-y-1 rounded-md bg-slate-50 p-3 text-sm">
            <dt className="text-slate-500">Hiện tại</dt>
            <dd>{target.department?.name || 'Chưa có phòng'} · {target.position?.name || 'Chưa có vị trí'}{target.baseSalary != null && ` · ${formatMoney(target.baseSalary)}`}</dd>
          </dl>
        )}
        <SelectField label="Loại quyết định" required value={values.type} options={DECISION_TYPE_OPTIONS} onChange={(v) => set('type', v)} error={errors.type}
          hint={TYPE_HINT[values.type]} />
        {!salaryOnly && (
          <div className="grid gap-4 sm:grid-cols-2">
            <SelectField label="Phòng ban mới" required={needDept} placeholder={departments.loading ? 'Đang tải…' : needDept ? '— Chọn phòng ban —' : '— Giữ nguyên —'} value={values.newDepartmentId}
              options={departments.items.map((d) => ({ value: String(d.id), label: d.name }))}
              onChange={(v) => { set('newDepartmentId', v); set('newPositionId', '') }} error={errors.newDepartmentId} />
            <SelectField label="Vị trí mới" required={needPos} placeholder={positions.loading ? 'Đang tải…' : needPos ? '— Chọn vị trí —' : '— Giữ nguyên —'} value={values.newPositionId}
              options={posOptions.map((p) => ({ value: String(p.id), label: p.department ? `${p.name} (${p.department.name})` : p.name }))}
              onChange={(v) => set('newPositionId', v)} error={errors.newPositionId} />
          </div>
        )}
        <div className="grid gap-4 sm:grid-cols-2">
          <TextField label="Lương mới (₫)" type="number" min={0} step={100000} required={salaryOnly || values.type === 'DEMOTION'} value={values.newSalary}
            onChange={(v) => set('newSalary', v)} error={errors.newSalary}
            hint={chosenPos && (chosenPos.minSalary != null || chosenPos.maxSalary != null) ? `Khung lương: ${formatSalaryRange(chosenPos.minSalary, chosenPos.maxSalary)}` : 'Để trống: giữ nguyên lương'} />
          <TextField label="Ngày hiệu lực" type="date" required value={values.effectiveDate} onChange={(v) => set('effectiveDate', v)} error={errors.effectiveDate}
            hint="Tới ngày này hệ thống tự cập nhật hồ sơ (sau khi được duyệt)" />
        </div>
        <TextAreaField label="Lý do" required maxLength={500} value={values.reason} onChange={(v) => set('reason', v)} error={errors.reason} />
        {formError && <p role="alert" className="rounded-md bg-red-50 px-3 py-2 text-sm text-red-700">{formError}</p>}
        <div className="flex justify-end gap-2 pt-1">
          <Button variant="secondary" onClick={onClose} disabled={saving}>Hủy</Button>
          <Button type="submit" loading={saving} loadingText="Đang gửi…">Gửi đề xuất</Button>
        </div>
      </form>
    </Modal>
  )
}

/** Duyệt / từ chối một đề xuất (Phòng nhân sự). */
export function ReviewModal({ reviewing, onClose, onDone }) {
  const toast = useToast()
  const [note, setNote] = useState('')
  const [error, setError] = useState('')
  const [saving, setSaving] = useState(false)
  useEffect(() => { setNote(''); setError('') }, [reviewing])
  if (!reviewing) return <Modal open={false} onClose={onClose} title="" />
  const { d, approve } = reviewing
  const effectiveNow = d.effectiveDate <= todayIso()

  async function submit(event) {
    event.preventDefault()
    setSaving(true)
    setError('')
    try {
      const { data } = await http.put(`/api/decisions/${d.id}/${approve ? 'approve' : 'reject'}`, { note: note.trim() || null })
      toast(approve
        ? `Đã duyệt quyết định ${data.decisionNo}${data.status === 'APPLIED' ? ', hồ sơ đã được cập nhật' : `, áp dụng từ ${formatDate(data.effectiveDate)}`}.`
        : `Đã từ chối đề xuất của ${d.employee.name}.`)
      onDone(data)
    } catch (e) {
      setError(errorMessage(e))
    } finally {
      setSaving(false)
    }
  }

  return (
    <Modal open title={approve ? 'Duyệt quyết định' : 'Từ chối đề xuất'} onClose={onClose} busy={saving}>
      <form onSubmit={submit} className="space-y-4">
        <dl className="grid grid-cols-[auto_1fr] gap-x-4 gap-y-1 rounded-md bg-slate-50 p-3 text-sm">
          <dt className="text-slate-500">Nhân viên</dt><dd>{d.employee.name}</dd>
          <dt className="text-slate-500">Loại</dt><dd>{DECISION_TYPE_LABELS[d.type]}</dd>
          <dt className="text-slate-500">Thay đổi</dt><dd><ChangeSummary d={d} /></dd>
          <dt className="text-slate-500">Hiệu lực</dt><dd>{formatDate(d.effectiveDate)}</dd>
          <dt className="text-slate-500">Lý do</dt><dd className="break-words">{d.reason}</dd>
          <dt className="text-slate-500">Đề xuất bởi</dt><dd>{d.proposedBy?.name}</dd>
        </dl>
        {approve && (
          <p className="text-sm text-slate-600">
            {effectiveNow ? 'Ngày hiệu lực đã tới: duyệt xong hồ sơ nhân viên được cập nhật ngay.' : `Hồ sơ sẽ tự cập nhật vào ngày ${formatDate(d.effectiveDate)}.`} Số quyết định được cấp khi duyệt.
          </p>
        )}
        <TextAreaField label={approve ? 'Ghi chú' : 'Lý do từ chối'} required={!approve} maxLength={255} value={note} onChange={setNote} />
        {error && <p role="alert" className="rounded-md bg-red-50 px-3 py-2 text-sm text-red-700">{error}</p>}
        <div className="flex justify-end gap-2 pt-1">
          <Button variant="secondary" onClick={onClose} disabled={saving}>Hủy</Button>
          <Button type="submit" variant={approve ? 'primary' : 'danger'} loading={saving}>{approve ? 'Duyệt' : 'Từ chối'}</Button>
        </div>
      </form>
    </Modal>
  )
}

/** Biểu đồ bậc thang lương theo thời gian (SVG, không cần thư viện). points: [{ date, salary, label }] tăng dần theo ngày. */
export function SalaryChart({ points }) {
  if (!points || points.length === 0) {
    return <p className="py-6 text-center text-sm text-slate-500">Chưa có mốc lương nào (lương lấy từ hợp đồng và quyết định đã áp dụng).</p>
  }
  const W = 640
  const H = 220
  const pad = { l: 64, r: 16, t: 16, b: 32 }
  const today = todayIso()
  const series = [...points, { date: today > points[points.length - 1].date ? today : points[points.length - 1].date, salary: points[points.length - 1].salary, end: true }]
  const t = (iso) => new Date(iso).getTime()
  const x0 = t(series[0].date)
  const x1 = Math.max(t(series[series.length - 1].date), x0 + 86400000)
  const max = Math.max(...series.map((p) => p.salary))
  const min = Math.min(...series.map((p) => p.salary))
  const lo = Math.max(0, min - (max - min || max) * 0.25)
  const hi = max + (max - lo) * 0.1
  const sx = (iso) => pad.l + ((t(iso) - x0) / (x1 - x0)) * (W - pad.l - pad.r)
  const sy = (v) => pad.t + (1 - (v - lo) / (hi - lo || 1)) * (H - pad.t - pad.b)
  let d = `M ${sx(series[0].date)} ${sy(series[0].salary)}`
  for (let i = 1; i < series.length; i++) {
    d += ` H ${sx(series[i].date)} V ${sy(series[i].salary)}`
  }
  // Nhãn tháng dưới trục: bỏ nhãn quá sát nhãn trước để không đè nhau (luôn giữ mốc cuối)
  const labelled = new Set()
  let lastX = -Infinity
  points.forEach((p, i) => {
    const x = sx(p.date)
    if (x - lastX >= 48 || i === points.length - 1) {
      if (i === points.length - 1 && x - lastX < 48) labelled.delete([...labelled].pop())
      labelled.add(i)
      lastX = x
    }
  })
  const ticks = [lo, (lo + hi) / 2, hi]
  const million = (v) => `${(v / 1_000_000).toLocaleString('vi-VN', { maximumFractionDigits: 1 })} tr`
  return (
    <figure className="space-y-2">
      <svg viewBox={`0 0 ${W} ${H}`} className="w-full" role="img" aria-label={`Lương từ ${formatMoney(points[0].salary)} lên ${formatMoney(points[points.length - 1].salary)}`}>
        {ticks.map((v) => (
          <g key={v}>
            <line x1={pad.l} x2={W - pad.r} y1={sy(v)} y2={sy(v)} className="stroke-slate-200" />
            <text x={pad.l - 8} y={sy(v) + 4} textAnchor="end" className="fill-slate-500 text-[11px]">{million(v)}</text>
          </g>
        ))}
        <path d={d} fill="none" className="stroke-brand-600" strokeWidth="2.5" />
        {points.map((p, i) => (
          <g key={`${p.date}-${p.salary}`}>
            <circle cx={sx(p.date)} cy={sy(p.salary)} r="4" className={p.source === 'DECISION' ? 'fill-emerald-600' : 'fill-brand-600'}>
              <title>{`${formatDate(p.date)}: ${formatMoney(p.salary)} — ${p.label}`}</title>
            </circle>
            {labelled.has(i) && (
              <text x={sx(p.date)} y={H - 10} textAnchor={sx(p.date) > W - pad.r - 30 ? 'end' : sx(p.date) < pad.l + 30 ? 'start' : 'middle'}
                className="fill-slate-500 text-[10px]">{p.date.slice(0, 7).split('-').reverse().join('/')}</text>
            )}
          </g>
        ))}
      </svg>
      <figcaption className="flex flex-wrap gap-4 text-xs text-slate-600">
        <span className="flex items-center gap-1.5"><span className="size-2.5 rounded-full bg-brand-600" aria-hidden="true" /> Hợp đồng</span>
        <span className="flex items-center gap-1.5"><span className="size-2.5 rounded-full bg-emerald-600" aria-hidden="true" /> Quyết định</span>
      </figcaption>
      <ol className="divide-y divide-slate-100 text-sm">
        {[...points].reverse().map((p) => (
          <li key={`${p.date}-${p.label}`} className="flex flex-wrap justify-between gap-2 py-1.5">
            <span>{formatDate(p.date)} · {p.label}</span>
            <span className="font-medium tabular-nums">{formatMoney(p.salary)}</span>
          </li>
        ))}
      </ol>
    </figure>
  )
}
