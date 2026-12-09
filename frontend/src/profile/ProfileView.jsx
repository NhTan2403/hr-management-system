import { useState } from 'react'
import Avatar from '../components/Avatar'
import {
  EMPLOYEE_STATUS_DOT, EMPLOYEE_STATUS_LABELS, EMPLOYMENT_TYPE_LABELS, GENDER_LABELS, MARITAL_LABELS, age, formatDate,
  formatMoney, seniority,
} from '../config/format'
import ProfileItemsSection from './ProfileItemsSection'

function Info({ items }) {
  return (
    <dl className="grid gap-x-6 gap-y-4 sm:grid-cols-2 lg:grid-cols-3">
      {items.map(([label, value]) => (
        <div key={label}>
          <dt className="text-xs font-medium text-slate-500">{label}</dt>
          <dd className="mt-0.5 text-sm text-slate-800">{value || value === 0 ? value : <span className="text-slate-400">Chưa có</span>}</dd>
        </div>
      ))}
    </dl>
  )
}

export function Card({ title, action, children }) {
  return (
    <section className="rounded-lg border border-slate-200 bg-white shadow-sm">
      <div className="flex items-center justify-between gap-3 border-b border-slate-200 px-4 py-3">
        <h3 className="font-semibold">{title}</h3>
        {action}
      </div>
      <div className="p-4">{children}</div>
    </section>
  )
}

/**
 * Hồ sơ nhân viên nhiều tab, dùng cho trang quản trị và trang "Của tôi".
 * - base: gốc API bảng con ("/api/users/12" hoặc "/api/me"); canEditItems: được thêm / sửa bảng con không
 * - actions: các nút trên đầu hồ sơ; extraTabs: [{ key, label, render() }] các module khác gắn thêm
 */
export default function ProfileView({ employee: e, base, canEditItems, actions, extraTabs = [], infoAction }) {
  const [tab, setTab] = useState('work')
  const tabs = [
    { key: 'work', label: 'Công việc' },
    { key: 'personal', label: 'Cá nhân' },
    { key: 'bank', label: 'Ngân hàng' },
    { key: 'education', label: 'Học vấn, kinh nghiệm' },
    { key: 'family', label: 'Gia đình, liên hệ' },
    ...extraTabs,
  ]
  const current = tabs.find((t) => t.key === tab) || tabs[0]

  return (
    <div className="space-y-4">
      <section className="rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
        <div className="flex flex-wrap items-center gap-4">
          <Avatar src={e.avatar} name={e.name} size="size-16" />
          <div className="min-w-0 flex-1">
            <h1 className="text-xl font-semibold">{e.name}</h1>
            <p className="text-sm text-slate-600">
              {[e.position?.name, e.department?.name].filter(Boolean).join(' · ') || 'Chưa xếp phòng ban, vị trí'}
            </p>
            <p className="mt-1 flex flex-wrap items-center gap-x-4 gap-y-1 text-sm text-slate-500">
              {e.employeeCode && <span>Mã NV: <span className="font-medium text-slate-700">{e.employeeCode}</span></span>}
              <span className="inline-flex items-center gap-1.5">
                <span aria-hidden="true" className={`size-2 rounded-full ${EMPLOYEE_STATUS_DOT[e.status]}`} />
                {EMPLOYEE_STATUS_LABELS[e.status]}
              </span>
              {e.startDate && <span>Thâm niên: {seniority(e.startDate, e.resignDate)}</span>}
            </p>
          </div>
          {actions && <div className="flex flex-wrap gap-2">{actions}</div>}
        </div>
        {e.status === 'RESIGNED' && (
          <p className="mt-3 rounded-md bg-slate-100 px-3 py-2 text-sm text-slate-700">
            Đã nghỉ việc từ {formatDate(e.resignDate)}. Lý do: {e.resignReason}
          </p>
        )}
      </section>

      <div role="tablist" aria-label="Thông tin hồ sơ" className="flex gap-1 overflow-x-auto border-b border-slate-200">
        {tabs.map((t) => (
          <button
            key={t.key}
            type="button"
            role="tab"
            aria-selected={current.key === t.key}
            onClick={() => setTab(t.key)}
            className={`shrink-0 border-b-2 px-3 py-2.5 text-sm font-medium focus-visible:outline-2 focus-visible:outline-brand-600 ${current.key === t.key ? 'border-brand-600 text-brand-700' : 'border-transparent text-slate-500 hover:text-slate-800'}`}
          >
            {t.label}
          </button>
        ))}
      </div>

      {current.key === 'work' && (
        <div className="space-y-4">
          <Card title="Thông tin công việc" action={infoAction}>
            <Info items={[
              ['Phòng ban', e.department?.name],
              ['Chức danh', e.position?.name],
              ['Quản lý trực tiếp', e.manager?.name],
              ['Loại nhân sự', EMPLOYMENT_TYPE_LABELS[e.employmentType]],
              ['Ca làm việc', e.shift?.name || 'Ca mặc định'],
              ['Ngày bắt đầu', e.startDate && formatDate(e.startDate)],
              ['Ngày chính thức', e.officialDate && formatDate(e.officialDate)],
              ['Công ty', e.company?.name],
              ['Email công ty', e.email],
              ['Vai trò hệ thống', e.roles.map((r) => r.name).join(', ')],
            ]} />
          </Card>
          {e.baseSalary !== null && e.baseSalary !== undefined && (
            <Card title="Lương hiện tại">
              <Info items={[
                ['Lương cơ bản', formatMoney(e.baseSalary)],
                ['Phụ cấp cố định', formatMoney(e.allowance)],
                ['Tổng thu nhập cố định', formatMoney((e.baseSalary || 0) + (e.allowance || 0))],
              ]} />
            </Card>
          )}
        </div>
      )}
      {current.key === 'personal' && (
        <div className="space-y-4">
          <Card title="Thông tin cá nhân" action={infoAction}>
            <Info items={[
              ['Giới tính', GENDER_LABELS[e.gender]],
              ['Ngày sinh', e.dateOfBirth && `${formatDate(e.dateOfBirth)} (${age(e.dateOfBirth)} tuổi)`],
              ['Tình trạng hôn nhân', MARITAL_LABELS[e.maritalStatus]],
              ['Số điện thoại', e.phone],
              ['Số CCCD', e.idNumber],
              ['Ngày cấp, nơi cấp', [e.idIssueDate && formatDate(e.idIssueDate), e.idIssuePlace].filter(Boolean).join(' – ')],
              ['Địa chỉ', e.address],
            ]} />
          </Card>
          <Card title="Thuế và bảo hiểm">
            <Info items={[
              ['Mã số thuế cá nhân', e.taxCode],
              ['Số sổ BHXH', e.socialInsuranceNo],
              ['Người phụ thuộc (giảm trừ)', `${e.dependentsCount} người`],
            ]} />
          </Card>
        </div>
      )}
      {current.key === 'bank' && <ProfileItemsSection base={base} kind="bank-accounts" canEdit={canEditItems} />}
      {current.key === 'education' && (
        <div className="space-y-4">
          <ProfileItemsSection base={base} kind="educations" canEdit={canEditItems} />
          <ProfileItemsSection base={base} kind="work-histories" canEdit={canEditItems} />
        </div>
      )}
      {current.key === 'family' && (
        <div className="space-y-4">
          <ProfileItemsSection base={base} kind="dependents" canEdit={canEditItems} />
          <ProfileItemsSection base={base} kind="emergency-contacts" canEdit={canEditItems} />
        </div>
      )}
      {current.render && current.render()}
    </div>
  )
}
