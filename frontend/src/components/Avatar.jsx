import { fileUrl } from '../config/api'

/** Ảnh tròn; không có ảnh thì hiện chữ cái đầu của tên. */
export default function Avatar({ src, name = '', size = 'size-8', square = false }) {
  const shape = square ? 'rounded-md' : 'rounded-full'
  if (src) {
    return <img src={fileUrl(src)} alt="" className={`${size} ${shape} shrink-0 border border-slate-200 bg-white object-cover`} />
  }
  const initial = name.trim().split(/\s+/).pop()?.[0]?.toUpperCase() || '?'
  return (
    <span aria-hidden="true" className={`${size} ${shape} inline-flex shrink-0 items-center justify-center bg-brand-100 text-sm font-semibold text-brand-700`}>
      {initial}
    </span>
  )
}
