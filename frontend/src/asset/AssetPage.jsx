import { useCallback, useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import Avatar from '../components/Avatar'
import Button from '../components/Button'
import CrudPage from '../components/CrudPage'
import { SelectField, TextAreaField, TextField } from '../components/Fields'
import Modal from '../components/Modal'
import { ErrorMessage, Loading } from '../components/States'
import { useToast } from '../components/Toast'
import useOptions from '../components/useOptions'
import { errorMessage, http } from '../config/api'
import { formatDate, formatMoney, todayIso } from '../config/format'
import { ASSET_STATUS_LABELS, AssetStatusBadge, RETURN_LABELS } from './AssetParts'

const EMPTY = { code: '', name: '', category: '', serialNo: '', purchaseDate: '', value: '0', status: 'AVAILABLE', note: '' }

function AssetForm({ values, set, errors, row, categories }) {
  const assigned = row?.status === 'ASSIGNED'
  return (
    <div className="space-y-4">
      <div className="grid gap-4 sm:grid-cols-3">
        <TextField label="Mã tài sản" required maxLength={30} value={values.code} onChange={(v) => set('code', v)} error={errors.code} hint="Ví dụ: LT-0012" />
        <div className="sm:col-span-2">
          <TextField label="Tên tài sản" required maxLength={150} value={values.name} onChange={(v) => set('name', v)} error={errors.name} />
        </div>
      </div>
      <div className="grid gap-4 sm:grid-cols-2">
        <TextField label="Loại" required maxLength={50} list="asset-categories" value={values.category} onChange={(v) => set('category', v)} error={errors.category}
          hint="Chọn loại có sẵn hoặc gõ loại mới" />
        <datalist id="asset-categories">{categories.map((c) => <option key={c} value={c} />)}</datalist>
        <TextField label="Số serial" maxLength={100} value={values.serialNo} onChange={(v) => set('serialNo', v)} error={errors.serialNo} />
      </div>
      <div className="grid gap-4 sm:grid-cols-3">
        <TextField label="Ngày mua" type="date" max={todayIso()} value={values.purchaseDate} onChange={(v) => set('purchaseDate', v)} error={errors.purchaseDate} />
        <TextField label="Nguyên giá (₫)" type="number" required min={0} step={100000} value={values.value} onChange={(v) => set('value', v)} error={errors.value} />
        {assigned
          ? <div><p className="text-sm font-medium text-slate-700">Tình trạng</p><p className="mt-2"><AssetStatusBadge status="ASSIGNED" /></p><p className="mt-1 text-xs text-slate-500">Thu hồi để đổi tình trạng</p></div>
          : <SelectField label="Tình trạng" required value={values.status} onChange={(v) => set('status', v)} error={errors.status}
              options={['AVAILABLE', 'BROKEN', 'LOST'].map((s) => ({ value: s, label: ASSET_STATUS_LABELS[s] }))} />}
      </div>
      <TextAreaField label="Ghi chú" maxLength={500} value={values.note} onChange={(v) => set('note', v)} error={errors.note} />
    </div>
  )
}

/** Cấp / thu hồi / lịch sử: các nút trong dòng, mỗi nút mở hộp thoại riêng. */
function AssetActions({ a, onDone }) {
  const { can } = useAuth()
  const toast = useToast()
  // Chỉ tải danh sách nhân viên khi mở hộp thoại cấp (trước đây mỗi dòng đều tải, gây hàng chục request)
  const [mode, setMode] = useState(null) // 'assign' | 'return' | 'history'
  const people = useOptions(mode === 'assign' ? '/api/users' : null)
  const [form, setForm] = useState({})
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')
  const [history, setHistory] = useState(null)

  function open(m) {
    setMode(m)
    setError('')
    setForm(m === 'assign' ? { userId: '', assignedDate: todayIso(), note: '' } : { returnedDate: todayIso(), condition: 'GOOD', note: '' })
    if (m === 'history') {
      setHistory(null)
      http.get(`/api/assets/${a.id}/history`).then((r) => setHistory(r.data)).catch((e) => setError(errorMessage(e)))
    }
  }

  async function submit(event) {
    event.preventDefault()
    setSaving(true)
    setError('')
    try {
      if (mode === 'assign') {
        const { data } = await http.post(`/api/assets/${a.id}/assign`, { ...form, userId: Number(form.userId) })
        toast(`Đã cấp ${a.code} cho ${data.employee.name}.`)
      } else {
        await http.put(`/api/assets/${a.id}/return`, form)
        toast(`Đã thu hồi ${a.code}.`)
      }
      setMode(null)
      onDone()
    } catch (e) {
      setError(errorMessage(e))
    } finally {
      setSaving(false)
    }
  }

  const link = 'rounded px-1.5 py-1 text-sm font-medium text-brand-700 hover:bg-brand-50 focus-visible:outline-2 focus-visible:outline-brand-600'
  const set = (k) => (v) => setForm((f) => ({ ...f, [k]: v }))
  return (
    <span className="flex flex-wrap gap-1 whitespace-nowrap">
      {a.status === 'AVAILABLE' && can('POST', `/api/assets/${a.id}/assign`) && <button type="button" className={link} onClick={() => open('assign')}>Cấp</button>}
      {a.status === 'ASSIGNED' && can('PUT', `/api/assets/${a.id}/return`) && <button type="button" className={link} onClick={() => open('return')}>Thu hồi</button>}
      {can('GET', `/api/assets/${a.id}/history`) && <button type="button" className={link} onClick={() => open('history')}>Lịch sử</button>}

      <Modal open={mode === 'assign' || mode === 'return'} title={`${mode === 'assign' ? 'Cấp' : 'Thu hồi'} ${a.code} – ${a.name}`} onClose={() => setMode(null)} busy={saving}>
        <form onSubmit={submit} className="space-y-4 whitespace-normal">
          {mode === 'assign' ? (
            <>
              <SelectField label="Cấp cho" required placeholder={people.loading ? 'Đang tải…' : '— Chọn nhân viên —'} value={form.userId} onChange={set('userId')}
                options={people.items.filter((u) => u.status !== 'RESIGNED' && (u.employeeCode || u.department)).map((u) => ({ value: String(u.id), label: `${u.name}${u.employeeCode ? ` (${u.employeeCode})` : ''}` }))} />
              <TextField label="Ngày cấp" type="date" required max={todayIso()} min={a.purchaseDate || undefined} value={form.assignedDate} onChange={set('assignedDate')} />
              <TextAreaField label="Ghi chú bàn giao" maxLength={500} value={form.note} onChange={set('note')} hint="Ví dụ: kèm sạc, túi; máy trầy nhẹ ở nắp" />
            </>
          ) : (
            <>
              <p className="text-sm text-slate-600">Đang giao cho <b>{a.holder?.name}</b> từ {formatDate(a.assignedDate)}.</p>
              <TextField label="Ngày thu hồi" type="date" required max={todayIso()} min={a.assignedDate} value={form.returnedDate} onChange={set('returnedDate')} />
              <SelectField label="Tình trạng khi thu hồi" required value={form.condition} onChange={set('condition')}
                options={Object.entries(RETURN_LABELS).map(([value, label]) => ({ value, label }))} />
              {form.condition !== 'GOOD' && (
                <p className="rounded-md bg-amber-50 px-3 py-2 text-xs text-amber-900">
                  Nếu hỏng / mất do lỗi của người lao động, ghi khoản bồi thường ở trang Khen thưởng & vi phạm (khấu trừ vào lương tối đa 30% mỗi tháng).
                </p>
              )}
              <TextAreaField label="Ghi chú" maxLength={300} value={form.note} onChange={set('note')} />
            </>
          )}
          {error && <p role="alert" className="rounded-md bg-red-50 px-3 py-2 text-sm text-red-700">{error}</p>}
          <div className="flex justify-end gap-2">
            <Button variant="secondary" onClick={() => setMode(null)} disabled={saving}>Hủy</Button>
            <Button type="submit" loading={saving} loadingText="Đang lưu…">{mode === 'assign' ? 'Cấp tài sản' : 'Thu hồi'}</Button>
          </div>
        </form>
      </Modal>

      <Modal open={mode === 'history'} title={`Lịch sử cấp phát ${a.code} – ${a.name}`} onClose={() => setMode(null)} size="max-w-2xl">
        <div className="whitespace-normal">
          {error && <ErrorMessage message={error} onRetry={() => open('history')} />}
          {!error && !history && <Loading />}
          {history && history.length === 0 && <p className="text-sm text-slate-500">Tài sản chưa từng được cấp.</p>}
          {history && history.length > 0 && (
            <ol className="divide-y divide-slate-100">
              {history.map((h) => (
                <li key={h.id} className="flex items-start gap-3 py-2.5">
                  <Avatar src={h.employee.avatar} name={h.employee.name} />
                  <div className="min-w-0 flex-1">
                    <p className="text-sm font-medium">{h.employee.name} <span className="font-normal text-slate-500">{h.employee.employeeCode}</span></p>
                    <p className="text-xs text-slate-500">
                      {formatDate(h.assignedDate)} → {h.returnedDate ? `${formatDate(h.returnedDate)} (${RETURN_LABELS[h.returnCondition]})` : 'đang giữ'}
                      {h.assignedBy && ` · cấp bởi ${h.assignedBy.name}`}
                    </p>
                    {h.note && <p className="mt-0.5 text-xs whitespace-pre-line text-slate-600">{h.note}</p>}
                  </div>
                </li>
              ))}
            </ol>
          )}
        </div>
      </Modal>
    </span>
  )
}

/** Tài sản cấp phát: danh mục tài sản, cấp cho nhân viên, thu hồi, lịch sử. */
export default function AssetPage() {
  const [status, setStatus] = useState('')
  const [category, setCategory] = useState('')
  const [version, setVersion] = useState(0)
  const [summary, setSummary] = useState(null)
  const params = useMemo(() => ({ status: status || undefined, category: category || undefined }), [status, category])
  const loadSummary = useCallback(() => {
    http.get('/api/assets/summary').then((r) => setSummary(r.data)).catch(() => setSummary(null))
  }, [])
  useEffect(() => { loadSummary() }, [loadSummary, version])
  const refresh = useCallback(() => setVersion((v) => v + 1), [])
  const categories = useMemo(() => summary?.categories || [], [summary])
  // Giữ cùng một component form khi danh sách loại không đổi để ô nhập không bị vẽ lại
  const Form = useMemo(() => function Form(props) { return <AssetForm {...props} categories={categories} /> }, [categories])

  const columns = useMemo(() => [
    {
      key: 'code', header: 'Tài sản', sortKey: 'code',
      render: (a) => (
        <span className="block min-w-48">
          <span className="font-medium text-slate-900">{a.name}</span>
          <span className="block text-xs text-slate-500">{[a.code, a.category, a.serialNo && `SN ${a.serialNo}`].filter(Boolean).join(' · ')}</span>
        </span>
      ),
    },
    { key: 'status', header: 'Tình trạng', sortKey: 'status', render: (a) => <AssetStatusBadge status={a.status} /> },
    {
      key: 'holder', header: 'Người đang giữ',
      render: (a) => a.holder ? (
        <Link to={`/admin/employees/${a.holder.id}`} className="group flex min-w-40 items-center gap-2 focus-visible:outline-2 focus-visible:outline-brand-600">
          <Avatar src={a.holder.avatar} name={a.holder.name} />
          <span>
            <span className="block text-sm font-medium group-hover:text-brand-700 group-hover:underline">{a.holder.name}</span>
            <span className="block text-xs text-slate-500">Từ {formatDate(a.assignedDate)}</span>
          </span>
        </Link>
      ) : <span className="text-slate-400">—</span>,
    },
    { key: 'value', header: 'Nguyên giá', sortKey: 'value', className: 'text-right tabular-nums whitespace-nowrap', render: (a) => formatMoney(a.value) },
    { key: 'purchaseDate', header: 'Ngày mua', sortKey: 'purchaseDate', className: 'whitespace-nowrap', render: (a) => a.purchaseDate ? formatDate(a.purchaseDate) : '—' },
    { key: 'actions', header: <span className="sr-only">Cấp phát</span>, render: (a) => <AssetActions a={a} onDone={refresh} /> },
  ], [refresh])

  const cards = summary && (
    <dl className="grid grid-cols-2 gap-3 sm:grid-cols-4">
      {[['Tổng tài sản', `${summary.total}`, `${summary.byStatus.AVAILABLE} trong kho · ${summary.byStatus.ASSIGNED} đang cấp`],
        ['Hỏng / mất', `${summary.byStatus.BROKEN} / ${summary.byStatus.LOST}`, null],
        ['Nguyên giá đang dùng', formatMoney(summary.totalValue), 'Trong kho và đang cấp'],
        ['Đang cấp cho nhân viên', formatMoney(summary.assignedValue), null]].map(([label, value, hint]) => (
        <div key={label} className="rounded-lg border border-slate-200 bg-white px-4 py-3 shadow-sm">
          <dt className="text-xs text-slate-500">{label}</dt>
          <dd className="mt-0.5 text-lg font-semibold whitespace-nowrap tabular-nums">{value}</dd>
          {hint && <dd className="text-xs text-slate-500">{hint}</dd>}
        </div>
      ))}
    </dl>
  )

  const select = 'rounded-md border border-slate-300 px-2 py-2 text-sm outline-none focus:border-brand-500 focus:ring-2 focus:ring-brand-200'
  return (
    <CrudPage
      resource="/api/assets"
      names={{ title: 'Tài sản cấp phát', singular: 'tài sản' }}
      description="Danh mục tài sản công ty giao cho nhân viên dùng. Chỉ cấp tài sản trong kho; thu hồi ghi tình trạng (tốt về kho, hỏng, mất). Nhân viên còn giữ tài sản thì chưa cho nghỉ việc được."
      searchPlaceholder="Tìm theo mã, tên, serial, người giữ…"
      defaultSort="code,asc"
      columns={columns}
      emptyValues={EMPTY}
      toValues={(a) => ({ code: a.code, name: a.name, category: a.category, serialNo: a.serialNo || '', purchaseDate: a.purchaseDate || '',
        value: String(a.value), status: a.status, note: a.note || '' })}
      toPayload={(v) => ({ ...v, value: Number(v.value || 0), purchaseDate: v.purchaseDate || null })}
      Form={Form}
      rowLabel={(a) => `${a.code} – ${a.name}`}
      canDelete={(a) => a.status !== 'ASSIGNED'}
      modalSize="max-w-2xl"
      params={params}
      refreshKey={version}
      summary={cards}
      onChanged={loadSummary}
      toolbar={
        <>
          <label className="sr-only" htmlFor="as-status">Tình trạng</label>
          <select id="as-status" value={status} onChange={(e) => setStatus(e.target.value)} className={select}>
            <option value="">Mọi tình trạng</option>
            {Object.entries(ASSET_STATUS_LABELS).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
          </select>
          <label className="sr-only" htmlFor="as-category">Loại</label>
          <select id="as-category" value={category} onChange={(e) => setCategory(e.target.value)} className={select}>
            <option value="">Mọi loại</option>
            {categories.map((c) => <option key={c} value={c}>{c}</option>)}
          </select>
        </>
      }
    />
  )
}
