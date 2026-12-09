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

export const CONTRACT_TYPE_LABELS = { PROBATION: 'Thử việc', FIXED_TERM: 'Xác định thời hạn', INDEFINITE: 'Không xác định thời hạn' }
export const CONTRACT_TYPE_OPTIONS = options(CONTRACT_TYPE_LABELS)

export const CONTRACT_STATUS_LABELS = { DRAFT: 'Nháp', ACTIVE: 'Đang hiệu lực', EXPIRED: 'Hết hạn', TERMINATED: 'Đã chấm dứt' }
export const CONTRACT_STATUS_STYLE = {
  DRAFT: 'bg-slate-100 text-slate-700 ring-slate-300',
  ACTIVE: 'bg-emerald-50 text-emerald-700 ring-emerald-200',
  EXPIRED: 'bg-amber-50 text-amber-800 ring-amber-200',
  TERMINATED: 'bg-red-50 text-red-700 ring-red-200',
}

/** Ngày hôm nay theo giờ máy người dùng, dạng yyyy-MM-dd (không dùng toISOString vì đó là giờ UTC). */
export function todayIso() {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

/** Ngày cuối của thời hạn n tháng tính từ ngày bắt đầu: ("2026-01-15", 2) -> "2026-03-14". */
export function endOfTerm(start, months) {
  if (!start) return ''
  const [y, m, d] = start.split('-').map(Number)
  const lastDay = new Date(Date.UTC(y, m - 1 + months + 1, 0)).getUTCDate()
  const end = new Date(Date.UTC(y, m - 1 + months, Math.min(d, lastDay)))
  end.setUTCDate(end.getUTCDate() - 1)
  return end.toISOString().slice(0, 10)
}

// ----- Chấm công, nghỉ phép -----

/** Số ngày dạng Việt Nam: 2 -> "2", 1.5 -> "1,5". */
export function formatDays(value) {
  if (value === null || value === undefined || value === '') return '0'
  return String(Number(value)).replace('.', ',')
}

/** Tháng hiện tại dạng yyyy-MM theo giờ máy người dùng. */
export function monthIso(date = new Date()) {
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}`
}

/** Cộng / trừ tháng: ("2026-01", -1) -> "2025-12". */
export function addMonths(month, n) {
  const [y, m] = month.split('-').map(Number)
  return monthIso(new Date(y, m - 1 + n, 1))
}

/** "2026-11" -> "Tháng 11/2026" */
export function monthLabel(month) {
  const [y, m] = month.split('-')
  return `Tháng ${Number(m)}/${y}`
}

/** Mọi ngày trong tháng, dạng yyyy-MM-dd. */
export function daysOfMonth(month) {
  const [y, m] = month.split('-').map(Number)
  const count = new Date(y, m, 0).getDate()
  return Array.from({ length: count }, (_, i) => `${month}-${String(i + 1).padStart(2, '0')}`)
}

export const WEEKDAY_SHORT = ['CN', 'T2', 'T3', 'T4', 'T5', 'T6', 'T7']

/** Thứ trong tuần của ngày yyyy-MM-dd: 0 = Chủ nhật. */
export function weekday(iso) {
  const [y, m, d] = iso.split('-').map(Number)
  return new Date(y, m - 1, d).getDay()
}

/** "08:05:00" -> "08:05" */
export function formatTime(value) {
  return value ? value.slice(0, 5) : '—'
}

/** Ký hiệu loại nghỉ trên bảng công. */
export const LEAVE_SYMBOL = { ANNUAL: 'P', SICK: 'Ô', UNPAID: 'KL' }

// ----- Quyết định nhân sự -----

export const DECISION_TYPE_LABELS = { APPOINTMENT: 'Bổ nhiệm', SALARY_INCREASE: 'Tăng lương', TRANSFER: 'Điều chuyển', DEMOTION: 'Giáng chức' }
export const DECISION_TYPE_OPTIONS = Object.entries(DECISION_TYPE_LABELS).map(([value, label]) => ({ value, label }))
export const DECISION_STATUS_LABELS = { PENDING: 'Chờ duyệt', APPROVED: 'Đã duyệt, chờ hiệu lực', APPLIED: 'Đã áp dụng', REJECTED: 'Từ chối' }
export const DECISION_STATUS_STYLE = {
  PENDING: 'bg-amber-50 text-amber-800 ring-amber-200',
  APPROVED: 'bg-sky-50 text-sky-800 ring-sky-200',
  APPLIED: 'bg-emerald-50 text-emerald-700 ring-emerald-200',
  REJECTED: 'bg-red-50 text-red-700 ring-red-200',
}
