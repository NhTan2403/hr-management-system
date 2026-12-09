import { formatDays, formatMoney } from '../config/format'

export const PAYROLL_STATUS = {
  DRAFT: { label: 'Nháp', style: 'bg-amber-50 text-amber-800 ring-amber-200' },
  LOCKED: { label: 'Đã chốt', style: 'bg-emerald-50 text-emerald-700 ring-emerald-200' },
}

export function PayrollStatusBadge({ status }) {
  const s = PAYROLL_STATUS[status]
  return <span className={`inline-flex rounded-full px-2 py-0.5 text-xs font-medium whitespace-nowrap ring-1 ring-inset ${s.style}`}>{s.label}</span>
}

const percent = (v) => `${(Number(v) * 100).toLocaleString('vi-VN', { maximumFractionDigits: 2 })}%`

/** Bảng chi tiết một phiếu lương, từng dòng có giải thích cách tính. */
export function PayslipBreakdown({ p, settings }) {
  const lines = [
    ['Lương theo hợp đồng / quyết định', formatMoney(p.baseSalary)],
    ['Công thực / công chuẩn', `${formatDays(p.actualDays)} / ${formatDays(p.standardDays)} ngày`, 'Công chấm + phép năm; công chuẩn đã trừ ngày lễ'],
    ['Lương theo công', formatMoney(p.earnedSalary), 'Lương × công thực ÷ công chuẩn'],
    ['Phụ cấp', formatMoney(p.allowance)],
    p.insuranceAllowance > 0 && ['Khoản bù bảo hiểm', formatMoney(p.insuranceAllowance), 'Không thuộc diện đóng bảo hiểm bắt buộc: được trả thêm phần công ty đóng'],
    ['Tổng thu nhập', formatMoney(p.grossSalary), null, true],
    ['Thưởng', formatMoney(p.bonus), 'Khen thưởng có tiền của tháng (tính thuế)'],
    ['Bảo hiểm (BHXH, BHYT, BHTN)', p.insurance ? `− ${formatMoney(p.insurance)}` : formatMoney(0),
      p.insurance ? (settings ? `${percent(settings.insuranceRate)} lương, tối đa trên ${formatMoney(settings.insuranceSalaryCap)}` : '10,5% lương (BHXH 8%, BHYT 1,5%, BHTN 1%)')
        : p.taxMethod === 'FLAT' ? 'Thử việc / thực tập: không đóng' : 'Tháng có từ 14 ngày không hưởng lương: không đóng'],
    p.taxMethod === 'PROGRESSIVE'
      ? ['Giảm trừ gia cảnh', formatMoney(p.familyDeduction), `Bản thân + ${p.dependentsCount} người phụ thuộc`]
      : null,
    ['Thu nhập tính thuế', formatMoney(p.taxableIncome), p.taxMethod === 'FLAT' ? 'Khấu trừ cố định trên tổng thu nhập' : 'Không âm'],
    ['Thuế TNCN', p.personalIncomeTax ? `− ${formatMoney(p.personalIncomeTax)}` : formatMoney(0),
      p.taxMethod === 'FLAT' ? settings && `Khấu trừ ${percent(settings.flatTaxRate)} khi từ ${formatMoney(settings.flatTaxThreshold)}` : 'Biểu lũy tiến từng phần'],
    p.penalty > 0 && ['Khấu trừ bồi thường thiệt hại', `− ${formatMoney(p.penalty)}`, 'Trừ sau thuế, tối đa 30% lương thực trả của tháng'],
  ].filter(Boolean)
  return (
    <dl className="divide-y divide-slate-100 text-sm">
      {lines.map(([label, value, hint, strong]) => (
        <div key={label} className="flex flex-wrap items-baseline justify-between gap-x-4 py-1.5">
          <dt className={strong ? 'font-medium' : 'text-slate-600'}>
            {label}
            {hint && <span className="block text-xs text-slate-400">{hint}</span>}
          </dt>
          <dd className={`tabular-nums ${strong ? 'font-semibold' : ''}`}>{value}</dd>
        </div>
      ))}
      <div className="flex justify-between gap-4 rounded-md bg-brand-50 px-2 py-2.5">
        <dt className="font-semibold text-brand-800">Thực lĩnh</dt>
        <dd className="text-lg font-semibold text-brand-800 tabular-nums">{formatMoney(p.netSalary)}</dd>
      </div>
    </dl>
  )
}
