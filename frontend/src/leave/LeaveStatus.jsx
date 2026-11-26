import { LEAVE_STATUS_LABELS } from '../config/format'

const STYLES = {
  PENDING: 'bg-amber-50 text-amber-800 ring-amber-200',
  APPROVED: 'bg-emerald-50 text-emerald-800 ring-emerald-200',
  REJECTED: 'bg-red-50 text-red-700 ring-red-200',
}

/** Nhãn trạng thái đơn nghỉ: có chữ, không chỉ dựa vào màu. */
export default function LeaveStatus({ status }) {
  return (
    <span className={`inline-flex rounded-full px-2 py-0.5 text-xs font-medium whitespace-nowrap ring-1 ring-inset ${STYLES[status] || ''}`}>
      {LEAVE_STATUS_LABELS[status] || status}
    </span>
  )
}
