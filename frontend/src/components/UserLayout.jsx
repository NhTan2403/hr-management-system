import { Link, NavLink, Outlet } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import Avatar from './Avatar'
import Button from './Button'

const NAV = [
  { to: '/', label: 'Trang chủ', end: true },
  { to: '/announcements', label: 'Bảng tin' },
  { to: '/profile', label: 'Của tôi' },
  { to: '/attendance', label: 'Chấm công' },
  { to: '/leaves', label: 'Nghỉ phép' },
  { to: '/payslips', label: 'Phiếu lương' },
  { to: '/directory', label: 'Danh bạ', needs: '/api/directory' },
  { to: '/org', label: 'Sơ đồ tổ chức', needs: '/api/departments' },
]

/** Giao diện nhân viên: thanh menu ngang phía trên, nội dung gọn ở giữa. */
export default function UserLayout() {
  const { user, can, isAdmin, logout } = useAuth()
  const items = NAV.filter((item) => !item.needs || can('GET', item.needs))

  return (
    <div className="min-h-dvh">
      <a href="#main" className="sr-only focus:not-sr-only focus:fixed focus:top-2 focus:left-2 focus:z-50 focus:rounded-md focus:bg-white focus:px-3 focus:py-2 focus:shadow">
        Bỏ qua menu
      </a>
      <header className="sticky top-0 z-20 bg-brand-700 text-white shadow">
        <div className="mx-auto flex max-w-5xl flex-wrap items-center gap-x-4 gap-y-1 px-4 py-2">
          <Link to="/" className="flex items-center gap-2 py-1 font-semibold focus-visible:outline-2 focus-visible:outline-white">
            <span aria-hidden="true" className="inline-flex size-7 items-center justify-center rounded-md bg-white text-sm text-brand-700">
              NS
            </span>
            <span className="hidden sm:inline">Cổng nhân viên</span>
          </Link>

          <nav aria-label="Menu chính" className="order-last -mx-1 flex w-full gap-1 overflow-x-auto sm:order-none sm:mx-0 sm:w-auto">
            {items.map((item) => (
              <NavLink
                key={item.to}
                to={item.to}
                end={item.end}
                className={({ isActive }) =>
                  `shrink-0 rounded-md px-3 py-1.5 text-sm font-medium focus-visible:outline-2 focus-visible:outline-white ${isActive ? 'bg-white text-brand-700' : 'text-brand-50 hover:bg-white/15'}`
                }
              >
                {item.label}
              </NavLink>
            ))}
          </nav>

          <div className="ml-auto flex items-center gap-2">
            {isAdmin && (
              <Link to="/admin" className="rounded-md px-2.5 py-1.5 text-sm font-medium text-brand-50 hover:bg-white/15 focus-visible:outline-2 focus-visible:outline-white">
                Trang quản trị →
              </Link>
            )}
            <span className="flex items-center gap-2">
              <Avatar src={user.avatar} name={user.name} />
              <span className="hidden max-w-40 truncate text-sm font-medium md:inline">{user.name}</span>
            </span>
            <Button variant="secondary" size="sm" onClick={logout}>
              Đăng xuất
            </Button>
          </div>

        </div>
      </header>

      <main id="main" className="mx-auto max-w-5xl px-4 py-6">
        <Outlet />
      </main>
      <footer className="mx-auto max-w-5xl px-4 pb-6 text-xs text-slate-400">Hệ Thống Quản Lý Nhân Sự · Phiên bản 2.10.0</footer>
    </div>
  )
}
