import { useState } from 'react'

/** Màu dãy số theo thứ tự cố định (bảng màu đã kiểm định cho người mù màu): 1 xanh, 2 cam. */
export const SERIES = ['#2a78d6', '#eb6834']

/**
 * Biểu đồ cột đứng (một hoặc nhiều dãy số, cột cạnh nhau). data: [{ label, ...values }];
 * series: [{ key, name }]; format(v): chữ hiện trong tooltip. Rê chuột / chạm vào cột để xem số.
 */
export function ColumnChart({ data, series, format = (v) => v, height = 220, ariaLabel }) {
  const [hover, setHover] = useState(null)
  const W = 640
  const pad = { l: 8, r: 8, t: 12, b: 28 }
  const max = Math.max(1, ...data.flatMap((d) => series.map((s) => d[s.key] || 0)))
  const band = (W - pad.l - pad.r) / Math.max(data.length, 1)
  const gap = 2
  const barW = Math.min(36, (band * 0.7 - gap * (series.length - 1)) / series.length)
  const y = (v) => pad.t + (1 - v / max) * (height - pad.t - pad.b)
  const ticks = [0, max / 2, max]
  return (
    <figure className="space-y-2">
      {series.length > 1 && (
        <figcaption className="flex flex-wrap gap-4 text-xs text-slate-600">
          {series.map((s, i) => (
            <span key={s.key} className="flex items-center gap-1.5">
              <span className="size-2.5 rounded-sm" style={{ background: SERIES[i] }} aria-hidden="true" />{s.name}
            </span>
          ))}
        </figcaption>
      )}
      <div className="relative">
        <svg viewBox={`0 0 ${W} ${height}`} className="w-full" role="img" aria-label={ariaLabel}>
          {ticks.map((t) => <line key={t} x1={pad.l} x2={W - pad.r} y1={y(t)} y2={y(t)} className="stroke-slate-200" />)}
          {data.map((d, i) => {
            const x0 = pad.l + band * i + (band - (barW * series.length + gap * (series.length - 1))) / 2
            return (
              <g key={d.label} onMouseEnter={() => setHover(i)} onMouseLeave={() => setHover(null)} onFocus={() => setHover(i)} onBlur={() => setHover(null)} tabIndex={0}
                aria-label={`${d.label}: ${series.map((s) => `${s.name} ${format(d[s.key] || 0)}`).join(', ')}`} className="outline-none">
                <rect x={pad.l + band * i} y={pad.t} width={band} height={height - pad.t - pad.b} className={hover === i ? 'fill-slate-100' : 'fill-transparent'} />
                {series.map((s, k) => {
                  const v = d[s.key] || 0
                  const top = y(v)
                  const h = Math.max(0, height - pad.b - top)
                  const r = Math.min(4, h, barW / 2)
                  const x = x0 + k * (barW + gap)
                  return h > 0 && (
                    <path key={s.key} fill={SERIES[k]}
                      d={`M${x},${height - pad.b} V${top + r} Q${x},${top} ${x + r},${top} H${x + barW - r} Q${x + barW},${top} ${x + barW},${top + r} V${height - pad.b} Z`} />
                  )
                })}
                <text x={pad.l + band * i + band / 2} y={height - 10} textAnchor="middle" className="fill-slate-500 text-[11px]">{d.label}</text>
              </g>
            )
          })}
          <line x1={pad.l} x2={W - pad.r} y1={height - pad.b} y2={height - pad.b} className="stroke-slate-300" />
        </svg>
        {hover !== null && (
          <div role="status" className="pointer-events-none absolute top-1 right-1 rounded-md border border-slate-200 bg-white px-3 py-2 text-xs shadow-md">
            <p className="font-semibold text-slate-800">{data[hover].label}</p>
            {series.map((s, k) => (
              <p key={s.key} className="flex items-center gap-1.5 text-slate-700">
                <span className="size-2 rounded-sm" style={{ background: SERIES[k] }} aria-hidden="true" />{s.name}: <b className="tabular-nums">{format(data[hover][s.key] || 0)}</b>
              </p>
            ))}
          </div>
        )}
      </div>
    </figure>
  )
}

/** Thanh ngang một màu (cơ cấu theo nhóm): nhãn, thanh, số người và tỷ lệ. */
export function BarList({ items, total, unit = 'người', format = (v) => v }) {
  const max = Math.max(1, ...items.map((i) => i.count))
  return (
    <ul className="space-y-2">
      {items.map((i) => (
        <li key={i.label} className="grid grid-cols-[minmax(7rem,12rem)_1fr_auto] items-center gap-3 text-sm" title={`${i.label}: ${format(i.count)} ${unit}`}>
          <span className="truncate text-slate-700">{i.label}</span>
          <span className="h-3 rounded-r bg-slate-100">
            <span className="block h-3 rounded-r" style={{ width: `${(i.count / max) * 100}%`, background: SERIES[0] }} />
          </span>
          <span className="min-w-20 text-right whitespace-nowrap text-slate-700 tabular-nums">{format(i.count)}{total ? <span className="text-xs text-slate-500"> · {Math.round((i.count / total) * 100)}%</span> : ''}</span>
        </li>
      ))}
    </ul>
  )
}
