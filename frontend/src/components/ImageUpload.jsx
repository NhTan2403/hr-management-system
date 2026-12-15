import { useId, useState } from 'react'
import { errorMessage, uploadImage } from '../config/api'
import Avatar from './Avatar'
import Button from './Button'

/** Ảnh gốc tối đa 15 MB; trước khi tải lên được thu nhỏ còn cạnh dài tối đa 512 px (thường dưới 300 KB). */
const MAX_INPUT = 15 * 1024 * 1024
const MAX_SIDE = 512
const MAX_OUTPUT = 1024 * 1024

/**
 * Thu nhỏ ảnh bằng canvas. PNG giữ PNG (logo có nền trong suốt), còn lại lưu JPEG chất lượng 0,85.
 * Ảnh động GIF chỉ giữ khung đầu. Trả về File mới để tải lên.
 */
async function shrink(file) {
  const bitmap = await createImageBitmap(file)
  const scale = Math.min(1, MAX_SIDE / Math.max(bitmap.width, bitmap.height))
  const canvas = document.createElement('canvas')
  canvas.width = Math.max(1, Math.round(bitmap.width * scale))
  canvas.height = Math.max(1, Math.round(bitmap.height * scale))
  const ctx = canvas.getContext('2d')
  const png = file.type === 'image/png'
  if (!png) {
    ctx.fillStyle = '#fff'
    ctx.fillRect(0, 0, canvas.width, canvas.height)
  }
  ctx.drawImage(bitmap, 0, 0, canvas.width, canvas.height)
  bitmap.close?.()
  const toBlob = (type, quality) => new Promise((resolve) => canvas.toBlob(resolve, type, quality))
  let blob = await toBlob(png ? 'image/png' : 'image/jpeg', 0.85)
  if (png && blob && blob.size > MAX_OUTPUT) blob = await toBlob('image/jpeg', 0.85)
  if (!blob) throw new Error('Không đọc được ảnh')
  const ext = blob.type === 'image/png' ? 'png' : 'jpg'
  const base = (file.name.replace(/\.[^.]+$/, '') || 'anh').slice(0, 60)
  return new File([blob], `${base}.${ext}`, { type: blob.type })
}

/** Chọn ảnh -> tải lên ngay -> trả đường dẫn ảnh cho form qua onChange. folder: 'avatars' | 'logos' */
export default function ImageUpload({ label, value, onChange, folder, name, square = false }) {
  const id = useId()
  const [uploading, setUploading] = useState(false)
  const [error, setError] = useState('')

  async function handleFile(event) {
    const file = event.target.files[0]
    event.target.value = ''
    if (!file) return
    if (file.size > MAX_INPUT) {
      setError('Ảnh vượt quá 15 MB. Hãy chọn ảnh nhỏ hơn.')
      return
    }
    setUploading(true)
    setError('')
    try {
      let small
      try {
        small = await shrink(file)
      } catch {
        throw new Error('Không đọc được ảnh này. Hãy chọn ảnh jpg, png, gif hoặc webp khác.')
      }
      const stored = await uploadImage(small, folder)
      onChange(stored.fileUrl)
    } catch (e) {
      setError(e.response ? errorMessage(e) : e.message)
    } finally {
      setUploading(false)
    }
  }

  return (
    <div>
      <span className="mb-1 block text-sm font-medium text-slate-700">{label}</span>
      <div className="flex items-center gap-3">
        <Avatar src={value} name={name} size="size-14" square={square} />
        <label
          htmlFor={id}
          className="cursor-pointer rounded-md border border-slate-300 bg-white px-2.5 py-1.5 text-sm font-medium text-slate-700 hover:bg-slate-100 has-focus-visible:outline-2 has-focus-visible:outline-offset-2 has-focus-visible:outline-slate-400"
        >
          {uploading ? 'Đang tải lên…' : value ? 'Đổi ảnh' : 'Chọn ảnh'}
          <input id={id} type="file" accept="image/png,image/jpeg,image/gif,image/webp" onChange={handleFile} disabled={uploading} className="sr-only" />
        </label>
        {value && !uploading && (
          <Button variant="ghost" size="sm" onClick={() => onChange('')}>
            Gỡ ảnh
          </Button>
        )}
      </div>
      {error ? (
        <p role="alert" className="mt-1 text-xs text-red-600">
          {error}
        </p>
      ) : (
        <p className="mt-1 text-xs text-slate-500">Ảnh jpg, png, gif hoặc webp, tối đa 15 MB; tự thu nhỏ trước khi tải lên.</p>
      )}
    </div>
  )
}
