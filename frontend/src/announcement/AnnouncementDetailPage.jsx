import { useCallback, useEffect, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import Button from '../components/Button'
import { ErrorMessage, Loading } from '../components/States'
import { useToast } from '../components/Toast'
import { errorMessage, http } from '../config/api'
import { CATEGORY_LABELS, Content, Meta } from './AnnouncementParts'

/**
 * Đọc một bài. Thông báo: mở là tính đã đọc. Nội quy, chính sách: người lao động bấm "Tôi đã đọc và hiểu" để xác nhận.
 */
export default function AnnouncementDetailPage() {
  const { id } = useParams()
  const toast = useToast()
  const [state, setState] = useState({ loading: true, a: null, error: '' })
  const [saving, setSaving] = useState(false)

  const load = useCallback(async () => {
    setState({ loading: true, a: null, error: '' })
    try {
      const { data } = await http.get(`/api/me/announcements/${id}`)
      if (data.category === 'NOTICE' && !data.read) {
        await http.post(`/api/me/announcements/${id}/read`).catch(() => {})
        data.read = true
      }
      setState({ loading: false, a: data, error: '' })
    } catch (e) {
      setState({ loading: false, a: null, error: errorMessage(e) })
    }
  }, [id])
  useEffect(() => { load() }, [load])

  async function confirm() {
    setSaving(true)
    try {
      await http.post(`/api/me/announcements/${id}/read`)
      setState((s) => ({ ...s, a: { ...s.a, read: true } }))
      toast('Đã ghi nhận bạn đã đọc.')
    } catch (e) {
      toast(`Không ghi nhận được: ${errorMessage(e)}`)
    } finally {
      setSaving(false)
    }
  }

  const back = <Link to="/announcements" className="text-sm font-medium text-brand-700 hover:underline">← Bảng tin</Link>
  if (state.loading) return <Loading />
  if (state.error) return <div className="space-y-3">{back}<ErrorMessage message={state.error} onRetry={load} /></div>
  const a = state.a
  return (
    <div className="space-y-4">
      {back}
      <article className="rounded-lg border border-slate-200 bg-white p-5 shadow-sm sm:p-6">
        <h1 className="text-xl font-semibold text-pretty">{a.title}</h1>
        <div className="mt-2"><Meta a={a} /></div>
        <Content text={a.content} className="mt-5 max-w-prose" />
        {a.category !== 'NOTICE' && (
          <div className="mt-6 flex flex-wrap items-center gap-3 border-t border-slate-200 pt-4">
            {a.read
              ? <p className="text-sm text-emerald-700" role="status">✓ Bạn đã xác nhận đọc {CATEGORY_LABELS[a.category].toLowerCase()} này.</p>
              : <>
                  <Button onClick={confirm} loading={saving} loadingText="Đang ghi nhận…">Tôi đã đọc và hiểu</Button>
                  <p className="text-xs text-slate-500">Phòng nhân sự dùng xác nhận này để biết {CATEGORY_LABELS[a.category].toLowerCase()} đã tới mọi người.</p>
                </>}
          </div>
        )}
      </article>
    </div>
  )
}
