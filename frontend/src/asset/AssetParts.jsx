export const ASSET_STATUS_LABELS = { AVAILABLE: 'Trong kho', ASSIGNED: 'Đang cấp', BROKEN: 'Hỏng', LOST: 'Mất' }
export const RETURN_LABELS = { GOOD: 'Tốt, nhập kho', BROKEN: 'Hỏng', LOST: 'Mất' }

const STYLES = {
  AVAILABLE: 'bg-emerald-50 text-emerald-700 ring-emerald-200',
  ASSIGNED: 'bg-sky-50 text-sky-700 ring-sky-200',
  BROKEN: 'bg-amber-50 text-amber-800 ring-amber-200',
  LOST: 'bg-red-50 text-red-700 ring-red-200',
}

export function AssetStatusBadge({ status }) {
  return <span className={`inline-flex rounded-full px-2 py-0.5 text-xs font-medium whitespace-nowrap ring-1 ring-inset ${STYLES[status]}`}>{ASSET_STATUS_LABELS[status]}</span>
}
