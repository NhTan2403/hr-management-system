import { useCallback, useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import Avatar from '../components/Avatar'
import CrudPage from '../components/CrudPage'
import { SelectField, TextAreaField, TextField } from '../components/Fields'
import useOptions from '../components/useOptions'
import { http } from '../config/api'
import { formatDate, formatMoney, monthIso, todayIso } from '../config/format'

export const REWARD_KIND_LABELS = { REWARD: 'Khen thưởng', DISCIPLINE: 'Vi phạm' }

export function RewardKindBadge({ kind }) {
  const style = kind === 'REWARD' ? 'bg-emerald-50 text-emerald-700 ring-emerald-200' : 'bg-red-50 text-red-700 ring-red-200'
  return <span className={`inline-flex rounded-full px-2 py-0.5 text-xs font-medium whitespace-nowrap ring-1 ring-inset ${style}`}>{REWARD_KIND_LABELS[kind]}</span>
}

/** "2026-11" -> "11/2026" */
export const monthText = (m) => (m ? `${Number(m.slice(5))}/${m.slice(0, 4)}` : '—')

const EMPTY = { userId: '', kind: 'REWARD', title: '', decisionDate: todayIso(), amount: '0', payrollMonth: monthIso(), description: '' }

const COLUMNS = [
  {
    key: 'employee', header: 'Nhân viên',
    render: (r) => (
      <Link to={`/admin/employees/${r.employee.id}`} className="group flex min-w-44 items-center gap-2.5 focus-visible:outline-2 focus-visible:outline-brand-600">
        <Avatar src={r.employee.avatar} name={r.employee.name} />
        <span>
          <span className="block font-medium text-slate-900 group-hover:text-brand-700 group-hover:underline">{r.employee.name}</span>
          <span className="block text-xs text-slate-500">{[r.employee.employeeCode, r.employee.department?.name].filter(Boolean).join(' · ')}</span>
        </span>
      </Link>
    ),
  },
  { key: 'kind', header: 'Loại', render: (r) => <RewardKindBadge kind={r.kind} /> },
  { key: 'title', header: 'Nội dung', sortKey: 'decisionDate', render: (r) => <span className="block min-w-48"><span className="font-medium">{r.title}</span><span className="block text-xs text-slate-500">Quyết định {formatDate(r.decisionDate)}</span></span> },
  {
    key: 'amount', header: 'Số tiền', sortKey: 'amount', className: 'text-right tabular-nums whitespace-nowrap',
    render: (r) => r.amount ? <span className={r.kind === 'REWARD' ? 'text-emerald-700' : 'text-red-700'}>{r.kind === 'REWARD' ? '+' : '−'} {formatMoney(r.amount)}</span> : <span className="text-slate-400">Không có</span>,
  },
  {
    key: 'payrollMonth', header: 'Tháng lương', sortKey: 'payrollMonth', className: 'whitespace-nowrap',
    render: (r) => r.payrollMonth ? <>{monthText(r.payrollMonth)}{r.locked && <span className="block text-xs text-slate-500">Kỳ đã chốt</span>}</> : <span className="text-slate-400">—</span>,
  },
]

function RewardForm({ values, set, errors }) {
  const people = useOptions('/api/users')
  const money = Number(values.amount) > 0
  return (
    <div className="space-y-4">
      <div className="grid gap-4 sm:grid-cols-2">
        <SelectField label="Nhân viên" required placeholder={people.loading ? 'Đang tải…' : '— Chọn nhân viên —'} value={values.userId}
          options={people.items.filter((u) => u.status !== 'RESIGNED' || String(u.id) === String(values.userId)).map((u) => ({ value: String(u.id), label: `${u.name}${u.employeeCode ? ` (${u.employeeCode})` : ''}` }))}
          onChange={(v) => set('userId', v)} error={errors.userId} />
        <SelectField label="Loại" required value={values.kind} options={Object.entries(REWARD_KIND_LABELS).map(([value, label]) => ({ value, label }))}
          onChange={(v) => set('kind', v)} error={errors.kind} />
      </div>
      <TextField label="Nội dung" required maxLength={200} value={values.title} onChange={(v) => set('title', v)} error={errors.title}
        hint={values.kind === 'REWARD' ? 'Ví dụ: Nhân viên xuất sắc quý 4' : 'Ví dụ: Làm hỏng máy chiếu phòng họp'} />
      <div className="grid gap-4 sm:grid-cols-3">
        <TextField label="Ngày quyết định" type="date" required max={todayIso()} value={values.decisionDate} onChange={(v) => set('decisionDate', v)} error={errors.decisionDate} />
        <TextField label={values.kind === 'REWARD' ? 'Tiền thưởng (₫)' : 'Bồi thường khấu trừ (₫)'} type="number" required min={0} step={100000}
          value={values.amount} onChange={(v) => set('amount', v)} error={errors.amount} hint="0 nếu không có tiền" />
        <TextField label="Đưa vào lương tháng" type="month" required={money} disabled={!money} value={money ? values.payrollMonth : ''}
          onChange={(v) => set('payrollMonth', v)} error={errors.payrollMonth} />
      </div>
      {values.kind === 'DISCIPLINE' && (
        <p className="rounded-md bg-amber-50 px-3 py-2 text-xs text-amber-900">
          Luật không cho phạt tiền thay kỷ luật. Số tiền ở đây là bồi thường thiệt hại khấu trừ vào lương: trừ sau thuế, mỗi tháng tối đa 30% tiền lương thực trả.
        </p>
      )}
      <TextAreaField label="Mô tả" maxLength={1000} value={values.description} onChange={(v) => set('description', v)} error={errors.description} />
    </div>
  )
}

/** Khen thưởng & vi phạm: Phòng nhân sự ghi vào hồ sơ; khoản có tiền vào kỳ lương của tháng đã chọn. */
export default function RewardPage() {
  const [kind, setKind] = useState('')
  const [month, setMonth] = useState('')
  const params = useMemo(() => ({ kind: kind || undefined, payrollMonth: month || undefined }), [kind, month])
  const [summary, setSummary] = useState(null)
  const loadSummary = useCallback(() => {
    http.get('/api/rewards/summary', { params }).then((r) => setSummary(r.data)).catch(() => setSummary(null))
  }, [params])
  useEffect(() => { loadSummary() }, [loadSummary])

  const cards = summary && (
    <dl className="grid grid-cols-2 gap-3 sm:grid-cols-4">
      {[['Khen thưởng', `${summary.rewardCount} lượt`], ['Tổng tiền thưởng', formatMoney(summary.rewardAmount)],
        ['Vi phạm', `${summary.disciplineCount} lượt`], ['Tổng bồi thường khấu trừ', formatMoney(summary.disciplineAmount)]].map(([label, value]) => (
        <div key={label} className="rounded-lg border border-slate-200 bg-white px-4 py-3 shadow-sm">
          <dt className="text-xs text-slate-500">{label}</dt>
          <dd className="mt-0.5 text-lg font-semibold whitespace-nowrap tabular-nums">{value}</dd>
        </div>
      ))}
    </dl>
  )

  return (
      <CrudPage
        resource="/api/rewards"
        names={{ title: 'Khen thưởng & vi phạm', singular: 'khen thưởng / vi phạm' }}
        description="Ghi vào hồ sơ nhân viên. Khoản có tiền vào kỳ lương tháng đã chọn khi kỳ đó còn nháp (tính lại kỳ lương để cập nhật); kỳ đã chốt thì không sửa, xóa được."
        searchPlaceholder="Tìm theo tên, mã nhân viên, nội dung…"
        defaultSort="decisionDate,desc"
        columns={COLUMNS}
        emptyValues={EMPTY}
        toValues={(r) => ({ userId: String(r.employee.id), kind: r.kind, title: r.title, decisionDate: r.decisionDate, amount: String(r.amount),
          payrollMonth: r.payrollMonth || monthIso(), description: r.description || '' })}
        toPayload={(v) => ({ ...v, userId: Number(v.userId), amount: Number(v.amount || 0), payrollMonth: Number(v.amount) > 0 ? v.payrollMonth : null })}
        Form={RewardForm}
        rowLabel={(r) => `${r.title} – ${r.employee.name}`}
        canDelete={(r) => !r.locked}
        canEdit={(r) => !r.locked}
        modalSize="max-w-2xl"
        params={params}
        summary={cards}
        onChanged={loadSummary}
        toolbar={
          <>
            <label className="sr-only" htmlFor="rw-kind">Loại</label>
            <select id="rw-kind" value={kind} onChange={(e) => setKind(e.target.value)}
              className="rounded-md border border-slate-300 px-2 py-2 text-sm outline-none focus:border-brand-500 focus:ring-2 focus:ring-brand-200">
              <option value="">Khen thưởng và vi phạm</option>
              {Object.entries(REWARD_KIND_LABELS).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
            </select>
            <label className="sr-only" htmlFor="rw-month">Tháng lương</label>
            <input id="rw-month" type="month" value={month} onChange={(e) => setMonth(e.target.value)} title="Lọc theo tháng lương"
              className="rounded-md border border-slate-300 px-2 py-1.5 text-sm outline-none focus:border-brand-500 focus:ring-2 focus:ring-brand-200" />
            {month && <button type="button" onClick={() => setMonth('')} className="text-sm text-brand-700 hover:underline">Bỏ lọc tháng</button>}
          </>
        }
      />
  )
}
