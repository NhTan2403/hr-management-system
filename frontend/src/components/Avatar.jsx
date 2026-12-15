import { useEffect, useState } from 'react'
import { fileUrl, http } from '../config/api'

/**
 * Ảnh hồ sơ (/api/files/{id}, ảnh cũ /uploads/...) cần đăng nhập mới xem được, nên không gắn thẳng vào thẻ img:
 * tải bằng http (tự gắn token) rồi hiển thị qua blob URL. Mỗi ảnh chỉ tải một lần trong phiên.
 * Ảnh không tải được (ảnh cũ đã mất, lỗi mạng) thì null để hiện chữ cái đầu thay vì ảnh vỡ.
 */
const cache = new Map()

function isProtected(src) {
  return src.startsWith('/api/files/') || src.startsWith('/uploads/')
}

function loadImage(src) {
  if (!cache.has(src)) {
    cache.set(src, http.get(src, { responseType: 'blob' })
      .then((r) => URL.createObjectURL(r.data))
      .catch(() => {
        cache.delete(src) // lần sau (vd. sau khi đăng nhập lại) thử lại
        return null
      }))
  }
  return cache.get(src)
}

function useImage(src) {
  const [state, setState] = useState({ src: null, url: null, failed: false })
  useEffect(() => {
    if (!src || !isProtected(src)) return undefined
    let alive = true
    loadImage(src).then((url) => alive && setState({ src, url, failed: !url }))
    return () => { alive = false }
  }, [src])
  if (!src) return { url: null, failed: true }
  if (!isProtected(src)) return { url: fileUrl(src), failed: false }
  return state.src === src ? state : { url: null, failed: false }
}

/** Ảnh tròn; không có ảnh hoặc ảnh không tải được thì hiện chữ cái đầu của tên. */
export default function Avatar({ src, name = '', size = 'size-8', square = false }) {
  const shape = square ? 'rounded-md' : 'rounded-full'
  const { url, failed } = useImage(src)
  const [broken, setBroken] = useState(null)
  if (url && !failed && broken !== url) {
    return <img src={url} alt="" onError={() => setBroken(url)} className={`${size} ${shape} shrink-0 border border-slate-200 bg-white object-cover`} />
  }
  if (src && !failed && !url) {
    // Đang tải ảnh
    return <span aria-hidden="true" className={`${size} ${shape} inline-block shrink-0 animate-pulse bg-slate-200`} />
  }
  const initial = name.trim().split(/\s+/).pop()?.[0]?.toUpperCase() || '?'
  return (
    <span aria-hidden="true" className={`${size} ${shape} inline-flex shrink-0 items-center justify-center bg-brand-100 text-sm font-semibold text-brand-700`}>
      {initial}
    </span>
  )
}
