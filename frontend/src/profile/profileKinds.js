import { formatDate } from '../config/format'

const range = (a, b) => (a || b ? `${a || '…'} – ${b || 'nay'}` : '')

/** Cấu hình 5 bảng con của hồ sơ: đường dẫn, các ô nhập và cách hiện một dòng. */
export const PROFILE_KINDS = {
  'bank-accounts': {
    title: 'Tài khoản ngân hàng',
    singular: 'tài khoản ngân hàng',
    empty: 'Chưa có tài khoản ngân hàng để nhận lương.',
    fields: [
      { name: 'bankName', label: 'Ngân hàng', required: true, maxLength: 100, placeholder: 'Vietcombank' },
      { name: 'accountNumber', label: 'Số tài khoản', required: true, maxLength: 30, inputMode: 'numeric' },
      { name: 'accountHolder', label: 'Chủ tài khoản', maxLength: 100, hint: 'Viết hoa không dấu' },
      { name: 'branch', label: 'Chi nhánh', maxLength: 100 },
      { name: 'primary', label: 'Tài khoản nhận lương chính', type: 'checkbox' },
    ],
    summary: (r) => ({ title: r.bankName, badge: r.primary ? 'Nhận lương' : null, subtitle: r.accountNumber, meta: [r.accountHolder, r.branch].filter(Boolean).join(' · ') }),
  },
  educations: {
    title: 'Học vấn',
    singular: 'học vấn',
    empty: 'Chưa có thông tin học vấn.',
    fields: [
      { name: 'school', label: 'Trường', required: true, maxLength: 150, span: 2 },
      { name: 'major', label: 'Chuyên ngành', maxLength: 100 },
      { name: 'degree', label: 'Bằng cấp', maxLength: 50, placeholder: 'Cử nhân, Kỹ sư, Thạc sĩ…' },
      { name: 'fromYear', label: 'Từ năm', type: 'number', min: 1950, max: 2100 },
      { name: 'toYear', label: 'Đến năm', type: 'number', min: 1950, max: 2100, hint: 'Để trống nếu đang học' },
    ],
    summary: (r) => ({ title: r.school, subtitle: [r.degree, r.major].filter(Boolean).join(' · '), meta: range(r.fromYear, r.toYear) }),
  },
  'work-histories': {
    title: 'Kinh nghiệm làm việc',
    singular: 'kinh nghiệm',
    empty: 'Chưa có quá trình làm việc trước đây.',
    fields: [
      { name: 'companyName', label: 'Công ty', required: true, maxLength: 150, span: 2 },
      { name: 'position', label: 'Vị trí', maxLength: 100 },
      { name: 'fromDate', label: 'Từ ngày', type: 'date' },
      { name: 'toDate', label: 'Đến ngày', type: 'date' },
      { name: 'description', label: 'Mô tả công việc', maxLength: 500, span: 2 },
    ],
    summary: (r) => ({ title: r.companyName, subtitle: r.position, meta: range(r.fromDate && formatDate(r.fromDate), r.toDate && formatDate(r.toDate)), note: r.description }),
  },
  dependents: {
    title: 'Người phụ thuộc',
    singular: 'người phụ thuộc',
    empty: 'Chưa khai báo người phụ thuộc.',
    fields: [
      { name: 'fullName', label: 'Họ tên', required: true, maxLength: 100 },
      { name: 'relationship', label: 'Quan hệ', required: true, maxLength: 50, placeholder: 'Con, Bố, Mẹ…' },
      { name: 'dateOfBirth', label: 'Ngày sinh', type: 'date' },
      { name: 'idNumber', label: 'Số CCCD / định danh', maxLength: 20, inputMode: 'numeric' },
      { name: 'taxDeduction', label: 'Đăng ký giảm trừ gia cảnh', type: 'checkbox' },
    ],
    summary: (r) => ({ title: r.fullName, badge: r.taxDeduction ? 'Giảm trừ thuế' : null, subtitle: r.relationship, meta: r.dateOfBirth ? `Sinh ngày ${formatDate(r.dateOfBirth)}` : '' }),
  },
  'emergency-contacts': {
    title: 'Liên hệ khẩn cấp',
    singular: 'người liên hệ',
    empty: 'Chưa có người liên hệ khẩn cấp.',
    fields: [
      { name: 'fullName', label: 'Họ tên', required: true, maxLength: 100 },
      { name: 'relationship', label: 'Quan hệ', maxLength: 50 },
      { name: 'phone', label: 'Số điện thoại', required: true, maxLength: 20, inputMode: 'tel' },
      { name: 'address', label: 'Địa chỉ', maxLength: 255 },
    ],
    summary: (r) => ({ title: r.fullName, subtitle: [r.relationship, r.phone].filter(Boolean).join(' · '), meta: r.address }),
  },
}
