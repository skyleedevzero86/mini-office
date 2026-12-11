import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { Link } from 'react-router'
import { catalogApi } from '@/api/endpoints'
import type { PersonReviewRow, PersonReviewStatus } from '@/api/types'
import { useToast } from '@/components/Toast'
import { Badge, Card, Empty, ErrorState, Loading } from '@/components/ui'
import { fmtDateTime, posterUrl } from '@/lib/format'
import { useSignedIn } from '@/lib/signedIn'

const tabs: { value: PersonReviewStatus; label: string }[] = [
  { value: 'PENDING', label: '확인할 인물' },
  { value: 'DECIDED', label: '정한 인물' },
]

function TitleLines({ text }: { text: string | null }) {
  if (!text) return <span className="muted">없음</span>
  return <span className="muted">{text.split('\n').join(', ')}</span>
}

function ReviewRow({ row, signedIn, onDecide, busy }: {
  row: PersonReviewRow
  signedIn: boolean
  onDecide: (row: PersonReviewRow, decision: 'SAME' | 'DIFFERENT') => void
  busy: boolean
}) {
  const photo = posterUrl(row.profilePath, 92)
  return (
    <tr>
      <td>
        <strong>{row.legacyName}</strong>
        <div><TitleLines text={row.legacyTitles} /></div>
      </td>
      <td>
        <div className="review-person">
          <div className="cast-photo small" style={photo ? { backgroundImage: `url(${photo})` } : undefined}>{!photo && row.tmdbName.slice(0, 1)}</div>
          <div>
            <Link to={`/people/${row.tmdbKey}`}><strong>{row.tmdbName}</strong></Link>
            {row.tmdbOriginalName && row.tmdbOriginalName !== row.tmdbName && <span className="muted"> {row.tmdbOriginalName}</span>}
            <div><TitleLines text={row.tmdbTitles} /></div>
          </div>
        </div>
      </td>
      <td className="num">{row.sharedTitles > 0 ? <Badge tone="good">{row.sharedTitles}편</Badge> : <span className="muted">없음</span>}</td>
      <td>{row.sameNameCount > 1 ? <Badge tone="warn">{row.sameNameCount}명</Badge> : <span className="muted">없음</span>}</td>
      <td>
        {row.decision ? (
          <>
            <Badge tone={row.decision === 'SAME' ? 'good' : 'plain'}>{row.decision === 'SAME' ? '같은 사람' : '다른 사람'}</Badge>
            <div className="muted">{row.decidedBy} {row.decidedAt ? fmtDateTime(row.decidedAt) : ''}</div>
          </>
        ) : <span className="muted">아직</span>}
      </td>
      <td>
        {signedIn && (
          <div className="btn-row" style={{ justifyContent: 'flex-end' }}>
            {row.decision !== 'SAME' && <button className="btn primary" disabled={busy} onClick={() => onDecide(row, 'SAME')}>같은 사람</button>}
            {row.decision !== 'DIFFERENT' && <button className="btn" disabled={busy} onClick={() => onDecide(row, 'DIFFERENT')}>다른 사람</button>}
          </div>
        )}
      </td>
    </tr>
  )
}

export function PersonReviewPage() {
  const signedIn = useSignedIn()
  const toast = useToast()
  const queryClient = useQueryClient()
  const [status, setStatus] = useState<PersonReviewStatus>('PENDING')
  const reviews = useQuery({ queryKey: ['person-reviews', status], queryFn: () => catalogApi.personReviews(status), enabled: signedIn, retry: false })
  const decide = useMutation({
    mutationFn: ({ row, decision }: { row: PersonReviewRow; decision: 'SAME' | 'DIFFERENT' }) =>
      catalogApi.savePersonMatch({ legacyPersonId: row.legacyPersonId, tmdbPersonId: row.tmdbPersonId, decision }),
    onSuccess: (_, v) => {
      toast.ok(v.decision === 'SAME' ? '같은 사람으로 정했습니다' : '다른 사람으로 정했습니다', `${v.row.legacyName}`)
      queryClient.invalidateQueries({ queryKey: ['person-reviews'] })
    },
    onError: toast.error,
  })

  return (
    <>
      <div className="page-head">
        <div>
          <h1>인물 검토</h1>
          <p>예전 자료에서 이름만으로 만든 인물과 이름이 같은 TMDB 인물을 보고 같은 사람인지 정합니다</p>
        </div>
      </div>
      <div className="category-tabs" role="tablist" aria-label="검토 상태">
        {tabs.map((t) => (
          <button key={t.value} type="button" role="tab" aria-selected={status === t.value} className={status === t.value ? 'on' : ''} onClick={() => setStatus(t.value)}>{t.label}</button>
        ))}
      </div>
      <Card title={status === 'PENDING' ? '확인할 인물' : '정한 인물'}
        sub="같은 사람으로 정하면 예전 인물에 TMDB 인물 번호를 붙입니다. 함께 나온 작품이 많을수록 같은 사람일 가능성이 큽니다">
        {!signedIn ? <Empty>로그인하면 볼 수 있습니다</Empty>
          : reviews.isPending ? <Loading />
          : reviews.isError ? <ErrorState error={reviews.error} onRetry={() => reviews.refetch()} />
          : reviews.data.length === 0 ? <Empty>{status === 'PENDING' ? '확인할 인물이 없습니다' : '아직 정한 인물이 없습니다'}</Empty>
          : (
            <div className="table-wrap">
              <table>
                <thead><tr><th scope="col">예전 자료 인물과 나온 작품</th><th scope="col">TMDB 인물과 나온 작품</th><th scope="col" className="num">함께 나온 작품</th><th scope="col">동명이인</th><th scope="col">결과</th><th scope="col" aria-label="할 일" /></tr></thead>
                <tbody>{reviews.data.map((r) => (
                  <ReviewRow key={`${r.legacyPersonId}-${r.tmdbPersonId}`} row={r} signedIn={signedIn} busy={decide.isPending}
                    onDecide={(row, decision) => decide.mutate({ row, decision })} />
                ))}</tbody>
              </table>
            </div>
          )}
      </Card>
    </>
  )
}
