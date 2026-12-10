import { useCallback, useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import Button from '../components/Button'
import { SelectField, TextAreaField, TextField } from '../components/Fields'
import Modal, { ConfirmDialog } from '../components/Modal'
import { ErrorMessage, FullPageMessage, Loading } from '../components/States'
import { useToast } from '../components/Toast'
import { errorMessage, fieldErrors, http } from '../config/api'
import { EMPLOYEE_STATUS_OPTIONS, todayIso } from '../config/format'
import EmployeeContracts from '../contract/EmployeeContracts'
import EmployeeDecisions from '../decision/EmployeeDecisions'
import EmployeeRewards from '../reward/EmployeeRewards'
import EmployeeAssets from '../asset/EmployeeAssets'
import ProfileView from '../profile/ProfileView'
import EmployeeForm, { employeeToPayload, employeeToValues } from './EmployeeForm'

function FormError({ message }) {
  return message ? <p role="alert" className="rounded-md bg-red-50 px-3 py-2 text-sm text-red-700">{message}</p> : null
}

const today = todayIso

/** Hồ sơ một nhân viên ở trang quản trị: xem các tab, sửa, đổi tình trạng, cấp lại mật khẩu. */
export default function EmployeeProfilePage() {
  const { id } = useParams()
  const { can, user: me } = useAuth()
  const toast = useToast()
  const navigate = useNavigate()
  const [employee, setEmployee] = useState(null)
  const [error, setError] = useState(null)

  const load = useCallback(async () => {
    setError(null)
    try {
      setEmployee((await http.get(`/api/users/${id}`)).data)
    } catch (e) {
      setError({ status: e.response?.status, message: errorMessage(e) })
    }
  }, [id])

  useEffect(() => {
    load()
  }, [load])

  const canEdit = can('PUT', `/api/users/${id}`)

  // ----- Sửa hồ sơ -----
  const [editing, setEditing] = useState(false)
  const [values, setValues] = useState(null)
  const [errors, setErrors] = useState({})
  const [formError, setFormError] = useState('')
  const [saving, setSaving] = useState(false)
  const set = (name, value) => {
    setValues((v) => ({ ...v, [name]: value }))
    setErrors((e) => (e[name] ? { ...e, [name]: undefined } : e))
  }
  async function saveProfile(event) {
    event.preventDefault()
    setSaving(true)
    setErrors({})
    setFormError('')
    try {
      setEmployee((await http.put(`/api/users/${id}`, employeeToPayload(values, true))).data)
      setEditing(false)
      toast('Đã lưu hồ sơ.')
    } catch (e) {
      const byField = fieldErrors(e)
      setErrors(byField)
      setFormError(Object.keys(byField).length ? 'Vui lòng kiểm tra lại các ô được đánh dấu.' : errorMessage(e))
    } finally {
      setSaving(false)
    }
  }

  // ----- Đổi tình trạng -----
  const [statusForm, setStatusForm] = useState(null)
  const [statusError, setStatusError] = useState('')
  async function saveStatus(event) {
    event.preventDefault()
    setSaving(true)
    setStatusError('')
    try {
      const payload = { status: statusForm.status, date: statusForm.date || null, reason: statusForm.reason }
      setEmployee((await http.put(`/api/users/${id}/status`, payload)).data)
      setStatusForm(null)
      toast('Đã cập nhật tình trạng làm việc.')
    } catch (e) {
      setStatusError(errorMessage(e))
    } finally {
      setSaving(false)
    }
  }

  // ----- Cấp lại mật khẩu tạm -----
  const [resetting, setResetting] = useState(null)
  const [resetError, setResetError] = useState('')
  async function saveReset(event) {
    event.preventDefault()
    setSaving(true)
    setResetError('')
    try {
      await http.put(`/api/users/${id}/reset-password`, { password: resetting })
      setResetting(null)
      toast('Đã cấp mật khẩu tạm. Nhân viên phải đổi mật khẩu ở lần đăng nhập tới.')
      load()
    } catch (e) {
      setResetError(errorMessage(e))
    } finally {
      setSaving(false)
    }
  }

  // ----- Xóa tài khoản (chỉ quản trị viên) -----
  const [deleting, setDeleting] = useState(false)
  const [deleteError, setDeleteError] = useState('')
  async function remove() {
    setSaving(true)
    setDeleteError('')
    try {
      await http.delete(`/api/users/${id}`)
      toast('Đã xóa nhân sự.')
      navigate('/admin/employees')
    } catch (e) {
      setDeleteError(errorMessage(e))
      setSaving(false)
    }
  }

  if (error?.status === 403 || error?.status === 404) {
    return (
      <FullPageMessage
        code={error.status}
        title={error.status === 403 ? 'Bạn không xem được hồ sơ này' : 'Không tìm thấy nhân sự'}
        description={error.message}
        action={<Link to="/admin/employees" className="text-sm font-medium text-brand-700 underline">← Về danh sách nhân sự</Link>}
      />
    )
  }
  if (error) return <ErrorMessage message={error.message} onRetry={load} />
  if (!employee) return <Loading text="Đang tải hồ sơ…" />

  const actions = (
    <>
      {canEdit && <Button variant="secondary" size="sm" onClick={() => { setValues(employeeToValues(employee)); setErrors({}); setFormError(''); setEditing(true) }}>Sửa hồ sơ</Button>}
      {can('PUT', `/api/users/${id}/status`) && employee.id !== me.id && (
        <Button variant="secondary" size="sm" onClick={() => { setStatusError(''); setStatusForm({ status: employee.status === 'ACTIVE' ? 'RESIGNED' : 'ACTIVE', date: today(), reason: '' }) }}>Đổi tình trạng</Button>
      )}
      {can('PUT', `/api/users/${id}/reset-password`) && employee.status !== 'RESIGNED' && employee.id !== me.id && (
        <Button variant="secondary" size="sm" onClick={() => { setResetError(''); setResetting('') }}>Cấp lại mật khẩu</Button>
      )}
      {can('DELETE', `/api/users/${id}`) && employee.id !== me.id && (
        <Button variant="ghost" size="sm" className="text-red-600" onClick={() => { setDeleteError(''); setDeleting(true) }}>Xóa</Button>
      )}
    </>
  )

  return (
    <div className="space-y-4">
      <Link to="/admin/employees" className="text-sm font-medium text-brand-700 hover:underline">← Danh sách nhân sự</Link>
      {employee.mustChangePassword && employee.status !== 'RESIGNED' && (
        <p className="rounded-md bg-amber-50 px-3 py-2 text-sm text-amber-800">Nhân viên chưa đổi mật khẩu tạm (chưa đăng nhập lần đầu).</p>
      )}
      <ProfileView
        employee={employee}
        base={`/api/users/${id}`}
        canEditItems={can('POST', `/api/users/${id}/x`)}
        actions={actions}
        extraTabs={[
          ...(can('GET', '/api/contracts') ? [{ key: 'contracts', label: 'Hợp đồng', render: () => <EmployeeContracts employee={employee} onChanged={load} /> }] : []),
          ...(can('GET', '/api/decisions') ? [{ key: 'decisions', label: 'Quá trình công tác', render: () => <EmployeeDecisions employee={employee} onChanged={load} /> }] : []),
          ...(can('GET', '/api/rewards') ? [{ key: 'rewards', label: 'Khen thưởng', render: () => <EmployeeRewards employee={employee} /> }] : []),
          ...(can('GET', '/api/assets/0') ? [{ key: 'assets', label: 'Tài sản', render: () => <EmployeeAssets employee={employee} /> }] : []),
        ]}
      />

      <Modal open={editing} title={`Sửa hồ sơ – ${employee.name}`} onClose={() => setEditing(false)} busy={saving} size="max-w-3xl">
        {values && (
          <form onSubmit={saveProfile} className="space-y-4" noValidate>
            <EmployeeForm values={values} set={set} errors={errors} editing={employee} />
            <FormError message={formError} />
            <div className="flex justify-end gap-2 border-t border-slate-200 pt-4">
              <Button variant="secondary" onClick={() => setEditing(false)} disabled={saving}>Hủy</Button>
              <Button type="submit" loading={saving} loadingText="Đang lưu…">Lưu hồ sơ</Button>
            </div>
          </form>
        )}
      </Modal>

      <Modal open={statusForm !== null} title="Đổi tình trạng làm việc" onClose={() => setStatusForm(null)} busy={saving}>
        {statusForm && (
          <form onSubmit={saveStatus} className="space-y-4" noValidate>
            <SelectField label="Tình trạng" required options={EMPLOYEE_STATUS_OPTIONS} value={statusForm.status} onChange={(v) => setStatusForm((f) => ({ ...f, status: v }))} />
            {statusForm.status === 'RESIGNED' && (
              <>
                <TextField label="Ngày nghỉ việc" type="date" required value={statusForm.date} onChange={(v) => setStatusForm((f) => ({ ...f, date: v }))} />
                <TextAreaField label="Lý do nghỉ việc" required maxLength={500} value={statusForm.reason} onChange={(v) => setStatusForm((f) => ({ ...f, reason: v }))} />
                <p className="text-sm text-slate-500">Nhân viên đã nghỉ việc không đăng nhập được nữa; hồ sơ vẫn được lưu.</p>
              </>
            )}
            <FormError message={statusError} />
            <div className="flex justify-end gap-2">
              <Button variant="secondary" onClick={() => setStatusForm(null)} disabled={saving}>Hủy</Button>
              <Button type="submit" variant={statusForm.status === 'RESIGNED' ? 'danger' : 'primary'} loading={saving} loadingText="Đang lưu…">Xác nhận</Button>
            </div>
          </form>
        )}
      </Modal>

      <Modal open={resetting !== null} title="Cấp lại mật khẩu tạm" onClose={() => setResetting(null)} busy={saving}>
        <form onSubmit={saveReset} className="space-y-4" noValidate>
          <p className="text-sm text-slate-600">Nhân viên đăng nhập bằng mật khẩu tạm này và phải đổi mật khẩu ngay. Mọi phiên đăng nhập cũ bị đăng xuất.</p>
          <TextField label="Mật khẩu tạm" type="password" required minLength={8} maxLength={72} autoComplete="new-password" hint="Ít nhất 8 ký tự." value={resetting ?? ''} onChange={setResetting} />
          <FormError message={resetError} />
          <div className="flex justify-end gap-2">
            <Button variant="secondary" onClick={() => setResetting(null)} disabled={saving}>Hủy</Button>
            <Button type="submit" loading={saving} loadingText="Đang lưu…">Cấp mật khẩu</Button>
          </div>
        </form>
      </Modal>

      <ConfirmDialog
        open={deleting}
        title="Xóa nhân sự?"
        message={`Hồ sơ và tài khoản của ${employee.name} sẽ bị xóa vĩnh viễn. Nếu nhân viên nghỉ việc, hãy dùng "Đổi tình trạng" để giữ lại hồ sơ.`}
        busy={saving}
        error={deleteError}
        onConfirm={remove}
        onClose={() => setDeleting(false)}
      />
    </div>
  )
}
