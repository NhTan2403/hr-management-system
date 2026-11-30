import { Link, Navigate, Outlet, useLocation } from 'react-router-dom'
import { Loading, FullPageMessage } from '../components/States'
import { useAuth } from './AuthContext'

export const FIRST_PASSWORD_PATH = '/doi-mat-khau'

/**
 * Chưa đăng nhập thì chuyển về /login và nhớ trang định vào để quay lại sau.
 * Tài khoản còn dùng mật khẩu tạm (quản trị viên vừa tạo) thì phải đổi mật khẩu trước khi vào trang khác.
 */
export function RequireAuth() {
  const { loading, user } = useAuth()
  const location = useLocation()
  if (loading) return <Loading text="Đang kiểm tra phiên đăng nhập…" />
  if (!user) return <Navigate to="/login" replace state={{ from: location.pathname + location.search }} />
  if (user.mustChangePassword && location.pathname !== FIRST_PASSWORD_PATH) {
    return <Navigate to={FIRST_PASSWORD_PATH} replace />
  }
  return <Outlet />
}

/** Trang đăng nhập: đã đăng nhập rồi thì vào thẳng bên trong. */
export function GuestOnly() {
  const { loading, user, isAdmin } = useAuth()
  const location = useLocation()
  if (loading) return <Loading text="Đang kiểm tra phiên đăng nhập…" />
  // Đăng nhập xong: quản trị viên vào trang quản trị, nhân viên vào trang nhân viên
  if (user) return <Navigate to={location.state?.from || (isAdmin ? '/admin' : '/')} replace />
  return <Outlet />
}

/** Trang chủ của khu vực đang đứng: /admin hoặc /. */
export function useHome() {
  return useLocation().pathname.startsWith('/admin') ? '/admin' : '/'
}

/** Giao diện quản trị chỉ dành cho người có quyền quản lý. */
export function RequireAdmin() {
  const { isAdmin } = useAuth()
  if (isAdmin) return <Outlet />
  return (
    <FullPageMessage
      code="403"
      title="Bạn không có quyền vào trang quản trị"
      description="Trang quản trị dành cho quản trị viên và phòng nhân sự."
      action={<Link to="/" className="text-sm font-medium text-brand-700 underline">Về trang nhân viên</Link>}
    />
  )
}

/** Đã đăng nhập nhưng không có quyền xem danh sách này. */
export function RequirePermission({ path, children }) {
  const { can } = useAuth()
  const home = useHome()
  if (can('GET', path)) return children
  return (
    <FullPageMessage
      code="403"
      title="Bạn không có quyền xem trang này"
      description="Hãy liên hệ quản trị viên nếu bạn cần được cấp quyền."
      action={<Link to={home} className="text-sm font-medium text-brand-700 underline">Về trang chủ</Link>}
    />
  )
}
