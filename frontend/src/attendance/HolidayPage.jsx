import { useMemo, useState } from 'react'
import CrudPage from '../components/CrudPage'
import { TextField } from '../components/Fields'
import { formatDate, WEEKDAY_SHORT, weekday } from '../config/format'

const WEEKDAY_FULL = ['Chủ nhật', 'Thứ Hai', 'Thứ Ba', 'Thứ Tư', 'Thứ Năm', 'Thứ Sáu', 'Thứ Bảy']

const COLUMNS = [
  { key: 'holidayDate', header: 'Ngày', sortKey: 'holidayDate', className: 'whitespace-nowrap tabular-nums', render: (row) => formatDate(row.holidayDate) },
  {
    key: 'weekday', header: 'Thứ', className: 'whitespace-nowrap',
    render: (row) => (
      <span>
        {WEEKDAY_FULL[weekday(row.holidayDate)]}
        {row.weekend && <span className="ml-2 rounded bg-amber-50 px-1.5 py-0.5 text-xs text-amber-800 ring-1 ring-amber-200 ring-inset">Trùng cuối tuần</span>}
      </span>
    ),
  },
  { key: 'name', header: 'Tên ngày lễ', sortKey: 'name', render: (row) => row.name },
]

function HolidayForm({ values, set, errors }) {
  const day = values.holidayDate ? WEEKDAY_SHORT[weekday(values.holidayDate)] : null
  return (
    <div className="space-y-4">
      <TextField label="Ngày" type="date" required value={values.holidayDate} onChange={(v) => set('holidayDate', v)} error={errors.holidayDate}
        hint={day === 'T7' || day === 'CN' ? 'Ngày này là cuối tuần; nếu được nghỉ bù hãy thêm ngày nghỉ bù riêng' : 'Ngày nghỉ bù cũng thêm như một ngày lễ'} />
      <TextField label="Tên ngày lễ" required maxLength={100} value={values.name} onChange={(v) => set('name', v)} error={errors.name} hint="Ví dụ: Tết Nguyên đán (Mùng 1)" />
    </div>
  )
}

export default function HolidayPage() {
  const thisYear = new Date().getFullYear()
  const [year, setYear] = useState(thisYear)
  const params = useMemo(() => ({ year }), [year])
  const years = [thisYear - 1, thisYear, thisYear + 1]
  return (
    <CrudPage
      resource="/api/holidays"
      names={{ title: 'Ngày lễ', singular: 'ngày lễ' }}
      description="Ngày nghỉ lễ, Tết và nghỉ bù theo thông báo của Nhà nước. Không tính công, không trừ phép; công chuẩn của tháng trừ đi các ngày này."
      searchable={false}
      defaultSort="holidayDate,asc"
      columns={COLUMNS}
      emptyValues={{ holidayDate: '', name: '' }}
      toValues={(row) => ({ holidayDate: row.holidayDate, name: row.name })}
      toPayload={(v) => v}
      Form={HolidayForm}
      rowLabel={(row) => `${row.name} (${formatDate(row.holidayDate)})`}
      params={params}
      toolbar={
        <div role="group" aria-label="Chọn năm" className="flex gap-1">
          {years.map((y) => (
            <button key={y} type="button" aria-pressed={year === y} onClick={() => setYear(y)}
              className={`rounded-md px-3 py-1.5 text-sm font-medium focus-visible:outline-2 focus-visible:outline-brand-600 ${year === y ? 'bg-brand-600 text-white' : 'text-slate-600 hover:bg-slate-100'}`}>
              Năm {y}
            </button>
          ))}
        </div>
      }
    />
  )
}
