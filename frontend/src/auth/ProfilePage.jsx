import { useCallback, useEffect, useState } from 'react'
import Button from '../components/Button'
import { SelectField, TextField } from '../components/Fields'
import ImageUpload from '../components/ImageUpload'
import { useToast } from '../components/Toast'
import { errorMessage, fieldErrors, http } from '../config/api'
import { GENDER_OPTIONS, MARITAL_OPTIONS } from '../config/format'
import Modal from '../components/Modal'
import { ErrorMessage, Loading } from '../components/States'
import EmployeeContracts from '../contract/EmployeeContracts'
import EmployeeDecisions from '../decision/EmployeeDecisions'
import EmployeeRewards from '../reward/EmployeeRewards'
import EmployeeAssets from '../asset/EmployeeAssets'
import ProfileView from '../profile/ProfileView'
import { useAuth } from './AuthContext'

function Card({ title, children }) {
  return (
    <section className="rounded-lg border border-slate-200 bg-white p-5 shadow-sm">
      <h2 className="mb-4 font-semibold">{title}</h2>
      {children}
    </section>
  )
}

function FormError({ message }) {
  if (!message) return null
  return (
    <p role="alert" className="rounded-md bg-red-50 px-3 py-2 text-sm text-red-700">
      {message}
    </p>
  )
}

/** Đổi mật khẩu; dùng ở trang hồ sơ và trang bắt đổi mật khẩu lần đầu (truyền onChanged). */
export function PasswordForm({ title = 'Đổi mật khẩu', onChanged }) {
  const { acceptTokens } = useAuth()
  const toast = useToast()
  const empty = { currentPassword: '', newPassword: '', confirm: '' }
  const [form, setForm] = useState(empty)
  const [errors, setErrors] = useState({})
  const [error, setError] = useState('')
  const [saving, setSaving] = useState(false)
  const set = (name) => (value) => setForm((f) => ({ ...f, [name]: value }))

  async function handleSubmit(event) {
    event.preventDefault()
    setError('')
    if (form.newPassword !== form.confirm) {
      setErrors({ confirm: 'Mật khẩu nhập lại không khớp' })
      return
    }
    setSaving(true)
    setErrors({})
    try {
      const { data } = await http.post('/api/auth/change-password', {
        currentPassword: form.currentPassword,
        newPassword: form.newPassword,
      })
      acceptTokens(data)
      setForm(empty)
      toast('Đã đổi mật khẩu. Các thiết bị khác đã bị đăng xuất.')
      if (onChanged) await onChanged()
    } catch (e) {
      const byField = fieldErrors(e)
      setErrors(byField)
      if (!Object.keys(byField).length) setError(errorMessage(e))
    } finally {
      setSaving(false)
    }
  }

  return (
    <Card title={title}>
      <form onSubmit={handleSubmit} className="space-y-4">
        <TextField label="Mật khẩu hiện tại" type="password" required autoComplete="current-password" value={form.currentPassword} onChange={set('currentPassword')} error={errors.currentPassword} />
        <div className="grid gap-4 sm:grid-cols-2">
          <TextField label="Mật khẩu mới" type="password" required minLength={8} maxLength={72} autoComplete="new-password" hint="Ít nhất 8 ký tự." value={form.newPassword} onChange={set('newPassword')} error={errors.newPassword} />
          <TextField label="Nhập lại mật khẩu mới" type="password" required autoComplete="new-password" value={form.confirm} onChange={set('confirm')} error={errors.confirm} />
        </div>
        <FormError message={error} />
        <Button type="submit" loading={saving} loadingText="Đang đổi…">
          Đổi mật khẩu
        </Button>
      </form>
    </Card>
  )
}

const PERSONAL_FIELDS = ['name', 'gender', 'dateOfBirth', 'phone', 'address', 'avatar', 'maritalStatus', 'idNumber',
  'idIssueDate', 'idIssuePlace', 'taxCode', 'socialInsuranceNo']

/** Nhân viên tự sửa thông tin cá nhân (không sửa được công việc, lương). */
function PersonalForm({ employee, onSaved, onCancel }) {
  const { reloadUser } = useAuth()
  const toast = useToast()
  const [form, setForm] = useState(() => Object.fromEntries(PERSONAL_FIELDS.map((f) => [f, employee[f] ?? ''])))
  const [errors, setErrors] = useState({})
  const [error, setError] = useState('')
  const [saving, setSaving] = useState(false)
  const set = (name) => (value) => {
    setForm((f) => ({ ...f, [name]: value }))
    setErrors((e) => ({ ...e, [name]: undefined }))
  }

  async function handleSubmit(event) {
    event.preventDefault()
    setSaving(true)
    setError('')
    setErrors({})
    try {
      const payload = Object.fromEntries(Object.entries(form).map(([k, v]) => [k, v === '' ? null : v]))
      payload.name = form.name
      await http.put('/api/auth/me', payload)
      await reloadUser()
      toast('Đã lưu thông tin cá nhân.')
      onSaved()
    } catch (e) {
      const byField = fieldErrors(e)
      setErrors(byField)
      setError(Object.keys(byField).length ? 'Vui lòng kiểm tra lại các ô được đánh dấu.' : errorMessage(e))
    } finally {
      setSaving(false)
    }
  }

  return (
    <form onSubmit={handleSubmit} className="space-y-4" noValidate>
      <ImageUpload label="Ảnh đại diện" folder="avatars" name={form.name} value={form.avatar} onChange={set('avatar')} />
      <div className="grid gap-4 sm:grid-cols-3">
        <div className="sm:col-span-2">
          <TextField label="Họ và tên" required maxLength={100} value={form.name} onChange={set('name')} error={errors.name} />
        </div>
        <TextField label="Số điện thoại" maxLength={20} value={form.phone} onChange={set('phone')} error={errors.phone} />
        <SelectField label="Giới tính" placeholder="— Chưa chọn —" options={GENDER_OPTIONS} value={form.gender} onChange={set('gender')} error={errors.gender} />
        <TextField label="Ngày sinh" type="date" value={form.dateOfBirth} onChange={set('dateOfBirth')} error={errors.dateOfBirth} />
        <SelectField label="Tình trạng hôn nhân" placeholder="— Chưa chọn —" options={MARITAL_OPTIONS} value={form.maritalStatus} onChange={set('maritalStatus')} error={errors.maritalStatus} />
        <TextField label="Số CCCD" maxLength={20} inputMode="numeric" value={form.idNumber} onChange={set('idNumber')} error={errors.idNumber} />
        <TextField label="Ngày cấp" type="date" value={form.idIssueDate} onChange={set('idIssueDate')} error={errors.idIssueDate} />
        <TextField label="Nơi cấp" maxLength={100} value={form.idIssuePlace} onChange={set('idIssuePlace')} error={errors.idIssuePlace} />
        <TextField label="Mã số thuế cá nhân" maxLength={20} value={form.taxCode} onChange={set('taxCode')} error={errors.taxCode} />
        <TextField label="Số sổ BHXH" maxLength={20} value={form.socialInsuranceNo} onChange={set('socialInsuranceNo')} error={errors.socialInsuranceNo} />
      </div>
      <TextField label="Địa chỉ" maxLength={255} value={form.address} onChange={set('address')} error={errors.address} />
      <FormError message={error} />
      <div className="flex justify-end gap-2">
        <Button variant="secondary" onClick={onCancel} disabled={saving}>Hủy</Button>
        <Button type="submit" loading={saving} loadingText="Đang lưu…">Lưu</Button>
      </div>
    </form>
  )
}

/** Trang "Của tôi": toàn bộ hồ sơ của người đang đăng nhập, tự sửa thông tin cá nhân và các mục hồ sơ. */
export default function ProfilePage() {
  const [employee, setEmployee] = useState(null)
  const [error, setError] = useState('')
  const [editing, setEditing] = useState(false)

  const load = useCallback(async () => {
    setError('')
    try {
      setEmployee((await http.get('/api/me/profile')).data)
    } catch (e) {
      setError(errorMessage(e))
    }
  }, [])

  useEffect(() => {
    load()
  }, [load])

  if (error) return <ErrorMessage message={error} onRetry={load} />
  if (!employee) return <Loading text="Đang tải hồ sơ…" />

  return (
    <>
      <ProfileView
        employee={employee}
        base="/api/me"
        canEditItems
        actions={<Button variant="secondary" size="sm" onClick={() => setEditing(true)}>Sửa thông tin cá nhân</Button>}
        extraTabs={[
          { key: 'contracts', label: 'Hợp đồng', render: () => <EmployeeContracts employee={employee} mine /> },
          { key: 'decisions', label: 'Quá trình công tác', render: () => <EmployeeDecisions employee={employee} mine onChanged={load} /> },
          { key: 'rewards', label: 'Khen thưởng', render: () => <EmployeeRewards employee={employee} mine /> },
          { key: 'assets', label: 'Tài sản', render: () => <EmployeeAssets employee={employee} mine /> },
          { key: 'password', label: 'Đổi mật khẩu', render: () => <div className="max-w-2xl"><PasswordForm /></div> },
        ]}
      />
      <Modal open={editing} title="Sửa thông tin cá nhân" onClose={() => setEditing(false)} size="max-w-3xl">
        {editing && <PersonalForm employee={employee} onSaved={() => { setEditing(false); load() }} onCancel={() => setEditing(false)} />}
      </Modal>
    </>
  )
}
