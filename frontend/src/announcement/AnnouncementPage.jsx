import { useMemo, useState } from 'react'
import Avatar from '../components/Avatar'
import CrudPage from '../components/CrudPage'
import { SelectField, TextAreaField, TextField } from '../components/Fields'
import Modal from '../components/Modal'
import { ErrorMessage, Loading } from '../components/States'
import { useAuth } from '../auth/AuthContext'
import { errorMessage, http } from '../config/api'
import { formatDate, formatDateTime } from '../config/format'
import { CATEGORY_LABELS, Content, PinIcon, STATUS_LABELS, StatusBadge } from './AnnouncementParts'

/** Date -> "YYYY-MM-DDTHH:mm" theo giờ máy người dùng (ô datetime-local). */
function localIso(d) {
  const p = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}T${p(d.getHours())}:${p(d.getMinutes())}`
}

const EMPTY = { title: '', content: '', category: 'NOTICE', pinned: false, mode: 'now', scheduleAt: '', keepAt: null, effectiveDate: '' }

/** Ai đã đọc / chưa đọc: nút trong bảng, mở hộp thoại. */
function ReadsCell({ a }) {
  const { can } = useAuth()
  const [open, setOpen] = useState(false)
  const [state, setState] = useState({ loading: false, data: null, error: '' })
  if (a.status !== 'PUBLISHED') return <span className="text-slate-400">—</span>
  const pct = a.audience ? Math.round((a.readCount / a.audience) * 100) : 0
  const text = <span className="tabular-nums">{a.readCount}/{a.audience}<span className="ml-1 text-xs text-slate-500">({pct}%)</span></span>
  if (!can('GET', `/api/announcements/${a.id}/reads`)) return text

  async function show() {
    setOpen(true)
    setState({ loading: true, data: null, error: '' })
    try {
      setState({ loading: false, data: (await http.get(`/api/announcements/${a.id}/reads`)).data, error: '' })
    } catch (e) {
      setState({ loading: false, data: null, error: errorMessage(e) })
    }
  }

  const person = (p) => (
    <li key={p.id} className="flex items-center gap-2.5 py-1.5">
      <Avatar src={p.avatar} name={p.name} />
      <span className="min-w-0 flex-1">
        <span className="block truncate text-sm font-medium">{p.name}</span>
        <span className="block truncate text-xs text-slate-500">{[p.employeeCode, p.department].filter(Boolean).join(' · ')}</span>
      </span>
      {p.readAt && <span className="text-xs whitespace-nowrap text-slate-500">{formatDateTime(p.readAt)}</span>}
    </li>
  )

  return (
    <>
      <button type="button" onClick={show} className="rounded text-left text-brand-700 hover:underline focus-visible:outline-2 focus-visible:outline-brand-600">{text}</button>
      <Modal open={open} title={`Xác nhận đã đọc: ${a.title}`} onClose={() => setOpen(false)} size="max-w-2xl">
        {state.loading && <Loading />}
        {state.error && <ErrorMessage message={state.error} onRetry={show} />}
        {state.data && (
          <div className="grid gap-4 sm:grid-cols-2">
            <section>
              <h3 className="text-sm font-semibold">Đã đọc ({state.data.read.length})</h3>
              <ul className="mt-1 max-h-80 divide-y divide-slate-100 overflow-y-auto">{state.data.read.map(person)}</ul>
              {!state.data.read.length && <p className="mt-2 text-sm text-slate-500">Chưa ai xác nhận.</p>}
            </section>
            <section>
              <h3 className="text-sm font-semibold">Chưa đọc ({state.data.unread.length})</h3>
              <ul className="mt-1 max-h-80 divide-y divide-slate-100 overflow-y-auto">{state.data.unread.map(person)}</ul>
              {!state.data.unread.length && <p className="mt-2 text-sm text-slate-500">Mọi người đã đọc.</p>}
            </section>
          </div>
        )}
      </Modal>
    </>
  )
}

const COLUMNS = [
  {
    key: 'title', header: 'Tiêu đề', sortKey: 'title',
    render: (a) => (
      <span className="block min-w-60 space-y-1">
        <span className="flex items-start gap-1.5 font-medium text-slate-900">
          {a.pinned && <span className="mt-0.5 text-amber-600" title="Đã ghim"><PinIcon /><span className="sr-only">Đã ghim</span></span>}
          {a.title}
        </span>
        <span className="line-clamp-2 block text-xs text-slate-500">{a.content}</span>
      </span>
    ),
  },
  { key: 'category', header: 'Loại', className: 'whitespace-nowrap', render: (a) => CATEGORY_LABELS[a.category] },
  {
    key: 'status', header: 'Trạng thái', sortKey: 'publishedAt', className: 'whitespace-nowrap',
    render: (a) => <><StatusBadge status={a.status} />{a.publishedAt && <span className="mt-0.5 block text-xs text-slate-500">{formatDateTime(a.publishedAt)}</span>}</>,
  },
  { key: 'effectiveDate', header: 'Hiệu lực từ', className: 'whitespace-nowrap', render: (a) => a.effectiveDate ? formatDate(a.effectiveDate) : <span className="text-slate-400">—</span> },
  { key: 'reads', header: 'Đã đọc', className: 'whitespace-nowrap', render: (a) => <ReadsCell a={a} /> },
]

function AnnouncementForm({ values, set, errors, row }) {
  const [preview, setPreview] = useState(false)
  const needsDate = values.category !== 'NOTICE'
  const modes = [
    ...(row?.status === 'PUBLISHED' ? [{ value: 'keep', label: `Giữ nguyên (đã đăng ${formatDateTime(row.publishedAt)})` }] : []),
    { value: 'now', label: row?.status === 'PUBLISHED' ? 'Đăng lại với thời điểm bây giờ' : 'Đăng ngay' },
    { value: 'schedule', label: 'Hẹn giờ đăng' },
    { value: 'draft', label: row?.status === 'PUBLISHED' ? 'Gỡ xuống, chuyển về nháp' : 'Lưu nháp' },
  ]
  const contentChanged = row?.status === 'PUBLISHED' && row.category !== 'NOTICE' && (values.title.trim() !== row.title || values.content.trim() !== row.content)
  return (
    <div className="space-y-4">
      <TextField label="Tiêu đề" required maxLength={200} value={values.title} onChange={(v) => set('title', v)} error={errors.title} />
      <div className="grid gap-4 sm:grid-cols-2">
        <SelectField label="Loại" required value={values.category} options={Object.entries(CATEGORY_LABELS).map(([value, label]) => ({ value, label }))}
          onChange={(v) => set('category', v)} error={errors.category} />
        <TextField label="Có hiệu lực từ ngày" type="date" required={needsDate} value={values.effectiveDate} onChange={(v) => set('effectiveDate', v)}
          error={errors.effectiveDate} hint={needsDate ? 'Bắt buộc với nội quy, chính sách' : 'Không bắt buộc'} />
      </div>
      <div>
        <div className="mb-1 flex justify-end">
          <button type="button" onClick={() => setPreview((p) => !p)} className="text-xs font-medium text-brand-700 hover:underline">{preview ? 'Sửa nội dung' : 'Xem trước'}</button>
        </div>
        {preview
          ? <div className="max-h-80 overflow-y-auto rounded-md border border-slate-200 bg-slate-50 p-3"><Content text={values.content || 'Chưa có nội dung.'} /></div>
          : <TextAreaField label="Nội dung" required rows={10} maxLength={20000} value={values.content} onChange={(v) => set('content', v)} error={errors.content}
              hint="Văn bản thường; xuống dòng được giữ nguyên. Nội quy nên chia điều, khoản như văn bản gốc." />}
      </div>
      <div className="grid gap-4 sm:grid-cols-2">
        <SelectField label="Công bố" required value={values.mode} options={modes} onChange={(v) => set('mode', v)} error={errors.publishedAt} />
        {values.mode === 'schedule' && (
          <TextField label="Thời điểm đăng" type="datetime-local" required min={localIso(new Date())} value={values.scheduleAt} onChange={(v) => set('scheduleAt', v)} />
        )}
      </div>
      <label className="flex items-center gap-2 text-sm">
        <input type="checkbox" checked={values.pinned} onChange={(e) => set('pinned', e.target.checked)} className="size-4 rounded border-slate-300 text-brand-600 focus:ring-brand-500" />
        Ghim lên đầu trang chủ nhân viên
      </label>
      {contentChanged && (
        <p className="rounded-md bg-amber-50 px-3 py-2 text-xs text-amber-900">
          Bạn đang sửa tiêu đề / nội dung của {CATEGORY_LABELS[row.category].toLowerCase()} đã đăng: các xác nhận đã đọc cũ sẽ bị xóa để mọi người đọc lại bản mới.
        </p>
      )}
    </div>
  )
}

/** Nội quy, chính sách, thông báo: Phòng nhân sự soạn, đăng / hẹn giờ / gỡ, ghim; xem ai đã xác nhận đọc. */
export default function AnnouncementPage() {
  const [category, setCategory] = useState('')
  const [status, setStatus] = useState('')
  const params = useMemo(() => ({ category: category || undefined, status: status || undefined }), [category, status])
  const select = 'rounded-md border border-slate-300 px-2 py-2 text-sm outline-none focus:border-brand-500 focus:ring-2 focus:ring-brand-200'
  return (
    <CrudPage
      resource="/api/announcements"
      names={{ title: 'Nội quy & thông báo', singular: 'bài đăng' }}
      description="Nội quy lao động, chính sách và thông báo cho toàn bộ nhân viên. Nhân viên xem ở trang chủ và bấm xác nhận đã đọc; nội quy, chính sách phải có ngày hiệu lực."
      searchPlaceholder="Tìm theo tiêu đề, nội dung…"
      defaultSort="updatedAt,desc"
      columns={COLUMNS}
      emptyValues={EMPTY}
      toValues={(a) => ({
        title: a.title, content: a.content, category: a.category, pinned: a.pinned, effectiveDate: a.effectiveDate || '',
        mode: a.status === 'PUBLISHED' ? 'keep' : a.status === 'SCHEDULED' ? 'schedule' : 'draft',
        scheduleAt: a.status === 'SCHEDULED' ? a.publishedAt.slice(0, 16) : '', keepAt: a.publishedAt,
      })}
      toPayload={(v) => ({
        title: v.title, content: v.content, category: v.category, pinned: v.pinned,
        effectiveDate: v.effectiveDate || null,
        // "Đăng ngay": lùi 1 phút để giờ máy người dùng nhanh hơn máy chủ một chút vẫn là đã đăng, không thành hẹn giờ.
        publishedAt: v.mode === 'keep' ? v.keepAt : v.mode === 'now' ? localIso(new Date(Date.now() - 60000)) : v.mode === 'schedule' ? v.scheduleAt || null : null,
      })}
      Form={AnnouncementForm}
      rowLabel={(a) => a.title}
      modalSize="max-w-3xl"
      params={params}
      toolbar={
        <>
          <label className="sr-only" htmlFor="ann-category">Loại</label>
          <select id="ann-category" value={category} onChange={(e) => setCategory(e.target.value)} className={select}>
            <option value="">Mọi loại</option>
            {Object.entries(CATEGORY_LABELS).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
          </select>
          <label className="sr-only" htmlFor="ann-status">Trạng thái</label>
          <select id="ann-status" value={status} onChange={(e) => setStatus(e.target.value)} className={select}>
            <option value="">Mọi trạng thái</option>
            {Object.entries(STATUS_LABELS).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
          </select>
        </>
      }
    />
  )
}
