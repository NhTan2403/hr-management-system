import Button from './Button'
import { EmptyState, ErrorMessage, Loading } from './States'

/**
 * Bảng dữ liệu dùng chung, tự lo đủ 3 trạng thái: đang tải, lỗi, không có dữ liệu.
 * columns: [{ key, header, render?(row), sortKey?, className? }]
 * sort: "truong,asc" | "truong,desc" — bấm tiêu đề cột có sortKey để đổi.
 */
export default function DataTable({ columns, rows, rowKey = 'id', loading, error, onRetry, empty, sort, onSortChange, caption }) {
  const [sortField, sortDirection] = (sort || '').split(',')

  function toggleSort(key) {
    onSortChange(`${key},${sortField === key && sortDirection === 'asc' ? 'desc' : 'asc'}`)
  }

  if (error && !rows.length) {
    return (
      <div className="p-4">
        <ErrorMessage message={error} onRetry={onRetry} />
      </div>
    )
  }
  if (loading && !rows.length) return <Loading />
  if (!rows.length) return empty || <EmptyState title="Không có dữ liệu" />

  return (
    <div>
      {error && (
        <div className="p-4 pb-0">
          <ErrorMessage message={error} onRetry={onRetry} />
        </div>
      )}
      {/* relative: nhãn sr-only (position absolute) trong bảng phải nằm trong khung cuộn, nếu không cả trang bị cuộn ngang */}
      <div className={`relative overflow-x-auto transition-opacity ${loading ? 'opacity-60' : ''}`} aria-busy={loading}>
        <table className="w-full text-left text-sm">
          {caption && <caption className="sr-only">{caption}</caption>}
          <thead className="border-b border-slate-200 bg-slate-50 text-slate-600">
            <tr>
              {columns.map((column) => {
                const active = column.sortKey && sortField === column.sortKey
                return (
                  <th
                    key={column.key}
                    scope="col"
                    aria-sort={active ? (sortDirection === 'asc' ? 'ascending' : 'descending') : undefined}
                    className={`px-4 py-3 font-medium whitespace-nowrap ${column.className || ''}`}
                  >
                    {column.sortKey ? (
                      <button type="button" onClick={() => toggleSort(column.sortKey)} className="inline-flex items-center gap-1 rounded hover:text-slate-900 focus-visible:outline-2 focus-visible:outline-brand-600">
                        {column.header}
                        <span aria-hidden="true" className={active ? 'text-brand-600' : 'text-slate-300'}>
                          {active && sortDirection === 'desc' ? '↓' : '↑'}
                        </span>
                      </button>
                    ) : (
                      column.header
                    )}
                  </th>
                )
              })}
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {rows.map((row) => (
              <tr key={row[rowKey]} className="hover:bg-slate-50">
                {columns.map((column) => (
                  <td key={column.key} className={`px-4 py-3 align-middle ${column.className || ''}`}>
                    {column.render ? column.render(row) : (row[column.key] ?? '—')}
                  </td>
                ))}
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  )
}

/** meta: { page, pageSize, pages, total } đúng như backend trả về. */
export function Pagination({ meta, onPageChange, disabled }) {
  if (!meta || meta.total === 0) return null
  const from = (meta.page - 1) * meta.pageSize + 1
  const to = Math.min(meta.page * meta.pageSize, meta.total)
  return (
    <nav aria-label="Phân trang" className="flex flex-wrap items-center justify-between gap-3 border-t border-slate-200 px-4 py-3 text-sm text-slate-600">
      <span>
        {from}–{to} trong tổng số {meta.total}
      </span>
      <div className="flex items-center gap-2">
        <Button variant="secondary" size="sm" disabled={disabled || meta.page <= 1} onClick={() => onPageChange(meta.page - 1)}>
          Trước
        </Button>
        <span aria-current="page">
          Trang {meta.page}/{Math.max(meta.pages, 1)}
        </span>
        <Button variant="secondary" size="sm" disabled={disabled || meta.page >= meta.pages} onClick={() => onPageChange(meta.page + 1)}>
          Sau
        </Button>
      </div>
    </nav>
  )
}
