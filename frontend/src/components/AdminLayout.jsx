import { useState } from 'react'
import { Link, NavLink, Outlet } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import Avatar from './Avatar'
import Button from './Button'

// Mỗi mục menu chỉ hiện khi người dùng có quyền xem danh sách tương ứng.
const NAV = [
  { to: '/admin', label: 'Tổng quan', end: true },
  { to: '/admin/employees', label: 'Nhân viên', needs: '/api/employees' },
  { to: '/admin/leaves', label: 'Duyệt nghỉ phép', needs: '/api/leaves' },
  { to: '/admin/companies', label: 'Công ty', needs: '/api/companies' },
  { to: '/admin/users', label: 'Người dùng', needs: '/api/users' },
  { to: '/admin/roles', label: 'Vai trò', needs: '/api/roles' },
  { to: '/admin/permissions', label: 'Quyền', needs: '/api/permissions' },
]

/** Giao diện quản trị: menu dọc bên trái, dành cho SUPER_ADMIN / HR. */
export default function AdminLayout() {
  const { user, can, logout } = useAuth()
  const [menuOpen, setMenuOpen] = useState(false)
  // Chọn một mục thì đóng menu trên điện thoại
  const closeMenu = () => setMenuOpen(false)

  const items = NAV.filter((item) => !item.needs || can('GET', item.needs))

  return (
    <div className="min-h-dvh lg:pl-60">
      <a href="#main" className="sr-only focus:not-sr-only focus:fixed focus:top-2 focus:left-2 focus:z-50 focus:rounded-md focus:bg-white focus:px-3 focus:py-2 focus:shadow">
        Bỏ qua menu
      </a>

      <aside
        id="sidebar"
        className={`fixed inset-y-0 left-0 z-40 flex w-60 flex-col border-r border-slate-200 bg-white transition-transform lg:translate-x-0 ${menuOpen ? 'translate-x-0' : '-translate-x-full max-lg:invisible'}`}
      >
        <Link to="/admin" onClick={closeMenu} className="flex h-14 items-center gap-2 border-b border-slate-200 px-4 font-semibold">
          <span aria-hidden="true" className="inline-flex size-7 items-center justify-center rounded-md bg-slate-900 text-sm text-white">
            NS
          </span>
          <span className="leading-tight">
            Quản Lý Nhân Sự
            <span className="block text-xs font-normal text-slate-500">Trang quản trị</span>
          </span>
        </Link>
        <nav aria-label="Menu chính" className="flex-1 space-y-1 overflow-y-auto p-3">
          {items.map((item) => (
            <NavLink
              key={item.to}
              to={item.to}
              end={item.end}
              onClick={closeMenu}
              className={({ isActive }) =>
                `block rounded-md px-3 py-2 text-sm font-medium focus-visible:outline-2 focus-visible:outline-brand-600 ${isActive ? 'bg-brand-50 text-brand-700' : 'text-slate-600 hover:bg-slate-100'}`
              }
            >
              {item.label}
            </NavLink>
          ))}
        </nav>
        <div className="border-t border-slate-200 p-3">
          <Link to="/" className="block rounded-md px-3 py-2 text-sm font-medium text-slate-600 hover:bg-slate-100 focus-visible:outline-2 focus-visible:outline-brand-600">
            ← Sang trang nhân viên
          </Link>
          <p className="px-3 pt-2 text-xs text-slate-400">Phiên bản 2.1.0</p>
        </div>
      </aside>
      {menuOpen && <div className="fixed inset-0 z-30 bg-slate-900/40 lg:hidden" onClick={closeMenu} aria-hidden="true" />}

      <header className="sticky top-0 z-20 flex h-14 items-center justify-between gap-3 border-b border-slate-200 bg-white px-4">
        <Button variant="ghost" size="sm" className="lg:hidden" aria-controls="sidebar" aria-expanded={menuOpen} onClick={() => setMenuOpen((open) => !open)}>
          ☰ <span className="sr-only sm:not-sr-only">Menu</span>
        </Button>
        <div className="ml-auto flex items-center gap-2">
          <Link to="/admin/profile" className="flex items-center gap-2 rounded-md px-2 py-1 text-sm hover:bg-slate-100 focus-visible:outline-2 focus-visible:outline-brand-600">
            <Avatar src={user.avatar} name={user.name} />
            <span className="hidden max-w-40 truncate font-medium sm:inline">{user.name}</span>
            <span className="sr-only">— Hồ sơ cá nhân</span>
          </Link>
          <Button variant="secondary" size="sm" onClick={logout}>
            Đăng xuất
          </Button>
        </div>
      </header>

      <main id="main" className="mx-auto max-w-6xl px-4 py-6">
        <Outlet />
      </main>
    </div>
  )
}
