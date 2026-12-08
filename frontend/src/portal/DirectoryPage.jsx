import { useCallback, useEffect, useRef, useState } from 'react'
import Avatar from '../components/Avatar'
import { Pagination } from '../components/DataTable'
import { EmptyState, ErrorMessage, Loading } from '../components/States'
import useOptions from '../components/useOptions'
import { errorMessage, http } from '../config/api'

/** Danh bạ đồng nghiệp đang làm việc: tìm theo tên / email / số điện thoại, lọc theo phòng ban. */
export default function DirectoryPage() {
  const departments = useOptions('/api/departments')
  const [search, setSearch] = useState('')
  const [keyword, setKeyword] = useState('')
  const [departmentId, setDepartmentId] = useState('')
  const [page, setPage] = useState(1)
  const [data, setData] = useState(null)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)
  const requestId = useRef(0)

  const load = useCallback(async () => {
    const id = ++requestId.current
    setLoading(true)
    setError('')
    try {
      const params = { page, size: 12, sort: 'name,asc' }
      if (keyword) params.keyword = keyword
      if (departmentId) params.departmentId = departmentId
      const response = await http.get('/api/directory', { params })
      if (id === requestId.current) setData(response.data)
    } catch (e) {
      if (id === requestId.current) setError(errorMessage(e))
    } finally {
      if (id === requestId.current) setLoading(false)
    }
  }, [page, keyword, departmentId])

  useEffect(() => {
    load()
  }, [load])

  useEffect(() => {
    const timer = setTimeout(() => {
      setKeyword(search.trim())
      setPage(1)
    }, 350)
    return () => clearTimeout(timer)
  }, [search])

  return (
    <div className="space-y-4">
      <div>
        <h1 className="text-xl font-semibold">Danh bạ nhân viên</h1>
        <p className="mt-0.5 text-sm text-slate-500">Thông tin liên hệ của đồng nghiệp đang làm việc.</p>
      </div>
      <div className="flex flex-wrap gap-3">
        <label className="sr-only" htmlFor="directory-search">Tìm kiếm</label>
        <input id="directory-search" type="search" value={search} onChange={(e) => setSearch(e.target.value)} placeholder="Tìm theo tên, email, số điện thoại…" className="w-full rounded-md border border-slate-300 bg-white px-3 py-2 text-sm outline-none focus:border-brand-500 focus:ring-2 focus:ring-brand-200 sm:max-w-xs" />
        <label className="sr-only" htmlFor="directory-dept">Phòng ban</label>
        <select id="directory-dept" value={departmentId} onChange={(e) => { setDepartmentId(e.target.value); setPage(1) }} className="w-full rounded-md border border-slate-300 bg-white px-2.5 py-2 text-sm outline-none focus:border-brand-500 focus:ring-2 focus:ring-brand-200 sm:w-60">
          <option value="">Tất cả phòng ban</option>
          {departments.items.map((d) => <option key={d.id} value={d.id}>{d.name}</option>)}
        </select>
      </div>
      {error && <ErrorMessage message={error} onRetry={load} />}
      {!error && !data && <Loading />}
      {data && data.result.length === 0 && (
        <div className="rounded-lg border border-slate-200 bg-white">
          <EmptyState title="Không tìm thấy đồng nghiệp nào" description={keyword || departmentId ? 'Thử đổi từ khóa hoặc phòng ban.' : undefined} />
        </div>
      )}
      {data && data.result.length > 0 && (
        <>
          <ul className={`grid gap-3 sm:grid-cols-2 lg:grid-cols-3 ${loading ? 'opacity-60' : ''}`} aria-busy={loading}>
            {data.result.map((p) => (
              <li key={p.id} className="flex gap-3 rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
                <Avatar src={p.avatar} name={p.name} size="size-12" />
                <div className="min-w-0">
                  <p className="truncate font-semibold">{p.name}</p>
                  <p className="truncate text-sm text-slate-600">{p.position?.name || '—'}</p>
                  <p className="truncate text-xs text-slate-500">{p.department?.name || 'Chưa xếp phòng'}</p>
                  <p className="mt-2 truncate text-sm"><a href={`mailto:${p.email}`} className="text-brand-700 hover:underline">{p.email}</a></p>
                  {p.phone && <p className="text-sm"><a href={`tel:${p.phone.replace(/\s/g, '')}`} className="text-slate-700 hover:underline">{p.phone}</a></p>}
                </div>
              </li>
            ))}
          </ul>
          <div className="rounded-lg border border-slate-200 bg-white">
            <Pagination meta={data.meta} onPageChange={setPage} disabled={loading} />
          </div>
        </>
      )}
    </div>
  )
}
