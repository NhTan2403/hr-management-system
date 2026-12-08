import { useCallback, useEffect, useState } from 'react'
import Button from '../components/Button'
import { TextField } from '../components/Fields'
import Modal, { ConfirmDialog } from '../components/Modal'
import { ErrorMessage, Loading } from '../components/States'
import { useToast } from '../components/Toast'
import { errorMessage, fieldErrors, http } from '../config/api'
import { PROFILE_KINDS } from './profileKinds'

function emptyValues(fields) {
  return Object.fromEntries(fields.map((f) => [f.name, f.type === 'checkbox' ? false : '']))
}

function toPayload(fields, values) {
  return Object.fromEntries(fields.map((f) => {
    const v = values[f.name]
    if (f.type === 'checkbox') return [f.name, Boolean(v)]
    if (v === '' || v === null || v === undefined) return [f.name, null]
    return [f.name, f.type === 'number' ? Number(v) : v]
  }))
}

/**
 * Một bảng con của hồ sơ (ngân hàng, học vấn…): danh sách thẻ, thêm / sửa trong hộp thoại, xóa có xác nhận.
 * base: "/api/users/12" (Phòng nhân sự) hoặc "/api/me" (nhân viên tự quản lý).
 */
export default function ProfileItemsSection({ base, kind, canEdit }) {
  const config = PROFILE_KINDS[kind]
  const toast = useToast()
  const url = `${base}/${kind}`
  const [items, setItems] = useState(null)
  const [error, setError] = useState('')

  const load = useCallback(async () => {
    setError('')
    try {
      setItems((await http.get(url)).data)
    } catch (e) {
      setError(errorMessage(e))
    }
  }, [url])

  useEffect(() => {
    load()
  }, [load])

  const [editing, setEditing] = useState(null)
  const [values, setValues] = useState({})
  const [errors, setErrors] = useState({})
  const [formError, setFormError] = useState('')
  const [saving, setSaving] = useState(false)
  const [deleting, setDeleting] = useState(null)
  const [deleteError, setDeleteError] = useState('')
  const [removing, setRemoving] = useState(false)

  function open(row) {
    setEditing(row || {})
    setValues(row ? { ...emptyValues(config.fields), ...Object.fromEntries(config.fields.map((f) => [f.name, row[f.name] ?? (f.type === 'checkbox' ? false : '')])) } : emptyValues(config.fields))
    setErrors({})
    setFormError('')
  }

  async function save(event) {
    event.preventDefault()
    setSaving(true)
    setErrors({})
    setFormError('')
    try {
      const payload = toPayload(config.fields, values)
      if (editing.id) await http.put(`${url}/${editing.id}`, payload)
      else await http.post(url, payload)
      toast(editing.id ? `Đã lưu ${config.singular}.` : `Đã thêm ${config.singular}.`)
      setEditing(null)
      await load()
    } catch (e) {
      const byField = fieldErrors(e)
      setErrors(byField)
      setFormError(Object.keys(byField).length ? 'Vui lòng kiểm tra lại các ô được đánh dấu.' : errorMessage(e))
    } finally {
      setSaving(false)
    }
  }

  async function remove() {
    setRemoving(true)
    setDeleteError('')
    try {
      await http.delete(`${url}/${deleting.id}`)
      toast(`Đã xóa ${config.singular}.`)
      setDeleting(null)
      await load()
    } catch (e) {
      setDeleteError(errorMessage(e))
    } finally {
      setRemoving(false)
    }
  }

  return (
    <section className="rounded-lg border border-slate-200 bg-white shadow-sm">
      <div className="flex items-center justify-between gap-3 border-b border-slate-200 px-4 py-3">
        <h3 className="font-semibold">{config.title}</h3>
        {canEdit && <Button size="sm" variant="secondary" onClick={() => open(null)}>+ Thêm</Button>}
      </div>
      {error && <div className="p-4"><ErrorMessage message={error} onRetry={load} /></div>}
      {!error && items === null && <Loading />}
      {items?.length === 0 && <p className="px-4 py-6 text-center text-sm text-slate-500">{config.empty}</p>}
      {items?.length > 0 && (
        <ul className="divide-y divide-slate-100">
          {items.map((row) => {
            const s = config.summary(row)
            return (
              <li key={row.id} className="flex flex-wrap items-start justify-between gap-3 px-4 py-3">
                <div className="min-w-0">
                  <p className="font-medium">
                    {s.title}
                    {s.badge && <span className="ml-2 rounded-full bg-emerald-50 px-2 py-0.5 text-xs font-medium text-emerald-700">{s.badge}</span>}
                  </p>
                  {s.subtitle && <p className="text-sm text-slate-600">{s.subtitle}</p>}
                  {s.meta && <p className="text-xs text-slate-500">{s.meta}</p>}
                  {s.note && <p className="mt-1 text-sm text-slate-600">{s.note}</p>}
                </div>
                {canEdit && (
                  <div className="flex shrink-0 gap-1">
                    <Button variant="ghost" size="sm" className="text-brand-700" onClick={() => open(row)}>Sửa</Button>
                    <Button variant="ghost" size="sm" className="text-red-600" onClick={() => { setDeleteError(''); setDeleting(row) }}>Xóa</Button>
                  </div>
                )}
              </li>
            )
          })}
        </ul>
      )}

      <Modal open={editing !== null} title={`${editing?.id ? 'Sửa' : 'Thêm'} ${config.singular}`} onClose={() => setEditing(null)} busy={saving}>
        <form onSubmit={save} className="space-y-4" noValidate>
          <div className="grid gap-4 sm:grid-cols-2">
            {config.fields.map((f) =>
              f.type === 'checkbox' ? (
                <label key={f.name} className="flex items-center gap-2 text-sm sm:col-span-2">
                  <input type="checkbox" checked={Boolean(values[f.name])} onChange={(e) => setValues((v) => ({ ...v, [f.name]: e.target.checked }))} className="size-4 rounded border-slate-300 text-brand-600 focus:ring-brand-500" />
                  {f.label}
                </label>
              ) : (
                <div key={f.name} className={f.span === 2 ? 'sm:col-span-2' : ''}>
                  <TextField
                    label={f.label}
                    type={f.type || 'text'}
                    required={f.required}
                    maxLength={f.maxLength}
                    min={f.min}
                    max={f.max}
                    hint={f.hint}
                    placeholder={f.placeholder}
                    inputMode={f.inputMode}
                    value={values[f.name] ?? ''}
                    onChange={(v) => { setValues((cur) => ({ ...cur, [f.name]: v })); setErrors((cur) => ({ ...cur, [f.name]: undefined })) }}
                    error={errors[f.name]}
                  />
                </div>
              ),
            )}
          </div>
          {formError && <p role="alert" className="rounded-md bg-red-50 px-3 py-2 text-sm text-red-700">{formError}</p>}
          <div className="flex justify-end gap-2">
            <Button variant="secondary" onClick={() => setEditing(null)} disabled={saving}>Hủy</Button>
            <Button type="submit" loading={saving} loadingText="Đang lưu…">Lưu</Button>
          </div>
        </form>
      </Modal>

      <ConfirmDialog
        open={deleting !== null}
        title={`Xóa ${config.singular}?`}
        message={deleting ? `"${config.summary(deleting).title}" sẽ bị xóa khỏi hồ sơ.` : ''}
        busy={removing}
        error={deleteError}
        onConfirm={remove}
        onClose={() => setDeleting(null)}
      />
    </section>
  )
}
