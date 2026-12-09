import CrudPage from '../components/CrudPage'
import { TextField } from '../components/Fields'
import { formatTime } from '../config/format'

const EMPTY = { code: '', name: '', startTime: '08:00', endTime: '17:00', breakMinutes: '60', lateGraceMinutes: '5' }

const hours = (minutes) => `${Math.floor(minutes / 60)} giờ${minutes % 60 ? ` ${minutes % 60} phút` : ''}`

const COLUMNS = [
  {
    key: 'name', header: 'Ca làm việc', sortKey: 'name',
    render: (row) => (
      <span>
        <span className="block font-medium">{row.name}</span>
        <span className="block text-xs text-slate-500">{row.code}</span>
      </span>
    ),
  },
  { key: 'time', header: 'Giờ làm', sortKey: 'startTime', className: 'whitespace-nowrap tabular-nums', render: (row) => `${formatTime(row.startTime)} – ${formatTime(row.endTime)}` },
  { key: 'break', header: 'Nghỉ giữa ca', className: 'whitespace-nowrap', render: (row) => (row.breakMinutes ? `${row.breakMinutes} phút` : 'Không') },
  { key: 'work', header: 'Thời gian làm', className: 'whitespace-nowrap', render: (row) => hours(row.workMinutes) },
  { key: 'grace', header: 'Cho phép trễ', className: 'whitespace-nowrap', render: (row) => `${row.lateGraceMinutes} phút` },
]

function ShiftForm({ values, set, errors }) {
  return (
    <div className="space-y-4">
      <div className="grid gap-4 sm:grid-cols-3">
        <TextField label="Mã ca" required maxLength={20} hint="Ví dụ: HC" value={values.code} onChange={(v) => set('code', v)} error={errors.code} />
        <div className="sm:col-span-2">
          <TextField label="Tên ca" required maxLength={100} value={values.name} onChange={(v) => set('name', v)} error={errors.name} />
        </div>
      </div>
      <div className="grid gap-4 sm:grid-cols-2">
        <TextField label="Giờ bắt đầu" type="time" required value={values.startTime} onChange={(v) => set('startTime', v)} error={errors.startTime} />
        <TextField label="Giờ kết thúc" type="time" required value={values.endTime} onChange={(v) => set('endTime', v)} error={errors.endTime} hint="Ca không qua nửa đêm" />
        <TextField label="Nghỉ giữa ca (phút)" type="number" required min={0} max={240} value={values.breakMinutes} onChange={(v) => set('breakMinutes', v)} error={errors.breakMinutes} />
        <TextField label="Cho phép trễ (phút)" type="number" required min={0} max={120} value={values.lateGraceMinutes} onChange={(v) => set('lateGraceMinutes', v)} error={errors.lateGraceMinutes}
          hint="Vào trong khoảng này vẫn tính đúng giờ" />
      </div>
      <p className="rounded-md bg-slate-50 px-3 py-2 text-xs text-slate-600">
        Ca áp dụng thứ Hai – thứ Sáu. Công 1 ngày khi vào và ra đủ; trễ + về sớm từ một nửa thời gian làm việc của ca trở lên thì tính 0,5.
        Sửa ca chỉ ảnh hưởng những lần chấm công sau đó.
      </p>
    </div>
  )
}

const int = (v) => (v === '' ? null : Number(v))

export default function ShiftPage() {
  return (
    <CrudPage
      resource="/api/shifts"
      names={{ title: 'Ca làm việc', singular: 'ca làm việc' }}
      description="Giờ làm, nghỉ giữa ca và số phút cho phép trễ. Nhân viên chưa được gán ca dùng ca đầu tiên trong danh mục."
      searchPlaceholder="Tìm theo tên hoặc mã ca…"
      defaultSort="startTime,asc"
      columns={COLUMNS}
      emptyValues={EMPTY}
      toValues={(row) => ({
        code: row.code, name: row.name, startTime: formatTime(row.startTime), endTime: formatTime(row.endTime),
        breakMinutes: String(row.breakMinutes), lateGraceMinutes: String(row.lateGraceMinutes),
      })}
      toPayload={(v) => ({ ...v, breakMinutes: int(v.breakMinutes), lateGraceMinutes: int(v.lateGraceMinutes) })}
      Form={ShiftForm}
      rowLabel={(row) => `${row.name} (${row.code})`}
    />
  )
}
