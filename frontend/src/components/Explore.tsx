import { useQuery } from '@tanstack/react-query'
import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router'
import { exploreApi, type ExploreCard, type ExploreEpisode, type ExplorePerson, type ExploreSeason, type ExploreVideo } from '@/api/explore'
import { Carousel } from '@/components/Carousel'

const dotDate = (value: string | null | undefined) => (value ? value.replaceAll('-', '.') : null)

export function cardLink(card: Pick<ExploreCard, 'kind' | 'tmdbId' | 'internalTitleId'>) {
  if (card.kind === 'person') return `/people/${card.tmdbId}`
  return card.internalTitleId != null ? `/titles/${card.internalTitleId}` : `/explore/${card.kind}/${card.tmdbId}`
}

export function bestVideo(videos: ExploreVideo[]) {
  return videos.find((v) => v.type === 'Trailer') ?? videos.find((v) => v.type === 'Teaser') ?? videos[0] ?? null
}

export function TrailerModal({ video, onClose }: { video: ExploreVideo | null; onClose: () => void }) {
  useEffect(() => {
    if (!video) return
    const onKey = (e: KeyboardEvent) => { if (e.key === 'Escape') onClose() }
    document.addEventListener('keydown', onKey)
    const overflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    return () => {
      document.removeEventListener('keydown', onKey)
      document.body.style.overflow = overflow
    }
  }, [video, onClose])
  if (!video) return null
  return (
    <div className="trailer-backdrop" role="dialog" aria-modal="true" aria-label={video.name} onClick={onClose}>
      <div className="trailer-box" onClick={(e) => e.stopPropagation()}>
        <div className="trailer-head">
          <b>{video.name}</b>
          <button type="button" className="trailer-close" onClick={onClose} aria-label="닫기">✕</button>
        </div>
        <div className="trailer-frame">
          <iframe
            src={`https://www.youtube-nocookie.com/embed/${video.youtubeKey}?autoplay=1&rel=0`}
            title={video.name}
            allow="autoplay; encrypted-media; picture-in-picture; fullscreen"
            allowFullScreen
          />
        </div>
      </div>
    </div>
  )
}

export function Section({ title, sub, children }: { title: string; sub?: string | null; children: React.ReactNode }) {
  return (
    <section className="detail-section">
      <h2 className="detail-title">{title}{sub && <span className="muted">{sub}</span>}</h2>
      {children}
    </section>
  )
}

export function PosterRow({ title, sub, items }: { title: string; sub?: string | null; items: ExploreCard[] }) {
  if (items.length === 0) return null
  return (
    <Section title={title} sub={sub}>
      <Carousel className="similar-strip">
        {items.map((x) => <PosterCard key={`${x.kind}-${x.tmdbId}`} card={x} />)}
      </Carousel>
    </Section>
  )
}

export function PosterCard({ card }: { card: ExploreCard }) {
  return (
    <Link to={cardLink(card)} className="similar-item">
      <div className={card.kind === 'person' ? 'similar-poster person' : 'similar-poster'}>
        {card.imageUrl ? <img src={card.imageUrl} alt="" loading="lazy" /> : <span>{card.title.slice(0, 1)}</span>}
        {card.voteAverage != null && <em className="poster-score">★ {card.voteAverage.toFixed(1)}</em>}
      </div>
      <div className="similar-name">{card.title}</div>
      <div className="similar-sub">{[card.date?.slice(0, 4), card.note].filter(Boolean).join(' · ')}</div>
    </Link>
  )
}

export function PeopleRow({ title, people }: { title: string; people: ExplorePerson[] }) {
  if (people.length === 0) return null
  return (
    <Section title={title}>
      <Carousel className="cast-strip">
        {people.map((p) => (
          <Link key={`${p.tmdbId}-${p.role}`} to={`/people/${p.tmdbId}`} className="cast-item cast-link">
            <div className="cast-photo" style={p.profileUrl ? { backgroundImage: `url(${p.profileUrl})` } : undefined}>{!p.profileUrl && p.name.slice(0, 1)}</div>
            <div className="cast-role">{p.name}</div>
            <div className="cast-name">{[p.role, p.episodeCount ? `${p.episodeCount}화` : null].filter(Boolean).join(' · ') || '출연'}</div>
          </Link>
        ))}
      </Carousel>
    </Section>
  )
}

export function VideoRow({ videos, onPlay }: { videos: ExploreVideo[]; onPlay: (v: ExploreVideo) => void }) {
  if (videos.length === 0) return null
  return (
    <Section title="관련 영상" sub={`${videos.length}편`}>
      <Carousel className="similar-strip">
        {videos.map((v) => (
          <button key={v.youtubeKey} type="button" className="video-card" onClick={() => onPlay(v)}>
            <div className="video-thumb">
              <img src={`https://i.ytimg.com/vi/${v.youtubeKey}/mqdefault.jpg`} alt="" loading="lazy" />
              <span className="video-play" aria-hidden>▶</span>
            </div>
            <div className="similar-name">{v.name}</div>
          </button>
        ))}
      </Carousel>
    </Section>
  )
}

export function EpisodeBrowser({ tmdbId, seasons, fallbackVideo = null }: { tmdbId: number; seasons: ExploreSeason[]; fallbackVideo?: ExploreVideo | null }) {
  const usable = seasons.filter((s) => s.episodeCount > 0)
  const [seasonNo, setSeasonNo] = useState<number | null>(null)
  const [latestFirst, setLatestFirst] = useState(false)
  const [open, setOpen] = useState<number | null>(null)
  const closeEpisode = useCallback(() => setOpen(null), [])
  const current = seasonNo ?? usable.find((s) => s.seasonNo > 0)?.seasonNo ?? usable[0]?.seasonNo ?? null
  const season = useQuery({
    queryKey: ['explore-season', tmdbId, current],
    queryFn: () => exploreApi.season(tmdbId, current ?? 1),
    enabled: current != null,
    staleTime: 600_000,
  })
  if (usable.length === 0 || current == null) return null
  const episodes: ExploreEpisode[] = [...(season.data?.episodes ?? [])]
  if (latestFirst) episodes.reverse()
  return (
    <Section title="회차" sub={season.data ? `${season.data.episodes.length}화` : null}>
      <div className="episode-tools">
        <select value={current} onChange={(e) => setSeasonNo(Number(e.target.value))} aria-label="시즌 고르기">
          {usable.map((s) => <option key={s.seasonNo} value={s.seasonNo}>{s.name}</option>)}
        </select>
        <div className="episode-order">
          <button type="button" className={latestFirst ? '' : 'on'} onClick={() => setLatestFirst(false)}>첫화부터</button>
          <button type="button" className={latestFirst ? 'on' : ''} onClick={() => setLatestFirst(true)}>최신화부터</button>
        </div>
      </div>
      {season.isPending && <div className="muted">회차를 불러오는 중입니다.</div>}
      {season.isError && <div className="muted">회차를 불러오지 못했습니다.</div>}
      <div className="episode-list">
        {episodes.map((e) => (
          <button key={e.episodeNo} type="button" className="episode-card" onClick={() => setOpen(e.episodeNo)} aria-label={`${e.episodeNo}화 ${e.name} 자세히 보기`}>
            <div className="episode-still">
              {e.stillUrl ? <img src={e.stillUrl} alt="" loading="lazy" /> : <span>{e.episodeNo}화</span>}
              <span className="video-play" aria-hidden>▶</span>
            </div>
            <div className="episode-body">
              <b>{e.episodeNo}. {e.name}</b>
              {e.overview && <p>{e.overview}</p>}
              <span className="muted">{[dotDate(e.airDate), e.runtime ? `${e.runtime}분` : null].filter(Boolean).join(' · ')}</span>
            </div>
          </button>
        ))}
      </div>
      <EpisodeModal tmdbId={tmdbId} seasonNo={current} episodeNo={open} fallbackVideo={fallbackVideo} onClose={closeEpisode} />
    </Section>
  )
}

function EpisodeModal({ tmdbId, seasonNo, episodeNo, fallbackVideo, onClose }: {
  tmdbId: number
  seasonNo: number
  episodeNo: number | null
  fallbackVideo: ExploreVideo | null
  onClose: () => void
}) {
  const [playSeries, setPlaySeries] = useState(false)
  const episode = useQuery({
    queryKey: ['explore-episode', tmdbId, seasonNo, episodeNo],
    queryFn: () => exploreApi.episode(tmdbId, seasonNo, episodeNo ?? 1),
    enabled: episodeNo != null,
    retry: false,
    staleTime: 600_000,
  })
  useEffect(() => {
    if (episodeNo == null) return
    setPlaySeries(false)
    const onKey = (e: KeyboardEvent) => { if (e.key === 'Escape') onClose() }
    document.addEventListener('keydown', onKey)
    const overflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    return () => {
      document.removeEventListener('keydown', onKey)
      document.body.style.overflow = overflow
    }
  }, [episodeNo, onClose])
  if (episodeNo == null) return null
  const d = episode.data
  const video = d ? bestVideo(d.videos) ?? (playSeries ? fallbackVideo : null) : null
  return (
    <div className="trailer-backdrop" role="dialog" aria-modal="true" aria-label={`${episodeNo}화`} onClick={onClose}>
      <div className="trailer-box episode-box" onClick={(e) => e.stopPropagation()}>
        <div className="trailer-head">
          <b>{d ? `${d.episodeNo}화 ${d.name}` : `${episodeNo}화`}</b>
          <button type="button" className="trailer-close" onClick={onClose} aria-label="닫기">✕</button>
        </div>
        <div className="trailer-frame">
          {video ? (
            <iframe src={`https://www.youtube-nocookie.com/embed/${video.youtubeKey}?autoplay=1&rel=0`} title={video.name} allow="autoplay; encrypted-media; picture-in-picture; fullscreen" allowFullScreen />
          ) : d?.stillUrl ? (
            <div className="episode-poster">
              <img src={d.stillUrl} alt="" />
              <div className="episode-novideo">
                <span>이 회차는 영상이 없어 장면 사진을 보여 줍니다</span>
                {fallbackVideo && <button type="button" className="detail-play" onClick={() => setPlaySeries(true)}>▶ 작품 예고편 보기</button>}
              </div>
            </div>
          ) : null}
        </div>
        <div className="episode-info">
          {episode.isPending && <div className="muted">회차 정보를 불러오는 중입니다.</div>}
          {episode.isError && <div className="muted">회차 정보를 불러오지 못했습니다.</div>}
          {d && (
            <>
              <div className="episode-meta">{[dotDate(d.airDate), d.runtime ? `${d.runtime}분` : null, d.voteAverage ? `★ ${d.voteAverage.toFixed(1)}` : null].filter(Boolean).join(' · ')}</div>
              {d.overview && <p className="episode-overview">{d.overview}</p>}
              {d.crew.length > 0 && (
                <dl className="episode-crew">
                  {(['연출', '극본'] as const).map((role) => {
                    const people = d.crew.filter((c) => c.role === role)
                    return people.length > 0 && (
                      <div key={role}><dt>{role}</dt><dd>{people.map((c, i) => <span key={c.tmdbId}>{i > 0 && ', '}<Link to={`/people/${c.tmdbId}`} onClick={onClose}>{c.name}</Link></span>)}</dd></div>
                    )
                  })}
                </dl>
              )}
              {d.cast.length > 0 && (
                <>
                  <h3 className="episode-sub">출연</h3>
                  <Carousel className="cast-strip">
                    {d.cast.map((c) => (
                      <Link key={c.tmdbId} to={`/people/${c.tmdbId}`} className="cast-item cast-link" onClick={onClose}>
                        <div className="cast-photo" style={c.profileUrl ? { backgroundImage: `url(${c.profileUrl})` } : undefined}>{!c.profileUrl && c.name.slice(0, 1)}</div>
                        <div className="cast-role">{c.name}</div>
                        <div className="cast-name">{c.role ?? '출연'}</div>
                      </Link>
                    ))}
                  </Carousel>
                </>
              )}
            </>
          )}
        </div>
      </div>
    </div>
  )
}

export function PhotoModal({ photos, index, onIndex, name }: { photos: string[]; index: number | null; onIndex: (next: number | null) => void; name: string }) {
  useEffect(() => {
    if (index == null) return
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onIndex(null)
      if (e.key === 'ArrowRight' && index < photos.length - 1) onIndex(index + 1)
      if (e.key === 'ArrowLeft' && index > 0) onIndex(index - 1)
    }
    document.addEventListener('keydown', onKey)
    const overflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    return () => {
      document.removeEventListener('keydown', onKey)
      document.body.style.overflow = overflow
    }
  }, [index, photos.length, onIndex])
  if (index == null || !photos[index]) return null
  return (
    <div className="trailer-backdrop" role="dialog" aria-modal="true" aria-label={`${name} 사진`} onClick={() => onIndex(null)}>
      <div className="photo-box" onClick={(e) => e.stopPropagation()}>
        <img src={photos[index].replace('/w342/', '/original/')} alt={`${name} 사진 ${index + 1}`} />
        <div className="photo-bar">
          <span>{index + 1} / {photos.length}</span>
          <button type="button" className="trailer-close" onClick={() => onIndex(null)} aria-label="닫기">✕</button>
        </div>
        {index > 0 && <button type="button" className="carousel-btn prev photo-nav" onClick={() => onIndex(index - 1)} aria-label="앞 사진">‹</button>}
        {index < photos.length - 1 && <button type="button" className="carousel-btn next photo-nav" onClick={() => onIndex(index + 1)} aria-label="다음 사진">›</button>}
      </div>
    </div>
  )
}
