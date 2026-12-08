import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import { EmptyState, ErrorMessage, Loading } from '../components/States'
import { errorMessage, http } from '../config/api'

const STATS = [
  { key: 'totalEmployees', label: 'Nhân sự đang làm', to: '/admin/employees', needs: '/api/users' },
  { key: 'totalDepartments', label: 'Phòng ban', to: '/admin/org', needs: '/api/departments' },
  { key: 'totalPositions', label: 'Vị trí công việc', to: '/admin/positions', needs: '/api/positions' },
  { key: 'pendingLeaves', label: 'Đơn nghỉ chờ duyệt', to: '/admin/leaves', needs: '/api/leaves' },
  { key: 'totalCompanies', label: 'Công ty', to: '/admin/companies', needs: '/api/companies' },
  { key: 'totalRoles', label: 'Vai trò', to: '/admin/roles', needs: '/api/roles' },
  { key: 'totalPermissions', label: 'Quyền', to: '/admin/permissions', needs: '/api/permissions' },
]

function StatCard({ label, value, to }) {
  const content = (
    <>
      <p className="text-sm text-slate-500">{label}</p>
      <p className="mt-1 text-3xl font-semibold tabular-nums">{value.toLocaleString('vi-VN')}</p>
    </>
  )
  const box = 'block rounded-lg border border-slate-200 bg-white p-4 shadow-sm'
  return to ? (
    <Link to={to} className={`${box} transition-colors hover:border-brand-200 hover:bg-brand-50 focus-visible:outline-2 focus-visible:outline-brand-600`}>
      {content}
    </Link>
  ) : (
    <div className={box}>{content}</div>
  )
}

export default function DashboardPage() {
  const { user, can } = useAuth()
  const allowed = can('GET', '/api/dashboard')
  const [data, setData] = useState(null)
  const [error, setError] = useState('')

  const load = useCallback(async () => {
    setError('')
    try {
      setData((await http.get('/api/dashboard')).data)
    } catch (e) {
      setError(errorMessage(e))
    }
  }, [])

  useEffect(() => {
    if (allowed) load()
  }, [allowed, load])

  const max = Math.max(1, ...(data?.employeesByDepartment || []).map((d) => d.total))

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-xl font-semibold">Xin chào, {user.name}</h1>
        <p className="mt-0.5 text-sm text-slate-500">Trang quản trị Hệ Thống Quản Lý Nhân Sự.</p>
      </div>

      {!allowed ? (
        <div className="rounded-lg border border-slate-200 bg-white shadow-sm">
          <EmptyState title="Tài khoản của bạn chưa được cấp quyền xem số liệu tổng quan" description="Hãy liên hệ quản trị viên nếu bạn cần quyền này." />
        </div>
      ) : error ? (
        <ErrorMessage message={error} onRetry={load} />
      ) : !data ? (
        <Loading />
      ) : (
        <>
          <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-6">
            {STATS.map((stat) => (
              <StatCard key={stat.key} label={stat.label} value={data[stat.key]} to={can('GET', stat.needs) ? stat.to : undefined} />
            ))}
          </div>

          <section className="rounded-lg border border-slate-200 bg-white p-5 shadow-sm">
            <h2 className="font-semibold">Nhân viên theo phòng ban</h2>
            {data.employeesByDepartment.length === 0 ? (
              <EmptyState title="Chưa có nhân viên nào" description="Số liệu sẽ xuất hiện khi có hồ sơ nhân viên." />
            ) : (
              <ul className="mt-4 space-y-3">
                {data.employeesByDepartment.map((department) => (
                  <li key={department.name}>
                    <div className="flex justify-between gap-3 text-sm">
                      <span className="truncate">{department.name}</span>
                      <span className="font-medium tabular-nums">{department.total}</span>
                    </div>
                    <div className="mt-1 h-2 rounded-full bg-slate-100" aria-hidden="true">
                      <div className="h-2 rounded-full bg-brand-500" style={{ width: `${(department.total / max) * 100}%` }} />
                    </div>
                  </li>
                ))}
              </ul>
            )}
          </section>
        </>
      )}
    </div>
  )
}
