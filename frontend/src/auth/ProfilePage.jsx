import { useState } from 'react'
import Button from '../components/Button'
import { SelectField, TextField } from '../components/Fields'
import ImageUpload from '../components/ImageUpload'
import { useToast } from '../components/Toast'
import { errorMessage, fieldErrors, http } from '../config/api'
import { GENDER_OPTIONS } from '../config/format'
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

function ProfileForm() {
  const { user, reloadUser } = useAuth()
  const toast = useToast()
  const [form, setForm] = useState({
    name: user.name,
    age: user.age ?? '',
    gender: user.gender || '',
    address: user.address || '',
    avatar: user.avatar || '',
  })
  const [errors, setErrors] = useState({})
  const [error, setError] = useState('')
  const [saving, setSaving] = useState(false)
  const set = (name) => (value) => setForm((f) => ({ ...f, [name]: value }))

  async function handleSubmit(event) {
    event.preventDefault()
    setSaving(true)
    setError('')
    setErrors({})
    try {
      await http.put('/api/auth/me', {
        ...form,
        age: form.age === '' ? null : Number(form.age),
        gender: form.gender || null,
      })
      await reloadUser()
      toast('Đã lưu hồ sơ.')
    } catch (e) {
      const byField = fieldErrors(e)
      setErrors(byField)
      if (!Object.keys(byField).length) setError(errorMessage(e))
    } finally {
      setSaving(false)
    }
  }

  return (
    <Card title="Thông tin cá nhân">
      <form onSubmit={handleSubmit} className="space-y-4">
        <ImageUpload label="Ảnh đại diện" folder="avatars" name={form.name} value={form.avatar} onChange={set('avatar')} />
        <div className="grid gap-4 sm:grid-cols-2">
          <TextField label="Họ tên" required maxLength={100} value={form.name} onChange={set('name')} error={errors.name} />
          <TextField label="Email" value={user.email} onChange={() => {}} disabled hint="Email dùng để đăng nhập, không đổi được." />
          <TextField label="Tuổi" type="number" min={0} max={150} value={form.age} onChange={set('age')} error={errors.age} />
          <SelectField label="Giới tính" placeholder="— Chưa chọn —" options={GENDER_OPTIONS} value={form.gender} onChange={set('gender')} error={errors.gender} />
        </div>
        <TextField label="Địa chỉ" maxLength={255} value={form.address} onChange={set('address')} error={errors.address} />
        <dl className="grid gap-x-4 gap-y-1 text-sm sm:grid-cols-2">
          <div>
            <dt className="text-slate-500">Công ty</dt>
            <dd>{user.company?.name || '—'}</dd>
          </div>
          <div>
            <dt className="text-slate-500">Vai trò</dt>
            <dd>{user.roles.map((r) => r.name).join(', ') || '—'}</dd>
          </div>
        </dl>
        <FormError message={error} />
        <Button type="submit" loading={saving} loadingText="Đang lưu…">
          Lưu hồ sơ
        </Button>
      </form>
    </Card>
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

export default function ProfilePage() {
  return (
    <div className="mx-auto max-w-2xl space-y-4">
      <h1 className="text-xl font-semibold">Hồ sơ cá nhân</h1>
      <ProfileForm />
      <PasswordForm />
    </div>
  )
}
