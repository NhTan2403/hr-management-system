import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import { ErrorMessage, Loading } from '../components/States'
import { errorMessage, http } from '../config/api'

const CARDS = [
  { key: 'pending', label: 'Đơn chờ duyệt' },
  { key: 'approved', label: 'Đơn đã duyệt' },
  { key: 'rejected', label: 'Đơn bị từ chối' },
]

/** Trang chủ giao diện nhân viên: lời chào, tình trạng đơn nghỉ, lối tắt. */
export default function UserHomePage() {
  const { user, can } = useAuth()
  const [summary, setSummary] = useState(null)
  const [error, setError] = useState('')

  const load = useCallback(async () => {
    setError('')
    try {
      setSummary((await http.get('/api/me/leaves/summary')).data)
    } catch (e) {
      setError(errorMessage(e))
    }
  }, [])

  useEffect(() => {
    load()
  }, [load])

  const shortcuts = [
    { to: '/leaves', title: 'Xin nghỉ phép', text: 'Tạo đơn và xem kết quả duyệt' },
    can('GET', '/api/directory') && { to: '/directory', title: 'Danh bạ nhân viên', text: 'Tìm email, số điện thoại đồng nghiệp' },
    { to: '/profile', title: 'Hồ sơ của tôi', text: 'Thông tin cá nhân, công việc, ngân hàng, gia đình' },
  ].filter(Boolean)

  return (
    <div className="space-y-6">
      <section className="rounded-lg bg-white p-5 shadow-sm ring-1 ring-slate-200">
        <h1 className="text-xl font-semibold">Xin chào, {user.name}</h1>
        <p className="mt-1 text-sm text-slate-600">
          {user.company ? <>Bạn thuộc <span className="font-medium">{user.company.name}</span>.</> : 'Tài khoản chưa được gắn với công ty nào.'}
        </p>
      </section>

      <section aria-labelledby="leave-summary">
        <div className="mb-2 flex items-center justify-between">
          <h2 id="leave-summary" className="font-semibold">Đơn nghỉ phép của bạn</h2>
          <Link to="/leaves" className="text-sm font-medium text-brand-700 underline">Xem tất cả</Link>
        </div>
        {error ? (
          <ErrorMessage message={error} onRetry={load} />
        ) : !summary ? (
          <Loading />
        ) : (
          <div className="grid grid-cols-3 gap-3">
            {CARDS.map((card) => (
              <div key={card.key} className="rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
                <p className="text-sm text-slate-500">{card.label}</p>
                <p className="mt-1 text-3xl font-semibold tabular-nums">{summary[card.key]}</p>
              </div>
            ))}
          </div>
        )}
      </section>

      <section aria-labelledby="shortcuts">
        <h2 id="shortcuts" className="mb-2 font-semibold">Lối tắt</h2>
        <div className="grid gap-3 sm:grid-cols-3">
          {shortcuts.map((s) => (
            <Link key={s.to} to={s.to} className="rounded-lg border border-slate-200 bg-white p-4 shadow-sm transition-colors hover:border-brand-200 hover:bg-brand-50 focus-visible:outline-2 focus-visible:outline-brand-600">
              <p className="font-medium">{s.title}</p>
              <p className="mt-0.5 text-sm text-slate-500">{s.text}</p>
            </Link>
          ))}
        </div>
      </section>
    </div>
  )
}
