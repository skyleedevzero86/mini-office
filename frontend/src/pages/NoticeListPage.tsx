import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { noticeApi } from '@/api/endpoints'
import { Badge, Card, Empty, ErrorState, Loading } from '@/components/ui'
import { fmtDateTime } from '@/lib/format'

function NoticeFiles({ noticeId }: { noticeId: number }) {
  const files = useQuery({ queryKey: ['notice-files', noticeId], queryFn: () => noticeApi.files(noticeId) })
  if (!files.data || files.data.length === 0) return null
  return (
    <ul className="notice-files" aria-label="첨부 파일">
      {files.data.map((f) => (
        <li key={f.id}>{f.downloadUrl ? <a href={f.downloadUrl} target="_blank" rel="noreferrer">{f.fileName}</a> : f.fileName}</li>
      ))}
    </ul>
  )
}

export function NoticeListPage() {
  const notices = useQuery({ queryKey: ['notices'], queryFn: () => noticeApi.list(20) })
  const [openId, setOpenId] = useState<number | null>(null)

  if (notices.isError) return <ErrorState error={notices.error} onRetry={() => notices.refetch()} />

  return (
    <>
      <div className="page-head">
        <div>
          <h1>공지사항</h1>
          <p>관리자가 올린 안내입니다 · 맨 위 고정 공지가 먼저 나옵니다 · 제목을 누르면 본문이 열립니다</p>
        </div>
      </div>
      <Card>
        {notices.isPending ? <Loading /> : (notices.data ?? []).length === 0 ? <Empty>공지가 없습니다</Empty> : (
          <ul className="notice-list">
            {(notices.data ?? []).map((n) => (
              <li key={n.id} className={n.pinned ? 'pinned' : ''}>
                <button className="notice-title" aria-expanded={openId === n.id} onClick={() => setOpenId(openId === n.id ? null : n.id)}>
                  {n.pinned && <Badge tone="info">고정</Badge>}
                  <span>{n.title}</span>
                  <span className="muted">{fmtDateTime(n.createdAt)}</span>
                </button>
                {openId === n.id && (
                  <>
                    <p className="notice-body">{n.body}</p>
                    <NoticeFiles noticeId={n.id} />
                  </>
                )}
              </li>
            ))}
          </ul>
        )}
      </Card>
    </>
  )
}
