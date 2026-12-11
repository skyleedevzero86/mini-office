import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router'
import { catalogApi } from '@/api/endpoints'
import type { DuplicateTitleRow } from '@/api/types'
import { Badge, Card, Empty, ErrorState, Loading } from '@/components/ui'
import { useSignedIn } from '@/lib/signedIn'

const reasonLabel: Record<DuplicateTitleRow['reason'], string> = {
  ORIGINAL_TITLE: '원래 제목이 같음',
  KOREAN_TITLE: '한국어 제목만 같음',
}

function TitleCell({ id, original, korean, date, tmdbId }: { id: number; original: string; korean: string | null; date: string | null; tmdbId: string | null }) {
  return (
    <div>
      <Link to={`/titles/${id}`}><strong>{korean ?? original}</strong></Link>
      {korean && korean !== original && <span className="muted"> {original}</span>}
      <div className="muted">{[`${id}번`, date?.slice(0, 4), tmdbId ? `TMDB ${tmdbId}` : 'TMDB 없음'].filter(Boolean).join(' · ')}</div>
    </div>
  )
}

export function DuplicateTitlePage() {
  const signedIn = useSignedIn()
  const rows = useQuery({ queryKey: ['duplicate-titles'], queryFn: () => catalogApi.duplicateTitles(100), enabled: signedIn, retry: false })

  return (
    <>
      <div className="page-head">
        <div>
          <h1>중복일 수 있는 작품</h1>
          <p>종류가 같고 제목이 같으며 공개 연도가 한 해 안쪽인 작품 두 편을 짝지어 보여 줍니다 · 합치거나 지우지는 않습니다</p>
        </div>
      </div>
      <Card title="중복 후보" sub="두 작품을 열어 보고 같은 작품이면 담당자에게 알려 주세요">
        {!signedIn ? <Empty>로그인하면 볼 수 있습니다</Empty>
          : rows.isPending ? <Loading />
          : rows.isError ? <ErrorState error={rows.error} onRetry={() => rows.refetch()} />
          : rows.data.length === 0 ? <Empty>중복일 수 있는 작품이 없습니다</Empty>
          : (
            <div className="table-wrap">
              <table>
                <thead><tr><th scope="col">작품</th><th scope="col">겹치는 작품</th><th scope="col">종류</th><th scope="col">까닭</th></tr></thead>
                <tbody>{rows.data.map((r) => (
                  <tr key={`${r.leftTitleId}-${r.rightTitleId}`}>
                    <td><TitleCell id={r.leftTitleId} original={r.leftOriginalTitle} korean={r.leftKoTitle} date={r.leftReleaseDate} tmdbId={r.leftTmdbId} /></td>
                    <td><TitleCell id={r.rightTitleId} original={r.rightOriginalTitle} korean={r.rightKoTitle} date={r.rightReleaseDate} tmdbId={r.rightTmdbId} /></td>
                    <td>{r.titleType === 'SERIES' ? '시리즈' : '영화'}</td>
                    <td><Badge tone={r.reason === 'ORIGINAL_TITLE' ? 'warn' : 'plain'}>{reasonLabel[r.reason]}</Badge></td>
                  </tr>
                ))}</tbody>
              </table>
            </div>
          )}
      </Card>
    </>
  )
}
