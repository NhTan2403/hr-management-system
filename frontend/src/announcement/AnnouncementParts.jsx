import { formatDate, formatDateTime } from '../config/format'

export const CATEGORY_LABELS = { REGULATION: 'Nội quy', POLICY: 'Chính sách', NOTICE: 'Thông báo' }
export const STATUS_LABELS = { DRAFT: 'Nháp', SCHEDULED: 'Hẹn giờ', PUBLISHED: 'Đã đăng' }

const CATEGORY_STYLES = {
  REGULATION: 'bg-indigo-50 text-indigo-700 ring-indigo-200',
  POLICY: 'bg-sky-50 text-sky-700 ring-sky-200',
  NOTICE: 'bg-slate-100 text-slate-700 ring-slate-200',
}
const STATUS_STYLES = {
  DRAFT: 'bg-slate-100 text-slate-600 ring-slate-200',
  SCHEDULED: 'bg-amber-50 text-amber-800 ring-amber-200',
  PUBLISHED: 'bg-emerald-50 text-emerald-700 ring-emerald-200',
}
const badge = 'inline-flex rounded-full px-2 py-0.5 text-xs font-medium whitespace-nowrap ring-1 ring-inset'

export function CategoryBadge({ category }) {
  return <span className={`${badge} ${CATEGORY_STYLES[category]}`}>{CATEGORY_LABELS[category]}</span>
}

export function StatusBadge({ status }) {
  return <span className={`${badge} ${STATUS_STYLES[status]}`}>{STATUS_LABELS[status]}</span>
}

export function PinIcon({ className = 'size-4' }) {
  return (
    <svg viewBox="0 0 20 20" fill="currentColor" className={className} aria-hidden="true">
      <path d="M12.6 2.3a1 1 0 0 1 1.4 0l3.7 3.7a1 1 0 0 1 0 1.4l-1.6 1.6a1 1 0 0 1-.9.3l-1.4-.3-2.6 2.6.4 2.7a1 1 0 0 1-.3.9l-.9.9a1 1 0 0 1-1.4 0L6.2 13l-3.5 3.5a.7.7 0 0 1-1-1L5.2 12 2.4 9.2a1 1 0 0 1 0-1.4l.9-.9a1 1 0 0 1 .9-.3l2.7.4 2.6-2.6-.3-1.4a1 1 0 0 1 .3-.9l1.6-1.6Z" />
    </svg>
  )
}

/** Dòng thông tin dưới tiêu đề: loại, ngày đăng, ngày hiệu lực. */
export function Meta({ a }) {
  return (
    <p className="flex flex-wrap items-center gap-x-3 gap-y-1 text-xs text-slate-500">
      <CategoryBadge category={a.category} />
      {a.pinned && <span className="inline-flex items-center gap-1 text-amber-700"><PinIcon className="size-3.5" />Đã ghim</span>}
      {a.publishedAt && <span>Đăng {formatDateTime(a.publishedAt)}</span>}
      {a.effectiveDate && <span>Hiệu lực từ {formatDate(a.effectiveDate)}</span>}
    </p>
  )
}

/** Nội dung dạng văn bản thường, giữ xuống dòng. */
export function Content({ text, className = '' }) {
  return <div className={`text-sm leading-relaxed whitespace-pre-line text-slate-800 ${className}`}>{text}</div>
}
