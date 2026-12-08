import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import Avatar from '../components/Avatar'
import Button from '../components/Button'
import { EmptyState, ErrorMessage, Loading } from '../components/States'
import { errorMessage, http } from '../config/api'

function count(node) {
  return node.employeeCount + node.children.reduce((sum, child) => sum + count(child), 0)
}

/** Một phòng ban: thẻ thông tin + các phòng con thụt vào, có đường nối. */
function Node({ node, level, expanded, toggle, linkToEmployees }) {
  const open = expanded.has(node.id)
  const total = count(node)
  return (
    <li className={level ? 'relative pl-6 before:absolute before:top-0 before:left-2 before:h-full before:border-l before:border-slate-200 last:before:h-7' : ''}>
      {level > 0 && <span aria-hidden="true" className="absolute top-7 left-2 w-4 border-t border-slate-200" />}
      <div className="my-2 flex flex-wrap items-center gap-3 rounded-lg border border-slate-200 bg-white p-3 shadow-sm">
        {node.children.length > 0 ? (
          <button
            type="button"
            onClick={() => toggle(node.id)}
            aria-expanded={open}
            aria-label={open ? `Thu gọn ${node.name}` : `Mở ${node.name}`}
            className="inline-flex size-7 items-center justify-center rounded-md border border-slate-200 text-slate-500 hover:bg-slate-100 focus-visible:outline-2 focus-visible:outline-brand-600"
          >
            {open ? '−' : '+'}
          </button>
        ) : (
          <span className="size-7" aria-hidden="true" />
        )}
        <div className="min-w-40 flex-1">
          <p className="font-semibold">{node.name}</p>
          <p className="text-xs text-slate-500">
            {node.code} · {node.employeeCount} người{node.children.length > 0 && ` · cả khối ${total} người`}
          </p>
        </div>
        {node.manager ? (
          <div className="flex items-center gap-2 text-sm">
            <Avatar src={node.manager.avatar} name={node.manager.name} />
            <span>
              <span className="block font-medium">{node.manager.name}</span>
              <span className="block text-xs text-slate-500">{node.manager.position || 'Trưởng phòng'}</span>
            </span>
          </div>
        ) : (
          <span className="text-sm text-slate-400">Chưa có trưởng phòng</span>
        )}
        {linkToEmployees && (
          <Link to={`/admin/employees?departmentId=${node.id}`} className="text-sm font-medium text-brand-700 hover:underline">
            Xem nhân sự →
          </Link>
        )}
      </div>
      {open && node.children.length > 0 && (
        <ul>
          {node.children.map((child) => (
            <Node key={child.id} node={child} level={level + 1} expanded={expanded} toggle={toggle} linkToEmployees={linkToEmployees} />
          ))}
        </ul>
      )}
    </li>
  )
}

function allIds(nodes) {
  return nodes.flatMap((n) => [n.id, ...allIds(n.children)])
}

/** Sơ đồ tổ chức dạng cây, dùng cho cả giao diện nhân viên và quản trị. */
export default function OrgChartPage() {
  const { can } = useAuth()
  const [tree, setTree] = useState(null)
  const [error, setError] = useState('')
  const [expanded, setExpanded] = useState(new Set())

  const load = useCallback(async () => {
    setError('')
    try {
      const data = (await http.get('/api/departments/tree')).data
      setTree(data)
      setExpanded(new Set(allIds(data)))
    } catch (e) {
      setError(errorMessage(e))
    }
  }, [])

  useEffect(() => {
    load()
  }, [load])

  const toggle = (id) =>
    setExpanded((current) => {
      const next = new Set(current)
      if (next.has(id)) next.delete(id)
      else next.add(id)
      return next
    })

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 className="text-xl font-semibold">Sơ đồ tổ chức</h1>
          <p className="mt-0.5 text-sm text-slate-500">Phòng ban, phòng con và trưởng phòng.</p>
        </div>
        {tree?.length > 0 && (
          <div className="flex gap-2">
            <Button variant="secondary" size="sm" onClick={() => setExpanded(new Set(allIds(tree)))}>Mở tất cả</Button>
            <Button variant="secondary" size="sm" onClick={() => setExpanded(new Set())}>Thu gọn</Button>
          </div>
        )}
      </div>
      {error && <ErrorMessage message={error} onRetry={load} />}
      {!error && tree === null && <Loading />}
      {tree?.length === 0 && (
        <div className="rounded-lg border border-slate-200 bg-white">
          <EmptyState title="Chưa có phòng ban nào" description="Phòng nhân sự tạo phòng ban ở trang Phòng ban." />
        </div>
      )}
      {tree?.length > 0 && (
        <ul aria-label="Sơ đồ tổ chức">
          {tree.map((node) => (
            <Node key={node.id} node={node} level={0} expanded={expanded} toggle={toggle} linkToEmployees={can('GET', '/api/users')} />
          ))}
        </ul>
      )}
    </div>
  )
}
