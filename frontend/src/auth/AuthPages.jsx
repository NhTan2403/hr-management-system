import { useState } from 'react'
import Button from '../components/Button'
import { TextField } from '../components/Fields'
import { errorMessage } from '../config/api'
import { useAuth } from './AuthContext'

function AuthCard({ title, subtitle, children, footer }) {
  return (
    <div className="flex min-h-dvh items-center justify-center px-4 py-10">
      <div className="w-full max-w-sm">
        <div className="mb-6 text-center">
          <span aria-hidden="true" className="inline-flex size-10 items-center justify-center rounded-lg bg-brand-600 font-semibold text-white">
            NS
          </span>
          <h1 className="mt-3 text-xl font-semibold">{title}</h1>
          <p className="mt-1 text-sm text-slate-500">{subtitle}</p>
        </div>
        <div className="rounded-lg border border-slate-200 bg-white p-5 shadow-sm">{children}</div>
        <p className="mt-4 text-center text-sm text-slate-600">{footer}</p>
      </div>
    </div>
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

export function LoginPage() {
  const { login } = useAuth()
  const [form, setForm] = useState({ email: '', password: '' })
  const [error, setError] = useState('')
  const [submitting, setSubmitting] = useState(false)

  async function handleSubmit(event) {
    event.preventDefault()
    setSubmitting(true)
    setError('')
    try {
      await login(form.email, form.password) // GuestOnly tự chuyển trang khi đã có người dùng
    } catch (e) {
      setError(errorMessage(e))
      setSubmitting(false)
    }
  }

  return (
    <AuthCard
      title="Đăng nhập"
      subtitle="Hệ Thống Quản Lý Nhân Sự"
      footer="Chưa có tài khoản? Liên hệ quản trị viên để được cấp."
    >
      <form onSubmit={handleSubmit} className="space-y-4">
        <TextField label="Email" type="email" required autoComplete="username" autoFocus value={form.email} onChange={(email) => setForm({ ...form, email })} />
        <TextField label="Mật khẩu" type="password" required autoComplete="current-password" value={form.password} onChange={(password) => setForm({ ...form, password })} />
        <FormError message={error} />
        <Button type="submit" className="w-full" loading={submitting} loadingText="Đang đăng nhập…">
          Đăng nhập
        </Button>
      </form>
    </AuthCard>
  )
}
