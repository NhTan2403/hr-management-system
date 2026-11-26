import { useId, useState } from 'react'
import { errorMessage, uploadImage } from '../config/api'
import Avatar from './Avatar'
import Button from './Button'

const MAX_SIZE = 5 * 1024 * 1024

/** Chọn ảnh -> tải lên ngay -> trả đường dẫn ảnh cho form qua onChange. folder: 'avatars' | 'logos' */
export default function ImageUpload({ label, value, onChange, folder, name, square = false }) {
  const id = useId()
  const [uploading, setUploading] = useState(false)
  const [error, setError] = useState('')

  async function handleFile(event) {
    const file = event.target.files[0]
    event.target.value = ''
    if (!file) return
    if (file.size > MAX_SIZE) {
      setError('Ảnh vượt quá 5 MB. Hãy chọn ảnh nhỏ hơn.')
      return
    }
    setUploading(true)
    setError('')
    try {
      const stored = await uploadImage(file, folder)
      onChange(stored.fileUrl)
    } catch (e) {
      setError(errorMessage(e))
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
        <p className="mt-1 text-xs text-slate-500">Ảnh jpg, png, gif hoặc webp, tối đa 5 MB.</p>
      )}
    </div>
  )
}
