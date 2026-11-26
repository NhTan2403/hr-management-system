import Button from './Button'

export function Loading({ text = 'Đang tải…' }) {
  return (
    <div role="status" className="flex items-center justify-center gap-3 px-4 py-10 text-sm text-slate-500">
      <span className="size-4 animate-spin rounded-full border-2 border-slate-300 border-t-brand-600" aria-hidden="true" />
      {text}
    </div>
  )
}

export function ErrorMessage({ message, onRetry }) {
  return (
    <div role="alert" className="flex flex-wrap items-center justify-between gap-3 rounded-md bg-red-50 px-4 py-3 text-sm text-red-700">
      <span>{message}</span>
      {onRetry && (
        <Button variant="secondary" size="sm" onClick={onRetry}>
          Thử lại
        </Button>
      )}
    </div>
  )
}

export function EmptyState({ title, description, action }) {
  return (
    <div className="px-4 py-12 text-center">
      <p className="font-medium text-slate-700">{title}</p>
      {description && <p className="mt-1 text-sm text-slate-500">{description}</p>}
      {action && <div className="mt-4">{action}</div>}
    </div>
  )
}

/** Trang báo lỗi toàn màn hình: 403, 404. */
export function FullPageMessage({ code, title, description, action }) {
  return (
    <div className="mx-auto max-w-md px-4 py-16 text-center">
      {code && <p className="text-5xl font-semibold text-brand-600">{code}</p>}
      <h1 className="mt-3 text-xl font-semibold">{title}</h1>
      {description && <p className="mt-2 text-sm text-slate-600">{description}</p>}
      {action && <div className="mt-6">{action}</div>}
    </div>
  )
}
