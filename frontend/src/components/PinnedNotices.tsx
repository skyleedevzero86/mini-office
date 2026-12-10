import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router'
import { noticeApi } from '@/api/endpoints'

export function PinnedNotices() {
  const notices = useQuery({ queryKey: ['notices'], queryFn: () => noticeApi.list(20) })
  const pinned = (notices.data ?? []).filter((n) => n.pinned)
  if (pinned.length === 0) return null
  return (
    <div className="pinned-notices" role="region" aria-label="고정 공지">
      <strong>공지</strong>
      <ul>
        {pinned.map((n) => <li key={n.id}><Link to="/notices">{n.title}</Link></li>)}
      </ul>
      <Link to="/notices" className="muted">전체 보기</Link>
    </div>
  )
}
