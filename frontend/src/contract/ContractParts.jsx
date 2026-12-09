import { useState } from 'react'
import { Link } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import Button from '../components/Button'
import { SelectField, TextAreaField, TextField } from '../components/Fields'
import Modal, { ConfirmDialog } from '../components/Modal'
import { useToast } from '../components/Toast'
import useOptions from '../components/useOptions'
import { errorMessage, fieldErrors, http } from '../config/api'
import {
  CONTRACT_STATUS_LABELS, CONTRACT_STATUS_STYLE, CONTRACT_TYPE_LABELS, CONTRACT_TYPE_OPTIONS, endOfTerm, formatDate,
  formatMoney, todayIso,
} from '../config/format'
import { positionsForDepartment } from '../employee/EmployeeForm'

export function ContractStatusBadge({ status }) {
  return (
    <span className={`inline-flex whitespace-nowrap rounded-full px-2 py-0.5 text-xs font-medium ring-1 ring-inset ${CONTRACT_STATUS_STYLE[status]}`}>
      {CONTRACT_STATUS_LABELS[status]}
    </span>
  )
}

/** Số ngày còn lại của hợp đồng đang hiệu lực: đỏ khi ≤ 7 ngày, vàng khi ≤ 30 ngày. */
export function DaysLeft({ contract: c }) {
  if (c.status !== 'ACTIVE') return <span className="text-slate-400">—</span>
  if (c.daysLeft === null || c.daysLeft === undefined) return <span className="text-slate-500">Không thời hạn</span>
  const tone = c.daysLeft <= 7 ? 'text-red-700 font-semibold' : c.daysLeft <= 30 ? 'text-amber-700 font-medium' : 'text-slate-600'
  return <span className={`whitespace-nowrap ${tone}`}>{c.daysLeft === 0 ? 'Hết hạn hôm nay' : `Còn ${c.daysLeft} ngày`}</span>
}

export function termText(c) {
  return `${formatDate(c.startDate)} – ${c.endDate ? formatDate(c.endDate) : 'không thời hạn'}`
}

function FormError({ message }) {
  return message ? <p role="alert" className="rounded-md bg-red-50 px-3 py-2 text-sm text-red-700">{message}</p> : null
}

const s = (v) => v ?? ''
const num = (v) => (v === '' || v === null ? null : Number(v))

function toValues(c, employee) {
  if (c) {
    return {
      contractNo: c.contractNo, userId: String(c.employee.id), type: c.type, positionId: s(c.position?.id), startDate: c.startDate,
      endDate: s(c.endDate), salary: s(c.salary), allowance: s(c.allowance), signedDate: s(c.signedDate), note: s(c.note),
    }
  }
  return {
    contractNo: '', userId: employee ? String(employee.id) : '', type: 'FIXED_TERM', positionId: s(employee?.position?.id),
    startDate: todayIso(), endDate: endOfTerm(todayIso(), 12), salary: s(employee?.baseSalary), allowance: s(employee?.allowance),
    signedDate: '', note: '',
  }
}

/** Gợi ý thời hạn theo loại: thử việc 2 tháng; có thời hạn 12 / 24 / 36 tháng (tối đa 36 tháng theo luật). */
const TERM_PRESETS = { PROBATION: [1, 2], FIXED_TERM: [12, 24, 36], INDEFINITE: [] }

/**
 * Hộp thoại lập / sửa hợp đồng nháp.
 * contract: hợp đồng đang sửa (null = lập mới); employee: nhân viên được chọn sẵn (từ hồ sơ hoặc danh sách chưa có hợp đồng).
 */
export function ContractFormModal({ open, contract, employee, onClose, onSaved }) {
  return (
    <Modal open={open} title={contract ? `Sửa hợp đồng ${contract.contractNo}` : 'Lập hợp đồng'} onClose={onClose} size="max-w-2xl">
      {open && <ContractForm contract={contract} employee={employee} onClose={onClose} onSaved={onSaved} />}
    </Modal>
  )
}

function ContractForm({ contract, employee, onClose, onSaved }) {
  const toast = useToast()
  const [values, setValues] = useState(() => toValues(contract, employee))
  const [errors, setErrors] = useState({})
  const [formError, setFormError] = useState('')
  const [saving, setSaving] = useState(false)
  const fixedEmployee = contract?.employee || employee
  const people = useOptions(fixedEmployee ? null : '/api/users')
  const departments = useOptions('/api/departments')
  const positions = useOptions('/api/positions')

  const set = (name, value) => {
    setValues((v) => ({ ...v, [name]: value }))
    setErrors((e) => (e[name] ? { ...e, [name]: undefined } : e))
  }
  const person = fixedEmployee || people.items.find((u) => String(u.id) === values.userId)
  const departmentId = person?.department?.id
  const positionOptions = positionsForDepartment(positions.items, departments.items, departmentId, values.positionId)
  const position = positions.items.find((p) => String(p.id) === String(values.positionId))
  const rangeHint = position && (position.minSalary != null || position.maxSalary != null)
    ? `Khung lương của vị trí: ${position.minSalary?.toLocaleString('vi-VN') ?? '…'} – ${position.maxSalary?.toLocaleString('vi-VN') ?? '…'} ₫`
    : undefined

  function choosePerson(id) {
    const p = people.items.find((u) => String(u.id) === id)
    setValues((v) => ({ ...v, userId: id, positionId: s(p?.position?.id), salary: s(p?.baseSalary), allowance: s(p?.allowance) }))
    setErrors((e) => ({ ...e, userId: undefined }))
  }

  function chooseType(type) {
    setValues((v) => ({
      ...v, type,
      endDate: type === 'INDEFINITE' ? '' : endOfTerm(v.startDate, type === 'PROBATION' ? 2 : 12),
    }))
  }

  async function submit(event) {
    event.preventDefault()
    setSaving(true)
    setErrors({})
    setFormError('')
    const payload = {
      contractNo: values.contractNo.trim() || null, userId: num(values.userId), type: values.type || null,
      positionId: num(values.positionId), startDate: values.startDate || null,
      endDate: values.type === 'INDEFINITE' ? null : values.endDate || null, salary: num(values.salary),
      allowance: num(values.allowance), signedDate: values.signedDate || null, note: values.note,
    }
    try {
      const { data } = contract ? await http.put(`/api/contracts/${contract.id}`, payload) : await http.post('/api/contracts', payload)
      toast(contract ? 'Đã lưu hợp đồng.' : `Đã lập hợp đồng nháp ${data.contractNo}. Kích hoạt khi hai bên đã ký.`)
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
    <form onSubmit={submit} className="space-y-4" noValidate>
      <div className="grid gap-4 sm:grid-cols-2">
        {fixedEmployee ? (
          <TextField label="Nhân viên" value={`${fixedEmployee.name}${fixedEmployee.employeeCode ? ` (${fixedEmployee.employeeCode})` : ''}`} onChange={() => {}} disabled />
        ) : (
          <SelectField
            label="Nhân viên"
            required
            placeholder={people.loading ? 'Đang tải…' : '— Chọn nhân viên —'}
            options={people.items.filter((u) => u.status !== 'RESIGNED').map((u) => ({ value: String(u.id), label: `${u.name}${u.employeeCode ? ` (${u.employeeCode})` : ''}` }))}
            value={values.userId}
            onChange={choosePerson}
            error={errors.userId}
          />
        )}
        <TextField label="Số hợp đồng" maxLength={30} placeholder="Để trống: hệ thống tự cấp" hint={contract ? undefined : 'Ví dụ HD2026-0012.'} value={values.contractNo} onChange={(v) => set('contractNo', v)} error={errors.contractNo} />
        <SelectField label="Loại hợp đồng" required options={CONTRACT_TYPE_OPTIONS} value={values.type} onChange={chooseType} error={errors.type} />
        <SelectField
          label="Chức danh trên hợp đồng"
          placeholder={positions.loading ? 'Đang tải…' : '— Giữ chức danh hiện tại —'}
          options={positionOptions.map((p) => ({ value: String(p.id), label: p.department ? `${p.name} (${p.department.name})` : p.name }))}
          value={String(values.positionId)}
          onChange={(v) => set('positionId', v)}
          error={errors.positionId}
        />
        <TextField label="Ngày hiệu lực" type="date" required value={values.startDate} onChange={(v) => set('startDate', v)} error={errors.startDate} />
        <div>
          <TextField
            label="Ngày hết hạn"
            type="date"
            required={values.type !== 'INDEFINITE'}
            disabled={values.type === 'INDEFINITE'}
            min={values.startDate || undefined}
            hint={values.type === 'INDEFINITE' ? 'Hợp đồng không xác định thời hạn.' : values.type === 'PROBATION' ? 'Thử việc tối đa 180 ngày.' : 'Tối đa 36 tháng.'}
            value={values.endDate}
            onChange={(v) => set('endDate', v)}
            error={errors.endDate}
          />
          {TERM_PRESETS[values.type]?.length > 0 && values.startDate && (
            <div className="mt-1.5 flex flex-wrap gap-1.5">
              {TERM_PRESETS[values.type].map((m) => (
                <button key={m} type="button" onClick={() => set('endDate', endOfTerm(values.startDate, m))} className="rounded-full border border-slate-300 px-2 py-0.5 text-xs text-slate-600 hover:border-brand-400 hover:text-brand-700 focus-visible:outline-2 focus-visible:outline-brand-600">
                  {m} tháng
                </button>
              ))}
            </div>
          )}
        </div>
        <TextField label="Lương hợp đồng (₫/tháng)" type="number" required min={0} step={100000} hint={rangeHint} value={values.salary} onChange={(v) => set('salary', v)} error={errors.salary} />
        <TextField label="Phụ cấp (₫/tháng)" type="number" min={0} step={100000} value={values.allowance} onChange={(v) => set('allowance', v)} error={errors.allowance} />
        <TextField label="Ngày ký" type="date" max={todayIso()} hint="Có thể để trống, nhập khi kích hoạt." value={values.signedDate} onChange={(v) => set('signedDate', v)} error={errors.signedDate} />
      </div>
      <TextAreaField label="Ghi chú" maxLength={500} rows={2} value={values.note} onChange={(v) => set('note', v)} error={errors.note} />
      <p className="text-xs text-slate-500">Hợp đồng được lưu ở trạng thái Nháp. Khi kích hoạt, lương, phụ cấp và chức danh trên hợp đồng sẽ được cập nhật vào hồ sơ từ ngày hiệu lực.</p>
      <FormError message={formError} />
      <div className="flex justify-end gap-2 border-t border-slate-200 pt-4">
        <Button variant="secondary" onClick={onClose} disabled={saving}>Hủy</Button>
        <Button type="submit" loading={saving} loadingText="Đang lưu…">{contract ? 'Lưu hợp đồng' : 'Lập hợp đồng nháp'}</Button>
      </div>
    </form>
  )
}

function Info({ items }) {
  return (
    <dl className="grid gap-x-6 gap-y-3 sm:grid-cols-2">
      {items.map(([label, value]) => (
        <div key={label}>
          <dt className="text-xs font-medium text-slate-500">{label}</dt>
          <dd className="mt-0.5 text-sm text-slate-800">{value || value === 0 ? value : <span className="text-slate-400">—</span>}</dd>
        </div>
      ))}
    </dl>
  )
}

/**
 * Chi tiết một hợp đồng kèm các thao tác theo trạng thái và quyền:
 * Nháp → sửa, kích hoạt, xóa; Đang hiệu lực → chấm dứt; mọi trạng thái → in.
 * onChanged(contract | null): gọi sau mỗi thao tác (null khi đã xóa).
 */
export function ContractDetailModal({ contract: c, onClose, onEdit, onChanged, printBase = '/admin/contracts' }) {
  const { can } = useAuth()
  const toast = useToast()
  const [mode, setMode] = useState(null) // 'activate' | 'terminate' | 'delete'
  const [form, setForm] = useState({})
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  if (!c) return null
  const canAct = can('PUT', `/api/contracts/${c.id}/x`)

  async function run(action) {
    setBusy(true)
    setError('')
    try {
      if (action === 'delete') {
        await http.delete(`/api/contracts/${c.id}`)
        toast(`Đã xóa hợp đồng nháp ${c.contractNo}.`)
        setMode(null)
        onChanged(null)
        return
      }
      const body = action === 'activate' ? { signedDate: form.signedDate || null } : { date: form.date || null, reason: form.reason || '' }
      const { data } = await http.put(`/api/contracts/${c.id}/${action}`, body)
      toast(action === 'activate'
        ? (data.applied ? 'Hợp đồng đã có hiệu lực; lương và chức danh trong hồ sơ đã được cập nhật.' : `Đã kích hoạt. Lương và chức danh sẽ cập nhật vào hồ sơ từ ngày ${formatDate(data.startDate)}.`)
        : 'Đã chấm dứt hợp đồng.')
      setMode(null)
      onChanged(data)
    } catch (e) {
      setError(errorMessage(e))
    } finally {
      setBusy(false)
    }
  }

  return (
    <>
      <Modal open={!mode} title={`Hợp đồng ${c.contractNo}`} onClose={onClose} size="max-w-2xl">
        <div className="space-y-4">
          <div className="flex flex-wrap items-center gap-2">
            <ContractStatusBadge status={c.status} />
            <span className="text-sm text-slate-600">{CONTRACT_TYPE_LABELS[c.type]}</span>
            <span className="ml-auto text-sm"><DaysLeft contract={c} /></span>
          </div>
          <Info items={[
            ['Nhân viên', <Link key="e" to={`/admin/employees/${c.employee.id}`} className="font-medium text-brand-700 hover:underline">{c.employee.name}{c.employee.employeeCode ? ` (${c.employee.employeeCode})` : ''}</Link>],
            ['Phòng ban', c.employee.department?.name],
            ['Chức danh trên hợp đồng', c.position?.name || 'Giữ chức danh hiện tại'],
            ['Thời hạn', termText(c)],
            ['Lương hợp đồng', formatMoney(c.salary)],
            ['Phụ cấp', formatMoney(c.allowance)],
            ['Ngày ký', c.signedDate && formatDate(c.signedDate)],
            ['Ngày chấm dứt', c.terminatedDate && formatDate(c.terminatedDate)],
          ]} />
          {c.note && <p className="whitespace-pre-line rounded-md bg-slate-50 px-3 py-2 text-sm text-slate-700">{c.note}</p>}
          {c.status === 'ACTIVE' && !c.applied && (
            <p className="rounded-md bg-sky-50 px-3 py-2 text-sm text-sky-800">Chưa tới ngày hiệu lực: lương và chức danh sẽ được cập nhật vào hồ sơ ngày {formatDate(c.startDate)}.</p>
          )}
          <div className="flex flex-wrap justify-end gap-2 border-t border-slate-200 pt-4">
            <a href={`${printBase}/${c.id}/print`} target="_blank" rel="noreferrer" className="inline-flex items-center rounded-md border border-slate-300 bg-white px-2.5 py-1.5 text-sm font-medium text-slate-700 hover:bg-slate-100 focus-visible:outline-2 focus-visible:outline-slate-400">
              In / lưu PDF
            </a>
            {c.status === 'DRAFT' && can('DELETE', `/api/contracts/${c.id}`) && (
              <Button variant="ghost" size="sm" className="text-red-600" onClick={() => { setError(''); setMode('delete') }}>Xóa nháp</Button>
            )}
            {c.status === 'DRAFT' && can('PUT', `/api/contracts/${c.id}`) && (
              <Button variant="secondary" size="sm" onClick={() => onEdit(c)}>Sửa</Button>
            )}
            {c.status === 'DRAFT' && canAct && (
              <Button size="sm" onClick={() => { setError(''); setForm({ signedDate: c.signedDate || todayIso() }); setMode('activate') }}>Kích hoạt</Button>
            )}
            {c.status === 'ACTIVE' && canAct && (
              <Button variant="danger" size="sm" onClick={() => { setError(''); setForm({ date: todayIso(), reason: '' }); setMode('terminate') }}>Chấm dứt</Button>
            )}
          </div>
        </div>
      </Modal>

      <Modal open={mode === 'activate'} title={`Kích hoạt hợp đồng ${c.contractNo}`} onClose={() => setMode(null)} busy={busy} size="max-w-md">
        <form onSubmit={(e) => { e.preventDefault(); run('activate') }} className="space-y-4" noValidate>
          <p className="text-sm text-slate-600">
            Xác nhận hai bên đã ký. Hợp đồng chuyển sang Đang hiệu lực; từ ngày {formatDate(c.startDate)}, lương {formatMoney(c.salary)}
            {c.position ? ` và chức danh ${c.position.name}` : ''} được cập nhật vào hồ sơ của {c.employee.name}.
          </p>
          <TextField label="Ngày ký" type="date" required max={todayIso()} value={form.signedDate || ''} onChange={(v) => setForm({ signedDate: v })} />
          <FormError message={error} />
          <div className="flex justify-end gap-2">
            <Button variant="secondary" onClick={() => setMode(null)} disabled={busy}>Hủy</Button>
            <Button type="submit" loading={busy} loadingText="Đang kích hoạt…">Kích hoạt</Button>
          </div>
        </form>
      </Modal>

      <Modal open={mode === 'terminate'} title={`Chấm dứt hợp đồng ${c.contractNo}`} onClose={() => setMode(null)} busy={busy} size="max-w-md">
        <form onSubmit={(e) => { e.preventDefault(); run('terminate') }} className="space-y-4" noValidate>
          <p className="text-sm text-slate-600">Hợp đồng kết thúc trước hạn. Lương trong hồ sơ giữ nguyên cho tới khi có hợp đồng mới.</p>
          <TextField label="Ngày chấm dứt" type="date" required min={c.signedDate || undefined} max={c.endDate || undefined} value={form.date || ''} onChange={(v) => setForm((f) => ({ ...f, date: v }))} />
          <TextAreaField label="Lý do" required maxLength={300} rows={2} value={form.reason || ''} onChange={(v) => setForm((f) => ({ ...f, reason: v }))} />
          <FormError message={error} />
          <div className="flex justify-end gap-2">
            <Button variant="secondary" onClick={() => setMode(null)} disabled={busy}>Hủy</Button>
            <Button type="submit" variant="danger" loading={busy} loadingText="Đang lưu…">Chấm dứt hợp đồng</Button>
          </div>
        </form>
      </Modal>

      <ConfirmDialog
        open={mode === 'delete'}
        title="Xóa hợp đồng nháp?"
        message={`Hợp đồng ${c.contractNo} của ${c.employee.name} chưa ký sẽ bị xóa.`}
        busy={busy}
        error={error}
        onConfirm={() => run('delete')}
        onClose={() => setMode(null)}
      />
    </>
  )
}
