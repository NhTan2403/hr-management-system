import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import { ErrorMessage, Loading } from '../components/States'
import { errorMessage, http } from '../config/api'
import { formatDays, formatTime } from '../config/format'
import { AnnouncementItem } from '../announcement/MyAnnouncementsPage'

const CARDS = [
  { key: 'pending', label: 'Đơn chờ duyệt' },
  { key: 'approved', label: 'Đơn đã duyệt' },
  { key: 'rejected', label: 'Đơn bị từ chối' },
]

/** Trang chủ giao diện nhân viên: lời chào, chấm công hôm nay, phép còn lại, tình trạng đơn nghỉ, lối tắt. */
export default function UserHomePage() {
  const { user, can } = useAuth()
  const [summary, setSummary] = useState(null)
  const [error, setError] = useState('')
  const [today, setToday] = useState(null)
  const [balance, setBalance] = useState(null)
  const [news, setNews] = useState(null)

  const load = useCallback(async () => {
    setError('')
    try {
      setSummary((await http.get('/api/me/leaves/summary')).data)
    } catch (e) {
      setError(errorMessage(e))
    }
    // Thẻ phụ: lỗi thì chỉ ẩn, không chặn trang chủ
    http.get('/api/me/attendance').then((r) => setToday(r.data.today)).catch(() => setToday(null))
    http.get('/api/me/leave-balance').then((r) => setBalance(r.data)).catch(() => setBalance(null))
    http.get('/api/me/announcements').then((r) => setNews(r.data)).catch(() => setNews(null))
  }, [])

  useEffect(() => {
    load()
  }, [load])

  const r = today?.record
  const todayText = !today ? null
    : !today.workingDay ? today.offReason
    : !r?.checkIn ? 'Bạn chưa vào ca hôm nay.'
    : !r.checkOut ? `Đã vào ca lúc ${formatTime(r.checkIn)}${r.lateMinutes ? ` (trễ ${r.lateMinutes} phút)` : ''}. Nhớ bấm Ra ca khi về.`
    : `Đã chấm công: ${formatTime(r.checkIn)} – ${formatTime(r.checkOut)}.`

  const shortcuts = [
    { to: '/attendance', title: 'Chấm công', text: 'Vào ca, ra ca và xem bảng công tháng' },
    { to: '/leaves', title: 'Xin nghỉ phép', text: 'Tạo đơn, xem phép còn lại và lịch nghỉ của phòng' },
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
        {(todayText || balance?.eligible) && (
          <div className="mt-4 grid gap-3 sm:grid-cols-2">
            {todayText && (
              <Link to="/attendance" className="rounded-md bg-slate-50 px-4 py-3 hover:bg-brand-50 focus-visible:outline-2 focus-visible:outline-brand-600">
                <span className="block text-xs font-medium text-slate-500">Chấm công hôm nay</span>
                <span className="mt-0.5 block text-sm">{todayText}</span>
              </Link>
            )}
            {balance?.eligible && (
              <Link to="/leaves" className="rounded-md bg-slate-50 px-4 py-3 hover:bg-brand-50 focus-visible:outline-2 focus-visible:outline-brand-600">
                <span className="block text-xs font-medium text-slate-500">Phép năm {balance.year}</span>
                <span className="mt-0.5 block text-sm">Còn <b>{formatDays(balance.availableDays)}</b> ngày có thể xin (đã nghỉ {formatDays(balance.usedDays)} / {formatDays(balance.entitledDays)} ngày).</span>
              </Link>
            )}
          </div>
        )}
      </section>

      {news?.length > 0 && (
        <section aria-labelledby="news">
          <div className="mb-2 flex items-center justify-between gap-3">
            <h2 id="news" className="font-semibold">
              Bảng tin
              {news.some((a) => !a.read) && <span className="ml-2 text-sm font-normal text-slate-500">{news.filter((a) => !a.read).length} bài chưa đọc</span>}
            </h2>
            <Link to="/announcements" className="text-sm font-medium text-brand-700 underline">Xem tất cả</Link>
          </div>
          {/* Bài ghim luôn hiện; thêm bài mới nhất cho đủ 3 */}
          <ul className="space-y-3">
            {[...news.filter((a) => a.pinned), ...news.filter((a) => !a.pinned).slice(0, Math.max(0, 3 - news.filter((a) => a.pinned).length))]
              .map((a) => <AnnouncementItem key={a.id} a={a} />)}
          </ul>
        </section>
      )}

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
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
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
