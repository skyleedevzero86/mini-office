import { useQuery } from '@tanstack/react-query'
import { useCallback, useState } from 'react'
import { Link, useParams } from 'react-router'
import { exploreApi, type ExploreVideo } from '@/api/explore'
import { EpisodeBrowser, PeopleRow, PosterRow, Section, TrailerModal, VideoRow, bestVideo } from '@/components/Explore'
import { ErrorState, Loading } from '@/components/ui'

const statusLabel: Record<string, string> = {
  'Returning Series': '방영 중',
  Ended: '완결',
  Canceled: '중단',
  'In Production': '제작 중',
  Released: '공개',
  'Post Production': '후반 작업 중',
  Planned: '제작 예정',
}

export function TmdbTitlePage() {
  const params = useParams()
  const kind = params.kind === 'tv' ? 'tv' : 'movie'
  const tmdbId = Number(params.tmdbId)
  const [playing, setPlaying] = useState<ExploreVideo | null>(null)
  const [reviewOpen, setReviewOpen] = useState<number | null>(null)
  const closeTrailer = useCallback(() => setPlaying(null), [])
  const detail = useQuery({
    queryKey: ['explore-title', kind, tmdbId],
    queryFn: () => exploreApi.title(kind, tmdbId),
    enabled: Number.isFinite(tmdbId),
    retry: false,
    staleTime: 600_000,
  })

  if (detail.isPending) return <Loading />
  if (detail.isError) return <ErrorState error={detail.error} onRetry={() => detail.refetch()} />
  const d = detail.data
  const trailer = bestVideo(d.videos)
  const seasonCount = d.seasons.filter((s) => s.seasonNo > 0).length
  const chips = [
    d.certification ? (/^\d+$/.test(d.certification) ? `${d.certification}세 이상` : d.certification) : null,
    d.status ? statusLabel[d.status] ?? d.status : null,
    kind === 'tv' ? '시리즈' : '영화',
    ...d.genres.slice(0, 3),
    d.companies[0] ?? null,
    d.date ? `${d.date.slice(0, 4)}년` : null,
    seasonCount > 0 ? `시즌 ${seasonCount}개` : null,
    d.runtime ? `${d.runtime}분` : null,
  ].filter((v): v is string => !!v)
  const makers = d.makers.filter((m) => m.role !== '각본')

  return (
    <>
      <button type="button" className="back-link link-btn" onClick={() => history.back()}>← 뒤로</button>

      <section className="title-hero">
        {(d.backdropUrl ?? d.posterUrl) && <div className="title-hero-bg" style={{ backgroundImage: `url(${d.backdropUrl ?? d.posterUrl})` }} aria-hidden />}
        <div className="title-hero-body">
          <div className="title-hero-text">
            <h1 className="title-hero-name">{d.title}</h1>
            {d.tagline && <div className="hero-tagline">{d.tagline}</div>}
            <div className="detail-chips">
              {chips.map((c) => <span key={c} className="detail-chip">{c}</span>)}
              {d.voteAverage != null && <span className="detail-chip">★ {d.voteAverage.toFixed(1)}</span>}
            </div>
            <div className="title-hero-actions">
              {trailer && <button type="button" className="detail-play" onClick={() => setPlaying(trailer)}>▶ 예고편 보기</button>}
              {d.homepage && <a href={d.homepage} target="_blank" rel="noreferrer" className="detail-ghost">공식 홈페이지</a>}
            </div>
            <dl className="detail-people">
              {makers.length > 0 && (
                <div><dt>{kind === 'tv' ? '만든 사람' : '감독'}</dt><dd>{makers.slice(0, 3).map((m, i) => <span key={m.tmdbId}>{i > 0 && ', '}<Link to={`/people/${m.tmdbId}`}>{m.name}</Link></span>)}</dd></div>
              )}
              {d.cast.length > 0 && (
                <div><dt>출연</dt><dd>{d.cast.slice(0, 4).map((m, i) => <span key={m.tmdbId}>{i > 0 && ', '}<Link to={`/people/${m.tmdbId}`}>{m.name}</Link></span>)}</dd></div>
              )}
            </dl>
            {d.overview && <p className="info-overview">{d.overview}</p>}
          </div>
          {d.posterUrl && <img className="title-hero-poster" src={d.posterUrl} alt={`${d.title} 포스터`} />}
        </div>
      </section>

      {kind === 'tv' && <EpisodeBrowser tmdbId={d.tmdbId} seasons={d.seasons} fallbackVideo={trailer} />}

      <VideoRow videos={d.videos} onPlay={setPlaying} />

      <PeopleRow title="출연" people={d.cast} />
      <PeopleRow title="제작진" people={d.makers} />

      {d.providers.length > 0 && (
        <Section title="볼 수 있는 곳" sub="한국 기준">
          <div className="provider-list">
            {d.providers.map((p) => (
              <a key={`${p.name}-${p.method}`} href={d.providerLink ?? undefined} target="_blank" rel="noreferrer" className="provider-item">
                {p.logoUrl && <img src={p.logoUrl} alt="" />}
                <span><b>{p.name}</b><em>{p.method}</em></span>
              </a>
            ))}
          </div>
        </Section>
      )}

      <PosterRow title={d.collectionName ?? '같은 시리즈 영화'} sub="묶음" items={d.collection.filter((c) => c.tmdbId !== d.tmdbId)} />
      <PosterRow title="비슷한 콘텐츠" items={d.similar} />
      <PosterRow title="이 작품을 본 사람들이 좋아한 작품" items={d.recommendations} />

      {d.keywords.length > 0 && (
        <Section title="키워드">
          <div className="keyword-list">{d.keywords.map((k) => <span key={k}>#{k}</span>)}</div>
        </Section>
      )}

      {d.reviews.length > 0 && (
        <Section title="리뷰" sub="TMDB 사용자">
          <div className="review-list">
            {d.reviews.map((r, i) => (
              <article key={`${r.author}-${i}`} className="review-card">
                <div className="review-head"><b>{r.author}</b>{r.rating != null && <span>★ {r.rating}</span>}<span className="muted">{r.createdAt}</span></div>
                <p className={reviewOpen === i ? '' : 'clamp3'}>{r.content}</p>
                <button type="button" className="link-btn" onClick={() => setReviewOpen(reviewOpen === i ? null : i)}>{reviewOpen === i ? '접기' : '더보기'}</button>
              </article>
            ))}
          </div>
        </Section>
      )}

      <div className="source-note"><a href={d.tmdbUrl} target="_blank" rel="noreferrer">TMDB에서 보기</a></div>

      <TrailerModal video={playing} onClose={closeTrailer} />
    </>
  )
}
