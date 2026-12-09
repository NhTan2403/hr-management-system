import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { EmptyState, ErrorMessage, Loading } from '../components/States'
import { errorMessage, http } from '../config/api'
import { CATEGORY_LABELS, Meta } from './AnnouncementParts'

const TABS = [['', 'Tất cả'], ['REGULATION', 'Nội quy'], ['POLICY', 'Chính sách'], ['NOTICE', 'Thông báo']]

export function UnreadBadge() {
  return <span className="inline-flex rounded-full bg-brand-600 px-2 py-0.5 text-xs font-medium whitespace-nowrap text-white">Chưa đọc</span>
}

/** Một bài trong danh sách: tiêu đề (liên kết), thông tin, đoạn đầu nội dung. */
export function AnnouncementItem({ a }) {
  return (
    <li>
      <Link to={`/announcements/${a.id}`} className="block rounded-lg border border-slate-200 bg-white p-4 shadow-sm transition-colors hover:border-brand-200 hover:bg-brand-50/40 focus-visible:outline-2 focus-visible:outline-brand-600">
        <span className="flex items-start justify-between gap-3">
          <span className={`font-medium ${a.read ? 'text-slate-800' : 'text-slate-950'}`}>{a.title}</span>
          {!a.read && <UnreadBadge />}
        </span>
        <span className="mt-1.5 block"><Meta a={a} /></span>
        <span className="mt-2 line-clamp-2 block text-sm text-slate-600">{a.content}</span>
      </Link>
    </li>
  )
}

/** Bảng tin nhân viên: nội quy, chính sách, thông báo đã công bố; bài ghim lên đầu. */
export default function MyAnnouncementsPage() {
  const [category, setCategory] = useState('')
  const [state, setState] = useState({ loading: true, items: [], error: '' })
  const load = useCallback(async () => {
    setState((s) => ({ ...s, loading: true, error: '' }))
    try {
      setState({ loading: false, items: (await http.get('/api/me/announcements', { params: { category: category || undefined } })).data, error: '' })
    } catch (e) {
      setState({ loading: false, items: [], error: errorMessage(e) })
    }
  }, [category])
  useEffect(() => { load() }, [load])
  const unread = state.items.filter((a) => !a.read).length

  return (
    <div className="space-y-4">
      <div>
        <h1 className="text-xl font-semibold">Bảng tin</h1>
        <p className="mt-0.5 text-sm text-slate-500">Nội quy lao động, chính sách và thông báo của công ty. Đọc xong nội quy, chính sách hãy bấm xác nhận.</p>
      </div>
      <div role="tablist" aria-label="Loại bài đăng" className="flex flex-wrap gap-1 border-b border-slate-200">
        {TABS.map(([key, label]) => (
          <button key={key} type="button" role="tab" aria-selected={category === key} onClick={() => setCategory(key)}
            className={`-mb-px border-b-2 px-3 py-2 text-sm font-medium focus-visible:outline-2 focus-visible:outline-brand-600 ${category === key ? 'border-brand-600 text-brand-700' : 'border-transparent text-slate-600 hover:text-slate-900'}`}>
            {label}
          </button>
        ))}
      </div>
      {state.loading && !state.items.length ? <Loading />
        : state.error ? <ErrorMessage message={state.error} onRetry={load} />
        : !state.items.length ? <EmptyState title={category ? `Chưa có ${CATEGORY_LABELS[category].toLowerCase()} nào` : 'Chưa có bài đăng nào'} />
        : (
          <>
            {unread > 0 && <p className="text-sm text-slate-600" role="status">Bạn còn <b>{unread}</b> bài chưa đọc.</p>}
            <ul className="space-y-3">{state.items.map((a) => <AnnouncementItem key={a.id} a={a} />)}</ul>
          </>
        )}
    </div>
  )
}
