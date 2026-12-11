import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { Link, useParams } from 'react-router'
import { catalogApi } from '@/api/endpoints'
import { exploreApi, type ExploreCoStar } from '@/api/explore'
import { Carousel } from '@/components/Carousel'
import { PhotoModal, PosterCard, Section } from '@/components/Explore'
import { ErrorState, Loading } from '@/components/ui'
import { posterUrl } from '@/lib/format'

type WorkFilter = 'all' | 'movie' | 'tv'

const dotDate = (value: string | null) => (value ? value.replaceAll('-', '.') : null)

function age(birthday: string | null, deathday: string | null) {
  if (!birthday) return null
  const end = deathday ? new Date(deathday) : new Date()
  const start = new Date(birthday)
  let years = end.getFullYear() - start.getFullYear()
  if (end.getMonth() < start.getMonth() || (end.getMonth() === start.getMonth() && end.getDate() < start.getDate())) years -= 1
  return years
}

function CoWorkerRow({ title, people, unit = '편' }: { title: string; people: ExploreCoStar[]; unit?: string }) {
  if (people.length === 0) return null
  return (
    <Section title={title} sub={`${people.length}명`}>
      <Carousel className="cast-strip">
        {people.map((p) => (
          <Link key={p.tmdbId} to={`/people/${p.tmdbId}`} className="cast-item cast-link" title={p.sharedTitles.join(', ')}>
            <div className="cast-photo" style={p.profileUrl ? { backgroundImage: `url(${p.profileUrl})` } : undefined}>{!p.profileUrl && p.name.slice(0, 1)}</div>
            <div className="cast-role">{p.name}</div>
            <div className="cast-name">{p.sharedCount > 1 ? `${p.sharedCount}${unit} 함께` : p.sharedTitles[0]}</div>
          </Link>
        ))}
      </Carousel>
    </Section>
  )
}

export function PersonPage() {
  const tmdbId = Number(useParams().tmdbId)
  const [filter, setFilter] = useState<WorkFilter>('all')
  const [bioOpen, setBioOpen] = useState(false)
  const [showAll, setShowAll] = useState(false)
  const [photo, setPhoto] = useState<number | null>(null)
  const person = useQuery({ queryKey: ['explore-person', tmdbId], queryFn: () => exploreApi.person(tmdbId), enabled: Number.isFinite(tmdbId), retry: false, staleTime: 600_000 })
  const ourCoStars = useQuery({ queryKey: ['our-costars', tmdbId], queryFn: () => catalogApi.coStars(tmdbId), enabled: person.isSuccess, retry: false, staleTime: 600_000 })
  const ourPeople: ExploreCoStar[] = (ourCoStars.data ?? []).map((c) => ({
    tmdbId: Number(c.tmdbPersonId),
    name: c.personName,
    profileUrl: posterUrl(c.profilePath, 185),
    sharedCount: c.sharedCount,
    sharedTitles: c.sharedTitles ? c.sharedTitles.split('\n') : [],
  }))
  const episodeCoStars = useQuery({ queryKey: ['our-episode-costars', tmdbId], queryFn: () => catalogApi.episodeCoStars(tmdbId), enabled: person.isSuccess, retry: false, staleTime: 600_000 })
  const episodePeople: ExploreCoStar[] = (episodeCoStars.data ?? []).map((c) => ({
    tmdbId: Number(c.tmdbPersonId),
    name: c.personName,
    profileUrl: posterUrl(c.profilePath, 185),
    sharedCount: c.sharedEpisodes,
    sharedTitles: c.titleNames ? c.titleNames.split('\n') : [],
  }))
  const coWorkers = useQuery({ queryKey: ['explore-coworkers', tmdbId], queryFn: () => exploreApi.coWorkers(tmdbId), enabled: person.isSuccess, retry: false, staleTime: 600_000 })

  if (person.isPending) return <Loading />
  if (person.isError) return <ErrorState error={person.error} onRetry={() => person.refetch()} />
  const p = person.data
  const works = p.castWorks.filter((w) => filter === 'all' || w.kind === filter)
  const shown = showAll ? works : works.slice(0, 18)
  const years = age(p.birthday, p.deathday)
  const facts = [
    p.knownFor ? ['하는 일', p.knownFor] : null,
    p.birthday ? ['생일', `${dotDate(p.birthday)}${years != null && !p.deathday ? ` 만 ${years}세` : ''}`] : null,
    p.deathday ? ['떠난 날', `${dotDate(p.deathday)}${years != null ? ` 향년 ${years}세` : ''}`] : null,
    p.birthPlace ? ['태어난 곳', p.birthPlace] : null,
    ['출연작', `${p.castWorks.length}편`],
    p.crewWorks.length > 0 ? ['제작 참여', `${p.crewWorks.length}편`] : null,
  ].filter((v): v is string[] => !!v)

  return (
    <>
      <button type="button" className="back-link link-btn" onClick={() => history.back()}>← 뒤로</button>

      <section className="person-head">
        <div className="person-photo">
          {p.profileUrl ? (
            <button type="button" onClick={() => setPhoto(Math.max(0, p.photos.findIndex((u) => u.split('/').pop() === p.profileUrl?.split('/').pop())))} aria-label="사진 크게 보기">
              <img src={p.profileUrl} alt={p.name} />
            </button>
          ) : <span>{p.name.slice(0, 1)}</span>}
        </div>
        <div className="person-text">
          <h1>{p.name}</h1>
          {p.otherNames.length > 0 && <div className="muted">{p.otherNames.slice(0, 3).join(' · ')}</div>}
          <dl className="person-facts">
            {facts.map(([k, v]) => <div key={k}><dt>{k}</dt><dd>{v}</dd></div>)}
          </dl>
          {p.biography && <p className={bioOpen ? 'person-bio' : 'person-bio clamp4'}>{p.biography}</p>}
          {(p.biography || p.instagram) && (
            <div className="person-links">
              {p.biography && <button type="button" className="link-btn" onClick={() => setBioOpen(!bioOpen)}>{bioOpen ? '접기' : '소개 더보기'}</button>}
              {p.instagram && <a href={`https://www.instagram.com/${p.instagram}`} target="_blank" rel="noreferrer">인스타그램</a>}
            </div>
          )}
        </div>
      </section>

      <Section title="출연작" sub={`${works.length}편`}>
        <div className="episode-order work-filter">
          {(['all', 'movie', 'tv'] as const).map((f) => (
            <button key={f} type="button" className={filter === f ? 'on' : ''} onClick={() => { setFilter(f); setShowAll(false) }}>
              {f === 'all' ? '전체' : f === 'movie' ? '영화' : '시리즈'}
            </button>
          ))}
        </div>
        {works.length === 0 ? <div className="muted">출연작이 없습니다.</div> : (
          <div className="work-grid">
            {shown.map((w) => <PosterCard key={`${w.kind}-${w.tmdbId}`} card={w} />)}
          </div>
        )}
        {works.length > shown.length && <button type="button" className="more-wide" onClick={() => setShowAll(true)}>{works.length - shown.length}편 더 보기</button>}
      </Section>

      <CoWorkerRow title="우리 작품에서 함께 출연한 배우" people={ourPeople} />
      <CoWorkerRow title="같은 시즌과 회차에 함께 나온 배우" people={episodePeople} unit="회" />

      {coWorkers.isPending && <Section title="함께 출연한 배우"><div className="muted">대표작 출연진을 모으는 중입니다. 처음에는 몇 초 걸립니다.</div></Section>}
      {coWorkers.isError && <Section title="함께 출연한 배우"><div className="muted">함께 작업한 사람을 불러오지 못했습니다.</div></Section>}
      {coWorkers.data && (
        <>
          <CoWorkerRow title="함께 출연한 배우" people={coWorkers.data.actors} />
          <CoWorkerRow title="함께 작업한 감독" people={coWorkers.data.directors} />
        </>
      )}

      {p.crewWorks.length > 0 && (
        <Section title="제작에 참여한 작품" sub={`${p.crewWorks.length}편`}>
          <Carousel className="similar-strip">
            {p.crewWorks.map((w) => <PosterCard key={`${w.kind}-${w.tmdbId}`} card={w} />)}
          </Carousel>
        </Section>
      )}

      {p.photos.length > 1 && (
        <Section title="사진">
          <Carousel className="similar-strip">
            {p.photos.map((url, i) => (
              <button key={url} type="button" className="photo-item" onClick={() => setPhoto(i)} aria-label={`사진 ${i + 1} 크게 보기`}>
                <img src={url} alt="" loading="lazy" />
              </button>
            ))}
          </Carousel>
        </Section>
      )}
      <PhotoModal photos={p.photos.length > 0 ? p.photos : p.profileUrl ? [p.profileUrl.replace('/w500/', '/w342/')] : []} index={photo} onIndex={setPhoto} name={p.name} />
    </>
  )
}
