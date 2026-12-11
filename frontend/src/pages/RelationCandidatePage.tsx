import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router'
import { tmdbApi } from '@/api/endpoints'
import { Carousel } from '@/components/Carousel'
import { Card, Empty, Loading } from '@/components/ui'
import { posterUrl } from '@/lib/format'
import { useSignedIn } from '@/lib/signedIn'

function RelationCandidateCard() {
  const candidates = useQuery({ queryKey: ['relation-candidates'], queryFn: () => tmdbApi.relationCandidates(60), retry: false })
  const rows = candidates.data ?? []
  return (
    <Card title="등록 후보 작품" sub="우리 작품의 비슷한 작품과 추천 작품 가운데 아직 우리 작품에 없는 작품입니다. 많이 가리킨 순서입니다">
      {candidates.isPending ? <Loading /> : candidates.isError ? <Empty>등록 후보를 불러오지 못했습니다</Empty> : rows.length === 0 ? <Empty>저장한 관계가 없습니다. 모니터링 화면에서 출연진과 관계 받기를 먼저 해 주세요</Empty> : (
        <Carousel className="similar-strip">
          {rows.map((r) => {
            const img = posterUrl(r.posterPath, 185)
            return (
              <Link key={`${r.targetKind}-${r.targetTmdbId}`} to={`/explore/${r.targetKind === 'TV' ? 'tv' : 'movie'}/${r.targetTmdbId}`} className="similar-item" title={r.referencedBy.split('\n').join(', ')}>
                <div className="similar-poster">{img ? <img src={img} alt="" loading="lazy" /> : <span>{r.targetTitle.slice(0, 1)}</span>}</div>
                <div className="similar-name">{r.targetTitle}</div>
                <div className="similar-sub">{[r.targetKind === 'TV' ? '시리즈' : '영화', r.releaseDate?.slice(0, 4), `${r.referenceCount}편이 가리킴`].filter(Boolean).join(' · ')}</div>
              </Link>
            )
          })}
        </Carousel>
      )}
    </Card>
  )
}

export function RelationCandidatePage() {
  const signedIn = useSignedIn()
  return (
    <>
      <div className="page-head">
        <div>
          <h1>등록 후보 작품</h1>
          <p>TMDB가 알려 준 비슷한 작품과 추천 작품 가운데 우리에게 없는 작품을 모아 새로 등록할 작품을 고릅니다</p>
        </div>
      </div>
      {signedIn ? <RelationCandidateCard /> : <Card title="등록 후보 작품"><Empty>로그인하면 볼 수 있습니다</Empty></Card>}
    </>
  )
}
