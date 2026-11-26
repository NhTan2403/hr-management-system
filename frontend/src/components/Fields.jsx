import { useId } from 'react'

const CONTROL =
  'w-full rounded-md border bg-white px-3 py-2 text-sm outline-none transition-colors placeholder:text-slate-400 focus:ring-2 disabled:bg-slate-100 disabled:text-slate-500'
const OK = 'border-slate-300 focus:border-brand-500 focus:ring-brand-200'
const BAD = 'border-red-400 focus:border-red-500 focus:ring-red-200'

/** Khung chung: nhãn, dấu * bắt buộc, gợi ý và lỗi gắn với ô nhập cho trình đọc màn hình. */
function Field({ id, label, required, hint, error, children }) {
  return (
    <div>
      <label htmlFor={id} className="mb-1 block text-sm font-medium text-slate-700">
        {label}
        {required && <span className="text-red-600"> *</span>}
      </label>
      {children}
      {hint && !error && (
        <p id={`${id}-hint`} className="mt-1 text-xs text-slate-500">
          {hint}
        </p>
      )}
      {error && (
        <p id={`${id}-error`} className="mt-1 text-xs text-red-600">
          {error}
        </p>
      )}
    </div>
  )
}

function describedBy(id, hint, error) {
  if (error) return `${id}-error`
  return hint ? `${id}-hint` : undefined
}

export function TextField({ label, value, onChange, error, hint, required, type = 'text', ...props }) {
  const id = useId()
  return (
    <Field id={id} label={label} required={required} hint={hint} error={error}>
      <input
        id={id}
        type={type}
        required={required}
        value={value ?? ''}
        onChange={(e) => onChange(e.target.value)}
        aria-invalid={error ? true : undefined}
        aria-describedby={describedBy(id, hint, error)}
        className={`${CONTROL} ${error ? BAD : OK}`}
        {...props}
      />
    </Field>
  )
}

export function TextAreaField({ label, value, onChange, error, hint, required, rows = 3, ...props }) {
  const id = useId()
  return (
    <Field id={id} label={label} required={required} hint={hint} error={error}>
      <textarea
        id={id}
        rows={rows}
        required={required}
        value={value ?? ''}
        onChange={(e) => onChange(e.target.value)}
        aria-invalid={error ? true : undefined}
        aria-describedby={describedBy(id, hint, error)}
        className={`${CONTROL} ${error ? BAD : OK}`}
        {...props}
      />
    </Field>
  )
}

/** options: [{ value, label }] */
export function SelectField({ label, value, onChange, options, placeholder, error, hint, required, ...props }) {
  const id = useId()
  return (
    <Field id={id} label={label} required={required} hint={hint} error={error}>
      <select
        id={id}
        required={required}
        value={value ?? ''}
        onChange={(e) => onChange(e.target.value)}
        aria-invalid={error ? true : undefined}
        aria-describedby={describedBy(id, hint, error)}
        className={`${CONTROL} ${error ? BAD : OK}`}
        {...props}
      >
        {placeholder !== undefined && <option value="">{placeholder}</option>}
        {options.map((option) => (
          <option key={option.value} value={option.value}>
            {option.label}
          </option>
        ))}
      </select>
    </Field>
  )
}

/** Chọn nhiều bằng ô đánh dấu. values: mảng các value đang chọn. */
export function CheckboxGroup({ legend, options, values, onChange, emptyText = 'Chưa có lựa chọn nào.', columns = 'sm:grid-cols-2' }) {
  const selected = new Set(values)
  function toggle(value) {
    const next = new Set(selected)
    if (next.has(value)) next.delete(value)
    else next.add(value)
    onChange([...next])
  }
  return (
    <fieldset>
      <legend className="mb-1 text-sm font-medium text-slate-700">{legend}</legend>
      {options.length === 0 ? (
        <p className="text-sm text-slate-500">{emptyText}</p>
      ) : (
        <div className={`grid gap-x-4 gap-y-1.5 ${columns}`}>
          {options.map((option) => (
            <label key={option.value} className="flex items-start gap-2 text-sm text-slate-700">
              <input
                type="checkbox"
                checked={selected.has(option.value)}
                onChange={() => toggle(option.value)}
                className="mt-0.5 size-4 rounded border-slate-300 accent-brand-600"
              />
              <span>
                {option.label}
                {option.note && <span className="block text-xs text-slate-500">{option.note}</span>}
              </span>
            </label>
          ))}
        </div>
      )}
    </fieldset>
  )
}
