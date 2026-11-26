import { useEffect, useRef } from 'react'
import Button from './Button'

/**
 * Hộp thoại dùng thẻ <dialog>: trình duyệt tự giữ tiêu điểm bên trong và đóng bằng phím Esc.
 * `busy` chặn việc đóng khi đang lưu.
 */
export default function Modal({ open, title, onClose, busy = false, size = 'max-w-lg', children }) {
  const ref = useRef(null)

  useEffect(() => {
    const dialog = ref.current
    if (open && !dialog.open) dialog.showModal()
    if (!open && dialog.open) dialog.close()
  }, [open])

  function requestClose(event) {
    event?.preventDefault()
    if (!busy) onClose()
  }

  return (
    <dialog
      ref={ref}
      onCancel={requestClose}
      onClose={() => open && onClose()}
      onMouseDown={(e) => e.target === ref.current && requestClose()}
      aria-labelledby="modal-title"
      className={`m-auto w-[calc(100%-2rem)] ${size} rounded-lg bg-white p-0 text-slate-800 shadow-xl`}
    >
      {open && (
        <div className="flex max-h-[85dvh] flex-col">
          <div className="flex items-center justify-between gap-4 border-b border-slate-200 px-5 py-3">
            <h2 id="modal-title" className="font-semibold">
              {title}
            </h2>
            <Button variant="ghost" size="sm" onClick={requestClose} aria-label="Đóng">
              ✕
            </Button>
          </div>
          <div className="overflow-y-auto px-5 py-4">{children}</div>
        </div>
      )}
    </dialog>
  )
}

export function ConfirmDialog({ open, title, message, confirmText = 'Xóa', busy, error, onConfirm, onClose }) {
  return (
    <Modal open={open} title={title} onClose={onClose} busy={busy} size="max-w-md">
      <p className="text-sm text-slate-600">{message}</p>
      {error && (
        <p role="alert" className="mt-3 rounded-md bg-red-50 px-3 py-2 text-sm text-red-700">
          {error}
        </p>
      )}
      <div className="mt-5 flex justify-end gap-2">
        <Button variant="secondary" onClick={onClose} disabled={busy}>
          Hủy
        </Button>
        <Button variant="danger" onClick={onConfirm} loading={busy} loadingText="Đang xóa…">
          {confirmText}
        </Button>
      </div>
    </Modal>
  )
}
