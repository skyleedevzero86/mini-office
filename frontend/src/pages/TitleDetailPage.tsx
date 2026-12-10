import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react'
import { Link, useParams } from 'react-router'
import { catalogApi, tmdbApi } from '@/api/endpoints'
import { exploreApi, type ExploreCard, type ExploreVideo } from '@/api/explore'
import { Carousel } from '@/components/Carousel'
import { EpisodeBrowser, PosterRow, Section, TrailerModal, bestVideo } from '@/components/Explore'
import type { ApplyField, ApplyPreviewItem, Provider, TitleDetail, TmdbRelationView, TmdbTitle, TmdbTrailer } from '@/api/types'
import { useToast } from '@/components/Toast'
import { Badge, Card, Empty, ErrorState, Loading, Poster } from '@/components/ui'
import { fmtDate, fmtNumber, posterUrl } from '@/lib/format'
import { countryLabel, label, languageLabel, languageName, providerLabel, providerLink, sourceLabel, titleStatusLabel, titleTypeLabel } from '@/lib/labels'
import { useSignedIn } from '@/lib/signedIn'

const dotDate = (value: string | null | undefined) => (value ? value.replaceAll('-', '.') : null)

type Linked = TmdbTitle | null

const SLIDE_MS = 4000

const applyActionLabel: Record<ApplyPreviewItem['action'], string> = {
  CHANGE: '바뀜',
  SAME: '같음',
  KEEP: '지킴',
  BLOCKED: '막힘',
  NONE: 'TMDB 값 없음',
}

function ApplyValue({ field, value }: { field: ApplyField; value: string | null }) {
  if (!value) return <span className="muted">없음</span>
  if (field === 'POSTER') {
    const url = posterUrl(value, 92)
    return url ? <img className="apply-poster" src={url} alt="" /> : <span>{value}</span>
  }
  return <span className="apply-text">{value}</span>
}

function relationCards(rows: TmdbRelationView[], type: TmdbRelationView['relationType']): ExploreCard[] {
  return rows.filter((r) => r.relationType === type).map((r) => ({
    kind: r.targetKind === 'TV' ? 'tv' : 'movie',
    tmdbId: r.targetTmdbId,
    title: r.targetTitle,
    originalTitle: r.originalTitle,
    date: r.releaseDate,
    imageUrl: posterUrl(r.posterPath, 342),
    backdropUrl: null,
    voteAverage: r.voteAverage,
    overview: null,
    note: null,
    internalTitleId: r.internalTitleId,
  }))
}

function uniqueBy<T>(items: T[], key: (item: T) => number): T[] {
  const seen = new Set<number>()
  return items.filter((item) => (seen.has(key(item)) ? false : (seen.add(key(item)), true)))
}

function MediaStrip({ name, trailers }: { name: string; trailers: TmdbTrailer[] }) {
  const [playing, setPlaying] = useState<string | null>(null)
  const [paused, setPaused] = useState(false)
  const stripRef = useRef<HTMLDivElement>(null)
  const count = trailers.length

  useEffect(() => {
    const strip = stripRef.current
    if (!strip || count < 2 || playing || paused) return
    if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) return
    const timer = window.setInterval(() => {
      const items = Array.from(strip.children) as HTMLElement[]
      const start = strip.getBoundingClientRect().left
      const next = items.find((item) => item.getBoundingClientRect().left - start > 8)
      const atEnd = strip.scrollLeft + strip.clientWidth >= strip.scrollWidth - 8
      strip.scrollTo({ left: atEnd || !next ? 0 : strip.scrollLeft + next.getBoundingClientRect().left - start, behavior: 'smooth' })
    }, SLIDE_MS)
    return () => window.clearInterval(timer)
  }, [count, playing, paused])

  if (count === 0) return null
  return (
    <section className="detail-section" id="trailers">
    <h2 className="detail-title">관련 영상</h2>
    <Carousel
      trackRef={stripRef}
      className="media-strip"
      aria-label="예고편"
      onMouseEnter={() => setPaused(true)}
      onMouseLeave={() => setPaused(false)}
      onFocus={() => setPaused(true)}
      onBlur={() => setPaused(false)}
      onTouchStart={() => setPaused(true)}
    >
      {trailers.map((v) => (
        <div key={v.youtubeKey} className="media-item video">
          {playing === v.youtubeKey ? (
            <iframe
              src={`https://www.youtube-nocookie.com/embed/${v.youtubeKey}?autoplay=1&rel=0`}
              title={`${name} 예고편`}
              allow="autoplay; encrypted-media; picture-in-picture"
              allowFullScreen
            />
          ) : (
            <button type="button" className="media-play" onClick={() => setPlaying(v.youtubeKey)} aria-label={`${v.name} 보기`}>
              <img src={`https://i.ytimg.com/vi/${v.youtubeKey}/hqdefault.jpg`} alt="" loading="lazy" />
              <span className="play-mark" aria-hidden>▶</span>
              <span className="media-caption">{v.language === 'ko' ? '예고편' : `예고편 · ${languageName(v.language)}`}</span>
            </button>
          )}
        </div>
      ))}
    </Carousel>
    </section>
  )
}

function Overview({ text }: { text: string | null | undefined }) {
  const [open, setOpen] = useState(false)
  if (!text) return <p className="info-overview muted">줄거리가 아직 없습니다.</p>
  const long = text.length > 90
  return (
    <p className={open || !long ? 'info-overview' : 'info-overview clamp'}>
      {text}
      {long && (
        <button type="button" className="more" onClick={() => setOpen((v) => !v)}>{open ? '접기' : '더보기'}</button>
      )}
    </p>
  )
}

function CastRow({ detail, tmdb }: { detail: TitleDetail; tmdb: Linked }) {
  const stored = detail.tmdbCredits.filter((c) => c.roleType === 'CAST')
  const people = stored.length > 0
    ? stored.map((c) => ({ key: `s${c.personId}-${c.characterName}`, name: c.personName, role: c.characterName, photo: posterUrl(c.profilePath, 185), tmdbId: Number(c.tmdbPersonId) as number | null }))
    : tmdb && tmdb.cast.length > 0
    ? tmdb.cast.map((p) => ({ key: `t${p.tmdbPersonId}`, name: p.name, role: p.character, photo: p.profileUrl, tmdbId: p.tmdbPersonId as number | null }))
    : detail.credits.filter((c) => c.roleType === 'CAST').map((c) => ({ key: `l${c.personId}-${c.characterName}`, name: c.personName, role: c.characterName, photo: null as string | null, tmdbId: null as number | null }))
  if (people.length === 0) return null
  return (
    <section className="soft-box">
      <h2 className="soft-title">출연</h2>
      <Carousel className="cast-strip">
        {people.map((p) => {
          const body = (
            <>
              <div className="cast-photo" style={p.photo ? { backgroundImage: `url(${p.photo})` } : undefined}>{!p.photo && p.name.slice(0, 1)}</div>
              <div className="cast-role">{p.role ? `${p.role} 역` : '출연'}</div>
              <div className="cast-name">{p.name}</div>
            </>
          )
          return p.tmdbId != null
            ? <Link key={p.key} to={`/people/${p.tmdbId}`} className="cast-item cast-link">{body}</Link>
            : <div key={p.key} className="cast-item">{body}</div>
        })}
      </Carousel>
    </section>
  )
}

function StatCards({ detail, tmdb }: { detail: TitleDetail; tmdb: Linked }) {
  const t = detail.title
  const score = tmdb?.voteAverage ?? t.voteAverage
  const votes = tmdb?.voteCount ?? t.voteCount
  const runtime = t.runtimeMin ?? tmdb?.runtime ?? null
  return (
    <div className="stat-cards">
      <div className="stat-card">
        <div className="stat-label">평점</div>
        <div className="stat-value">{score != null ? <><span className="star" aria-hidden>★</span> {score.toFixed(1)}</> : '-'}</div>
        <div className="stat-foot">{votes ? `${fmtNumber(votes)}명 평가` : '평가 없음'}</div>
      </div>
      {t.titleType === 'SERIES' ? (
        <div className="stat-card">
          <div className="stat-label">시즌과 회차</div>
          <div className="stat-value">{tmdb?.seasons ?? detail.seasons.length}시즌</div>
          <div className="stat-foot">{tmdb?.episodes ? `모두 ${fmtNumber(tmdb.episodes)}화` : '회차 정보 없음'}</div>
        </div>
      ) : (
        <div className="stat-card">
          <div className="stat-label">상영 시간</div>
          <div className="stat-value">{runtime ? `${runtime}분` : '-'}</div>
          <div className="stat-foot">{fmtDate(t.releaseDate)} 개봉</div>
        </div>
      )}
      <div className="stat-card">
        <div className="stat-label">관심도</div>
        <div className="stat-value">{t.popularity != null ? Math.round(t.popularity) : '-'}</div>
        <div className="stat-foot">높을수록 많이 찾는 작품</div>
      </div>
    </div>
  )
}

function TmdbManage({ detail, tmdb }: { detail: TitleDetail; tmdb: TmdbTitle | undefined }) {
  const toast = useToast()
  const queryClient = useQueryClient()
  const t = detail.title
  const [query, setQuery] = useState(detail.localizations.find((l) => l.langCode === 'ko')?.localTitle ?? t.originalTitle)
  const [year, setYear] = useState(t.releaseDate?.slice(0, 4) ?? '')
  const type = t.titleType === 'SERIES' ? 'SERIES' : 'MOVIE'

  const search = useMutation({ mutationFn: () => tmdbApi.search(type, query, year ? Number(year) : undefined), onError: toast.error })
  const link = useMutation({
    mutationFn: (args: { provider: Provider; tmdbId: number }) =>
      catalogApi.saveExternalId({ operation: 'C', entityType: 'TITLE', entityId: t.titleId, provider: args.provider, externalId: String(args.tmdbId) }),
    onSuccess: () => {
      toast.ok('작품을 연결했습니다', '이제 포스터와 영어 줄거리를 가져올 수 있습니다.')
      queryClient.invalidateQueries({ queryKey: ['title', t.titleId] })
      queryClient.invalidateQueries({ queryKey: ['title-tmdb', t.titleId] })
    },
    onError: toast.error,
  })
  const [previewOpen, setPreviewOpen] = useState(false)
  const [chosen, setChosen] = useState<ApplyField[]>([])
  const preview = useQuery({ queryKey: ['apply-preview', t.titleId], queryFn: () => tmdbApi.applyPreview(t.titleId), enabled: previewOpen, retry: false, staleTime: 0 })
  useEffect(() => {
    if (preview.data) setChosen(preview.data.items.filter((i) => i.action === 'CHANGE').map((i) => i.field))
  }, [preview.data])
  const apply = useMutation({
    mutationFn: () => tmdbApi.apply(t.titleId, chosen),
    onSuccess: () => {
      setPreviewOpen(false)
      queryClient.removeQueries({ queryKey: ['apply-preview', t.titleId] })
      toast.ok('고른 항목을 반영했습니다')
      queryClient.invalidateQueries({ queryKey: ['title', t.titleId] })
      queryClient.invalidateQueries({ queryKey: ['titles'] })
    },
    onError: toast.error,
  })

  const credits = useMutation({
    mutationFn: () => tmdbApi.applyCredits(t.titleId),
    onSuccess: (r) => {
      toast.ok(`출연진 ${r.saved}명분을 저장했습니다`, '배우와 제작진을 사람별로 나눠 저장했습니다.')
      queryClient.invalidateQueries({ queryKey: ['title', t.titleId] })
    },
    onError: toast.error,
  })

  if (!tmdb || !tmdb.configured) return null
  if (tmdb.linked) {
    return (
      <Card title="작품 정보 가져오기">
        <p className="secondary" style={{ marginTop: 0 }}>
          포스터, IMDb 번호, 영어 제목과 줄거리, 출연진과 제작진을 가져와 저장합니다. 원래 제목, 공개일, 상영 시간, 상태는 그대로 둡니다.
        </p>
        <div className="form-actions">
          <button className="btn" disabled={credits.isPending} onClick={() => credits.mutate()}>{credits.isPending ? '가져오는 중…' : '출연진 가져오기'}</button>
          <button className="btn primary" onClick={() => setPreviewOpen(true)}>정보 가져오기</button>
        </div>
        {previewOpen && (
          <div className="trailer-backdrop" role="dialog" aria-modal="true" aria-label="TMDB 반영 미리 보기" onClick={() => setPreviewOpen(false)}>
            <div className="apply-box" onClick={(e) => e.stopPropagation()}>
              <div className="trailer-head">
                <b>반영 전에 바뀌는 내용을 확인하세요</b>
                <button type="button" className="trailer-close" onClick={() => setPreviewOpen(false)} aria-label="닫기">✕</button>
              </div>
              {preview.isPending ? <Loading /> : preview.isError ? <ErrorState error={preview.error} onRetry={() => preview.refetch()} /> : (
                <>
                  <div className="table-wrap">
                    <table>
                      <thead><tr><th scope="col">반영</th><th scope="col">항목</th><th scope="col">지금 값</th><th scope="col">TMDB 값</th><th scope="col">결과</th></tr></thead>
                      <tbody>{preview.data.items.map((item) => (
                        <tr key={item.field}>
                          <td>
                            <input type="checkbox" aria-label={`${item.label} 반영`} disabled={item.action !== 'CHANGE'} checked={chosen.includes(item.field)}
                              onChange={(e) => setChosen((prev) => e.target.checked ? [...prev, item.field] : prev.filter((f) => f !== item.field))} />
                          </td>
                          <td>{item.label}</td>
                          <td><ApplyValue field={item.field} value={item.current} /></td>
                          <td><ApplyValue field={item.field} value={item.tmdb} /></td>
                          <td>
                            <Badge tone={item.action === 'CHANGE' ? 'warn' : item.action === 'BLOCKED' ? 'bad' : 'plain'}>{applyActionLabel[item.action]}</Badge>
                            <div className="muted">{item.reason}</div>
                          </td>
                        </tr>
                      ))}</tbody>
                    </table>
                  </div>
                  <div className="form-actions">
                    <button className="btn" onClick={() => setPreviewOpen(false)}>닫기</button>
                    <button className="btn primary" disabled={apply.isPending || chosen.length === 0} onClick={() => apply.mutate()}>
                      {apply.isPending ? '반영하는 중…' : `고른 ${chosen.length}개 반영`}
                    </button>
                  </div>
                </>
              )}
            </div>
          </div>
        )}
      </Card>
    )
  }
  return (
    <Card title="연결할 작품 찾기" sub="아직 연결된 작품이 없습니다. 맞는 작품을 찾아 직접 골라 연결합니다.">
      <form className="toolbar" onSubmit={(e: FormEvent) => { e.preventDefault(); search.mutate() }}>
        <label className="field" style={{ flex: '1 1 220px' }}>
          <span>작품 이름</span>
          <input value={query} onChange={(e) => setQuery(e.target.value)} />
        </label>
        <label className="field" style={{ width: 110 }}>
          <span>연도</span>
          <input value={year} onChange={(e) => setYear(e.target.value.replace(/\D/g, '').slice(0, 4))} placeholder="모름" inputMode="numeric" />
        </label>
        <div className="form-actions">
          <button className="btn primary" type="submit" disabled={search.isPending || !query.trim()}>{search.isPending ? '찾는 중…' : '찾기'}</button>
        </div>
      </form>
      {search.data && (
        <div className="candidates" style={{ marginTop: 14 }}>
          {search.data.length === 0 && <Empty>맞는 작품이 없습니다. 원래 제목이나 연도를 바꿔 보세요</Empty>}
          {search.data.map((c) => (
            <div key={c.tmdbId} className="candidate">
              <Poster url={c.posterUrl} alt={c.title ?? ''} small />
              <div>
                <b>{c.title}</b> <span className="muted">{c.originalTitle !== c.title ? `${c.originalTitle} · ` : ''}{dotDate(c.date) ?? '날짜 없음'}</span>
                {c.overview && <p>{c.overview}</p>}
              </div>
              {c.linkedTitleId ? (
                c.linkedTitleId === t.titleId ? <Badge tone="good">연결됨</Badge> : <Link to={`/titles/${c.linkedTitleId}`}><Badge tone="warn">다른 작품에 연결됨</Badge></Link>
              ) : (
                <button className="btn sm" disabled={link.isPending} onClick={() => link.mutate({ provider: c.provider, tmdbId: c.tmdbId })}>이 작품으로 연결</button>
              )}
            </div>
          ))}
        </div>
      )}
    </Card>
  )
}

const providers = ['IMDB', 'KOBIS', 'TMDB_MOVIE', 'TMDB_TV'] as const
const providerHint: Record<string, string> = { IMDB: '예: tt0944947', KOBIS: '숫자 8자리', TMDB_MOVIE: '숫자', TMDB_TV: '숫자' }

function LinkManage({ detail }: { detail: TitleDetail }) {
  const toast = useToast()
  const queryClient = useQueryClient()
  const [provider, setProvider] = useState<Provider>('IMDB')
  const [value, setValue] = useState('')
  const save = useMutation({
    mutationFn: (op: 'C' | 'U' | 'D') => catalogApi.saveExternalId({
      operation: op, entityType: 'TITLE', entityId: detail.title.titleId, provider, externalId: op === 'D' ? null : value.trim(),
    }),
    onSuccess: () => {
      toast.ok('작품 연결을 저장했습니다')
      setValue('')
      queryClient.invalidateQueries({ queryKey: ['title', detail.title.titleId] })
      queryClient.invalidateQueries({ queryKey: ['title-tmdb', detail.title.titleId] })
    },
    onError: toast.error,
  })
  const exists = detail.externalIds.some((e) => e.provider === provider)

  return (
    <Card title="다른 사이트 연결" sub="같은 작품을 다른 영화 정보 사이트의 번호와 이어 둡니다. 한 번호는 한 작품에만 이어집니다.">
      {detail.externalIds.length === 0 ? <Empty>이어 둔 사이트가 없습니다</Empty> : (
        <div className="table-wrap">
          <table>
            <thead><tr><th scope="col">사이트</th><th scope="col">번호</th><th scope="col">이은 방법</th><th scope="col">확인</th></tr></thead>
            <tbody>
              {detail.externalIds.map((e) => {
                const href = providerLink(e.provider, e.externalId)
                return (
                  <tr key={e.provider}>
                    <td>{providerLabel[e.provider] ?? e.provider}</td>
                    <td>{href ? <a href={href} target="_blank" rel="noreferrer">{e.externalId} ↗</a> : e.externalId}</td>
                    <td>{sourceLabel[e.matchMethod] ?? e.matchMethod}</td>
                    <td>{e.verified ? <Badge tone="good">확인함</Badge> : <Badge tone="warn">확인 전</Badge>}</td>
                  </tr>
                )
              })}
            </tbody>
          </table>
        </div>
      )}
      <form className="toolbar" style={{ marginTop: 14 }} onSubmit={(e) => { e.preventDefault(); save.mutate(exists ? 'U' : 'C') }}>
        <label className="field">
          <span>사이트</span>
          <select value={provider} onChange={(e) => setProvider(e.target.value as Provider)}>
            {providers.map((p) => <option key={p} value={p}>{providerLabel[p]}</option>)}
          </select>
        </label>
        <label className="field" style={{ flex: '1 1 160px' }}>
          <span>번호</span>
          <input value={value} onChange={(e) => setValue(e.target.value)} placeholder={providerHint[provider]} />
        </label>
        <div className="form-actions">
          {exists && <button className="btn danger" type="button" disabled={save.isPending} onClick={() => save.mutate('D')}>연결 끊기</button>}
          <button className="btn primary" type="submit" disabled={!value.trim() || save.isPending}>{exists ? '바꾸기' : '연결'}</button>
        </div>
      </form>
    </Card>
  )
}

function NameManage({ detail }: { detail: TitleDetail }) {
  const toast = useToast()
  const queryClient = useQueryClient()
  const [lang, setLang] = useState('ko')
  const current = detail.localizations.find((l) => l.langCode === lang)
  const [title, setTitle] = useState(current?.localTitle ?? '')
  const [overview, setOverview] = useState(current?.overview ?? '')
  const pick = (code: string) => {
    const row = detail.localizations.find((l) => l.langCode === code)
    setLang(code)
    setTitle(row?.localTitle ?? '')
    setOverview(row?.overview ?? '')
  }
  const save = useMutation({
    mutationFn: () => catalogApi.saveLocalization({
      operation: current ? 'U' : 'C', titleId: detail.title.titleId, langCode: lang, localTitle: title, overview: overview || null,
    }),
    onSuccess: () => {
      toast.ok('제목과 줄거리를 저장했습니다', '직접 고친 내용은 다른 곳에서 가져온 내용으로 덮이지 않습니다.')
      queryClient.invalidateQueries({ queryKey: ['title', detail.title.titleId] })
    },
    onError: toast.error,
  })
  const codes = Array.from(new Set([...Object.keys(languageLabel), ...detail.localizations.map((l) => l.langCode)]))

  return (
    <Card title="나라별 제목과 줄거리" sub="직접 고친 내용은 다른 곳에서 가져온 내용으로 덮이지 않습니다.">
      <div className="table-wrap">
        <table>
          <thead><tr><th scope="col">언어</th><th scope="col">제목</th><th scope="col">줄거리</th><th scope="col">어디서 왔나</th><th scope="col" aria-label="할 일" /></tr></thead>
          <tbody>
            {detail.localizations.map((l) => (
              <tr key={l.langCode}>
                <td>{languageName(l.langCode)}</td>
                <td><b>{l.localTitle}</b></td>
                <td className="wrap secondary" style={{ minWidth: 220, maxWidth: 520 }}>{l.overview ?? '-'}</td>
                <td>{sourceLabel[l.source] ?? l.source}</td>
                <td className="num"><button className="btn sm" onClick={() => pick(l.langCode)}>고치기</button></td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <form className="toolbar" style={{ marginTop: 14 }} onSubmit={(e) => { e.preventDefault(); save.mutate() }}>
        <label className="field" style={{ width: 130 }}>
          <span>언어</span>
          <select value={lang} onChange={(e) => pick(e.target.value)}>
            {codes.map((c) => <option key={c} value={c}>{languageName(c)}</option>)}
          </select>
        </label>
        <label className="field" style={{ flex: '1 1 200px' }}>
          <span>제목</span>
          <input value={title} onChange={(e) => setTitle(e.target.value)} />
        </label>
        <label className="field" style={{ flex: '2 1 320px' }}>
          <span>줄거리</span>
          <input value={overview} onChange={(e) => setOverview(e.target.value)} />
        </label>
        <div className="form-actions">
          <button className="btn primary" type="submit" disabled={!title.trim() || !lang || save.isPending}>{current ? '저장' : '더하기'}</button>
        </div>
      </form>
    </Card>
  )
}

type HeroPerson = { name: string; tmdbId: number | null }

function PeopleLinks({ people, limit }: { people: HeroPerson[]; limit: number }) {
  return (
    <>
      {people.slice(0, limit).map((p, i) => (
        <span key={`${p.name}-${i}`}>{i > 0 && ', '}{p.tmdbId != null ? <Link to={`/people/${p.tmdbId}`}>{p.name}</Link> : p.name}</span>
      ))}
    </>
  )
}

function DetailHero({ name, chips, makerLabel, makers, cast, overview, poster, backdrop, homepage, onTrailer }: {
  name: string
  chips: string[]
  makerLabel: string
  makers: HeroPerson[]
  cast: HeroPerson[]
  overview: string | null | undefined
  poster: string | null
  backdrop: string | null
  homepage: string | null | undefined
  onTrailer: (() => void) | null
}) {
  return (
    <section className="title-hero">
      {(backdrop ?? poster) && <div className="title-hero-bg" style={{ backgroundImage: `url(${backdrop ?? poster})` }} aria-hidden />}
      <div className="title-hero-body">
        <div className="title-hero-text">
          <h1 className="title-hero-name">{name}</h1>
          <div className="detail-chips">
            {chips.map((c) => <span key={c} className="detail-chip">{c}</span>)}
          </div>
          <div className="title-hero-actions">
            {onTrailer && <button type="button" className="detail-play" onClick={onTrailer}>▶ 예고편 보기</button>}
            {homepage && <a href={homepage} target="_blank" rel="noreferrer" className="detail-ghost">공식 홈페이지</a>}
          </div>
          <dl className="detail-people">
            {makers.length > 0 && <div><dt>{makerLabel}</dt><dd><PeopleLinks people={makers} limit={3} /></dd></div>}
            {cast.length > 0 && <div><dt>출연</dt><dd><PeopleLinks people={cast} limit={4} /></dd></div>}
          </dl>
          <Overview text={overview} />
        </div>
        {poster && <img className="title-hero-poster" src={poster} alt={`${name} 포스터`} />}
      </div>
    </section>
  )
}

function SeasonCards({ seasons, name }: { seasons: TitleDetail['seasons']; name: string }) {
  if (seasons.length === 0) return null
  return (
    <section className="detail-section">
      <h2 className="detail-title">{name} <span className="muted">시즌 {seasons.length}개</span></h2>
      <Carousel className="season-cards">
        {seasons.map((s) => (
          <div key={s.seasonId} className="season-card">
            <b>{s.seasonName ?? `시즌 ${s.seasonNo}`}</b>
            <span>{s.episodeCount ?? s.loadedEpisodes}화</span>
            <span className="muted">{dotDate(s.airDate) ?? '날짜 없음'}</span>
          </div>
        ))}
      </Carousel>
    </section>
  )
}

function SimilarRow({ titleId, genreCode, genreName }: { titleId: number; genreCode: string | undefined; genreName: string }) {
  const similar = useQuery({
    queryKey: ['similar', genreCode],
    queryFn: () => catalogApi.page({ genre: genreCode, sort: 'RATING_DESC', page: 0, size: 13 }),
    enabled: !!genreCode,
    retry: false,
    staleTime: 300_000,
  })
  const items = (similar.data?.items ?? []).filter((x) => x.titleId !== titleId).slice(0, 12)
  if (items.length === 0) return null
  return (
    <section className="detail-section">
      <h2 className="detail-title">같은 장르 작품 <span className="muted">{genreName} · 우리 목록</span></h2>
      <Carousel className="similar-strip">
        {items.map((x) => {
          const img = posterUrl(x.posterPath, 342)
          return (
            <Link key={x.titleId} to={`/titles/${x.titleId}`} className="similar-item">
              <div className="similar-poster">{img ? <img src={img} alt="" loading="lazy" /> : <span>{x.displayTitle.slice(0, 1)}</span>}</div>
              <div className="similar-name">{x.displayTitle}</div>
            </Link>
          )
        })}
      </Carousel>
    </section>
  )
}

export function TitleDetailPage() {
  const titleId = Number(useParams().titleId)
  const signedIn = useSignedIn()
  const detail = useQuery({ queryKey: ['title', titleId], queryFn: () => catalogApi.detail(titleId), enabled: Number.isFinite(titleId) })
  const genres = useQuery({ queryKey: ['genres'], queryFn: catalogApi.genres, staleTime: 300_000 })
  const tmdbQuery = useQuery({ queryKey: ['title-tmdb', titleId], queryFn: () => tmdbApi.title(titleId), enabled: detail.isSuccess, retry: false, staleTime: 300_000 })
  const linked = tmdbQuery.data?.configured && tmdbQuery.data.linked ? tmdbQuery.data : null
  const tmdbKind = linked?.provider === 'TMDB_TV' ? 'tv' : linked?.provider === 'TMDB_MOVIE' ? 'movie' : null
  const tmdbId = linked?.tmdbId ?? null
  const explore = useQuery({
    queryKey: ['explore-title', tmdbKind, tmdbId],
    queryFn: () => exploreApi.title(tmdbKind ?? 'movie', tmdbId ?? 0),
    enabled: tmdbKind != null && tmdbId != null,
    retry: false,
    staleTime: 600_000,
  })
  const [playing, setPlaying] = useState<ExploreVideo | null>(null)
  const closeTrailer = useCallback(() => setPlaying(null), [])

  if (detail.isPending) return <Loading />
  if (detail.isError) return <ErrorState error={detail.error} onRetry={() => detail.refetch()} />
  const d = detail.data
  const t = d.title
  const tmdb: Linked = tmdbQuery.data?.configured && tmdbQuery.data.linked ? tmdbQuery.data : null
  const ko = d.localizations.find((l) => l.langCode === 'ko')
  const name = tmdb?.title ?? ko?.localTitle ?? t.originalTitle
  const overview = tmdb?.overview || ko?.overview
  const poster = tmdb?.posterUrl ?? posterUrl(t.posterPath, 342)
  const type = t.animation ? titleTypeLabel[`${t.titleType}_ANIMATION`] : titleTypeLabel[t.titleType]
  const genreName = (code: string) => genres.data?.find((g) => g.genreCode === code)?.nameKo ?? code
  const rating = d.regions.find((r) => r.regionCode === 'KR')?.ageRating
  const status = label(titleStatusLabel, t.status)
  const makers = tmdb?.directors ?? d.credits.filter((c) => c.roleType === 'DIRECTOR' || c.roleType === 'CREATOR').map((c) => c.personName)
  const homepage = tmdb?.homepage
  const networks = tmdb?.networks ?? []
  const seasonCount = t.titleType === 'SERIES' ? d.seasons.length : 0
  const chips = [
    rating ? `${rating}세 이상` : null,
    status,
    type,
    ...d.genres.slice(0, 2).map(genreName),
    networks[0] ?? null,
    t.releaseDate?.slice(0, 4) ? `${t.releaseDate.slice(0, 4)}년` : null,
    seasonCount > 0 ? `시즌 ${seasonCount}개` : null,
    t.originalTitle !== name ? t.originalTitle : null,
    d.countries.length > 0 ? d.countries.map((c) => countryLabel[c] ?? c).join(', ') : null,
  ].filter((v): v is string => !!v)
  const storedSimilar = relationCards(d.tmdbRelations, 'SIMILAR')
  const storedRecommended = relationCards(d.tmdbRelations, 'RECOMMENDATION')
  const storedCast = uniqueBy(d.tmdbCredits.filter((c) => c.roleType === 'CAST'), (c) => c.personId)
  const storedMakers = uniqueBy(d.tmdbCredits.filter((c) => c.roleType === (t.titleType === 'SERIES' ? 'CREATOR' : 'DIRECTOR')), (c) => c.personId)
  const castPeople: HeroPerson[] = storedCast.length > 0
    ? storedCast.map((c) => ({ name: c.personName, tmdbId: Number(c.tmdbPersonId) }))
    : tmdb && tmdb.cast.length > 0
    ? tmdb.cast.map((p) => ({ name: p.name, tmdbId: p.tmdbPersonId }))
    : d.credits.filter((c) => c.roleType === 'CAST').map((c) => ({ name: c.personName, tmdbId: null }))
  const makerPeople: HeroPerson[] = storedMakers.length > 0
    ? storedMakers.map((c) => ({ name: c.personName, tmdbId: Number(c.tmdbPersonId) }))
    : (explore.data?.makers.filter((m) => m.role !== '각본').map((m) => ({ name: m.name, tmdbId: m.tmdbId as number | null })))
    ?? makers.map((m) => ({ name: m, tmdbId: null }))
  const trailer = explore.data ? bestVideo(explore.data.videos) : tmdb?.trailers[0] ? { ...tmdb.trailers[0], type: 'Trailer' } : null

  return (
    <>
      <Link to="/titles" className="back-link">← 작품 목록</Link>

      <DetailHero
        name={name}
        chips={chips}
        makerLabel={t.titleType === 'SERIES' ? '만든 사람' : '감독'}
        makers={makerPeople}
        cast={castPeople}
        overview={overview}
        poster={poster}
        backdrop={tmdb?.backdropUrl ?? null}
        homepage={homepage}
        onTrailer={trailer ? () => setPlaying(trailer) : null}
      />

      {t.titleType === 'SERIES' && (tmdbKind === 'tv' && tmdbId && explore.data
        ? <EpisodeBrowser tmdbId={tmdbId} seasons={explore.data.seasons} fallbackVideo={trailer} />
        : <SeasonCards seasons={d.seasons} name={name} />)}

      <MediaStrip name={name} trailers={tmdb?.trailers ?? []} />

      <CastRow detail={d} tmdb={tmdb} />

      <StatCards detail={d} tmdb={tmdb} />

      {explore.data && explore.data.providers.length > 0 && (
        <Section title="볼 수 있는 곳" sub="한국 기준">
          <div className="provider-list">
            {explore.data.providers.map((p) => (
              <a key={`${p.name}-${p.method}`} href={explore.data.providerLink ?? undefined} target="_blank" rel="noreferrer" className="provider-item">
                {p.logoUrl && <img src={p.logoUrl} alt="" />}
                <span><b>{p.name}</b><em>{p.method}</em></span>
              </a>
            ))}
          </div>
        </Section>
      )}

      <PosterRow title="비슷한 콘텐츠" sub="TMDB" items={storedSimilar.length > 0 ? storedSimilar : explore.data?.similar ?? []} />
      <PosterRow title="이 작품을 본 사람들이 좋아한 작품" items={storedRecommended.length > 0 ? storedRecommended : explore.data?.recommendations ?? []} />

      <SimilarRow titleId={t.titleId} genreCode={d.genres[0]} genreName={d.genres[0] ? genreName(d.genres[0]) : ''} />

      <TrailerModal video={playing} onClose={closeTrailer} />

      {signedIn && (
        <>
          <div className="manage-head">
            <h2>운영 관리</h2>
            <span className="muted">로그인한 사람만 보입니다</span>
          </div>
          <TmdbManage detail={d} tmdb={tmdbQuery.data} />
          <LinkManage detail={d} />
          <NameManage key={`loc-${t.titleId}-${d.localizations.length}`} detail={d} />
        </>
      )}
    </>
  )
}
