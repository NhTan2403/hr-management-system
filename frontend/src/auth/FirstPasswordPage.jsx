import { Navigate, useNavigate } from 'react-router-dom'
import { useAuth } from './AuthContext'
import { PasswordForm } from './ProfilePage'

/** Lần đăng nhập đầu: tài khoản do quản trị viên tạo phải đổi mật khẩu tạm trước khi dùng hệ thống. */
export default function FirstPasswordPage() {
  const { user, isAdmin, reloadUser, logout } = useAuth()
  const navigate = useNavigate()
  const home = isAdmin ? '/admin' : '/'

  // Đã đổi rồi (hoặc không bị bắt đổi) thì không cần ở trang này
  if (!user.mustChangePassword) return <Navigate to={home} replace />

  async function handleChanged() {
    await reloadUser()
    navigate(home, { replace: true })
  }

  return (
    <div className="flex min-h-dvh items-center justify-center px-4 py-10">
      <div className="w-full max-w-lg space-y-4">
        <div className="text-center">
          <h1 className="text-xl font-semibold">Đổi mật khẩu lần đầu</h1>
          <p className="mt-1 text-sm text-slate-500">
            Xin chào {user.name}. Tài khoản của bạn đang dùng mật khẩu tạm do quản trị viên cấp. Hãy đặt mật khẩu mới để tiếp tục.
          </p>
        </div>
        <PasswordForm title="Đặt mật khẩu mới" onChanged={handleChanged} />
        <p className="text-center text-sm text-slate-600">
          <button type="button" onClick={logout} className="font-medium text-brand-700 underline">
            Đăng xuất
          </button>
        </p>
      </div>
    </div>
  )
}
