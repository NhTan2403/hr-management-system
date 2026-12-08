/** "2026-11-16" -> "16/11/2026" */
export function formatDate(value) {
  if (!value) return '—'
  const [y, m, d] = value.slice(0, 10).split('-')
  return `${d}/${m}/${y}`
}

const dateTime = new Intl.DateTimeFormat('vi-VN', { dateStyle: 'short', timeStyle: 'short' })

/** Thời điểm ISO từ backend -> giờ địa phương của người xem */
export function formatDateTime(value) {
  return value ? dateTime.format(new Date(value)) : '—'
}

export const GENDER_LABELS = { MALE: 'Nam', FEMALE: 'Nữ', OTHER: 'Khác' }

export const GENDER_OPTIONS = Object.entries(GENDER_LABELS).map(([value, label]) => ({ value, label }))

export const LEAVE_TYPE_LABELS = { ANNUAL: 'Nghỉ phép năm', SICK: 'Nghỉ ốm', UNPAID: 'Nghỉ không lương' }

export const LEAVE_TYPE_OPTIONS = Object.entries(LEAVE_TYPE_LABELS).map(([value, label]) => ({ value, label }))

export const LEAVE_STATUS_LABELS = { PENDING: 'Chờ duyệt', APPROVED: 'Đã duyệt', REJECTED: 'Từ chối' }

export const LEAVE_STATUS_OPTIONS = Object.entries(LEAVE_STATUS_LABELS).map(([value, label]) => ({ value, label }))

const options = (labels) => Object.entries(labels).map(([value, label]) => ({ value, label }))

export const EMPLOYMENT_TYPE_LABELS = { FULL_TIME: 'Toàn thời gian', PART_TIME: 'Bán thời gian', PROBATION: 'Thử việc', INTERN: 'Thực tập' }
export const EMPLOYMENT_TYPE_OPTIONS = options(EMPLOYMENT_TYPE_LABELS)

export const EMPLOYEE_STATUS_LABELS = { ACTIVE: 'Đang làm việc', ON_LEAVE: 'Tạm nghỉ', RESIGNED: 'Đã nghỉ việc' }
export const EMPLOYEE_STATUS_OPTIONS = options(EMPLOYEE_STATUS_LABELS)
/** Màu chấm tình trạng: xanh đang làm, vàng tạm nghỉ, xám đã nghỉ. */
export const EMPLOYEE_STATUS_DOT = { ACTIVE: 'bg-emerald-500', ON_LEAVE: 'bg-amber-500', RESIGNED: 'bg-slate-400' }

export const MARITAL_LABELS = { SINGLE: 'Độc thân', MARRIED: 'Đã kết hôn', OTHER: 'Khác' }
export const MARITAL_OPTIONS = options(MARITAL_LABELS)

const money = new Intl.NumberFormat('vi-VN')

/** 18000000 -> "18.000.000 ₫"; không có thì "—". */
export function formatMoney(value) {
  return value === null || value === undefined || value === '' ? '—' : `${money.format(value)} ₫`
}

/** Khung lương gọn: 12000000, 30000000 -> "12 – 30 triệu". */
export function formatSalaryRange(min, max) {
  const m = (v) => (v === null || v === undefined ? null : money.format(Math.round(v / 100000) / 10))
  if (min == null && max == null) return 'Chưa đặt'
  if (min != null && max != null) return `${m(min)} – ${m(max)} triệu`
  return min != null ? `Từ ${m(min)} triệu` : `Tới ${m(max)} triệu`
}

/** Thâm niên từ ngày bắt đầu tới hôm nay (hoặc tới ngày nghỉ): "3 năm 2 tháng 5 ngày". */
export function seniority(startDate, endDate) {
  if (!startDate) return '—'
  const start = new Date(startDate + 'T00:00:00')
  const end = endDate ? new Date(endDate + 'T00:00:00') : new Date()
  if (end < start) return 'Chưa bắt đầu'
  let years = end.getFullYear() - start.getFullYear()
  let months = end.getMonth() - start.getMonth()
  let days = end.getDate() - start.getDate()
  if (days < 0) {
    months -= 1
    days += new Date(end.getFullYear(), end.getMonth(), 0).getDate()
  }
  if (months < 0) {
    years -= 1
    months += 12
  }
  const parts = []
  if (years) parts.push(`${years} năm`)
  if (months) parts.push(`${months} tháng`)
  if (days || !parts.length) parts.push(`${days} ngày`)
  return parts.join(' ')
}

/** Tuổi từ ngày sinh. */
export function age(dateOfBirth) {
  if (!dateOfBirth) return null
  const dob = new Date(dateOfBirth + 'T00:00:00')
  const now = new Date()
  let years = now.getFullYear() - dob.getFullYear()
  if (now < new Date(now.getFullYear(), dob.getMonth(), dob.getDate())) years -= 1
  return years
}
