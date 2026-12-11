import { http } from './client'

export type ExploreKind = 'movie' | 'tv' | 'person'

export interface ExploreCard {
  kind: ExploreKind
  tmdbId: number
  title: string
  originalTitle: string | null
  date: string | null
  imageUrl: string | null
  backdropUrl: string | null
  voteAverage: number | null
  overview: string | null
  note: string | null
  internalTitleId: number | null
}

export interface ExplorePage {
  page: number
  totalPages: number
  items: ExploreCard[]
}

export interface ExplorePerson {
  tmdbId: number
  name: string
  profileUrl: string | null
  role: string | null
  episodeCount: number | null
}

export interface ExploreVideo {
  name: string
  youtubeKey: string
  type: string
  language: string | null
}

export interface ExploreProvider {
  name: string
  logoUrl: string | null
  method: string
}

export interface ExploreReview {
  author: string
  content: string
  rating: number | null
  createdAt: string
  url: string | null
}

export interface ExploreSeason {
  seasonNo: number
  name: string
  airDate: string | null
  episodeCount: number
  posterUrl: string | null
}

export interface ExploreTitle {
  kind: 'movie' | 'tv'
  tmdbId: number
  internalTitleId: number | null
  title: string
  originalTitle: string | null
  tagline: string | null
  overview: string | null
  posterUrl: string | null
  backdropUrl: string | null
  date: string | null
  runtime: number | null
  status: string | null
  certification: string | null
  voteAverage: number | null
  voteCount: number | null
  genres: string[]
  countries: string[]
  companies: string[]
  makers: ExplorePerson[]
  cast: ExplorePerson[]
  videos: ExploreVideo[]
  seasons: ExploreSeason[]
  similar: ExploreCard[]
  recommendations: ExploreCard[]
  collection: ExploreCard[]
  collectionName: string | null
  keywords: string[]
  providers: ExploreProvider[]
  providerLink: string | null
  reviews: ExploreReview[]
  homepage: string | null
  tmdbUrl: string
}

export interface ExploreEpisode {
  episodeNo: number
  name: string
  overview: string | null
  airDate: string | null
  runtime: number | null
  stillUrl: string | null
  voteAverage: number | null
}

export interface ExploreSeasonDetail {
  seasonNo: number
  name: string
  overview: string | null
  episodes: ExploreEpisode[]
}

export interface ExplorePersonDetail {
  tmdbId: number
  name: string
  knownFor: string | null
  biography: string | null
  birthday: string | null
  deathday: string | null
  birthPlace: string | null
  profileUrl: string | null
  otherNames: string[]
  castWorks: ExploreCard[]
  crewWorks: ExploreCard[]
  photos: string[]
  imdbId: string | null
  instagram: string | null
  tmdbUrl: string
}

export interface ExploreCoStar {
  tmdbId: number
  name: string
  profileUrl: string | null
  sharedCount: number
  sharedTitles: string[]
}

export interface ExploreCoWorkers {
  actors: ExploreCoStar[]
  directors: ExploreCoStar[]
}

export interface ExploreEpisodeDetail {
  seasonNo: number
  episodeNo: number
  name: string
  overview: string | null
  airDate: string | null
  runtime: number | null
  stillUrl: string | null
  voteAverage: number | null
  videos: ExploreVideo[]
  cast: ExplorePerson[]
  crew: ExplorePerson[]
  stills: string[]
}

export type ExploreList = 'trending' | 'popular-movie' | 'popular-tv' | 'now-playing' | 'upcoming' | 'top-movie' | 'top-tv' | 'on-air' | 'sports' | 'news'

export const exploreApi = {
  list: (name: ExploreList, page = 1) => http.get<ExplorePage>(`/api/catalog/tmdb/lists/${name}`, { page }),
  search: (query: string, page = 1) => http.get<ExplorePage>('/api/catalog/tmdb/search', { query, page }),
  title: (kind: 'movie' | 'tv', tmdbId: number) => http.get<ExploreTitle>(`/api/catalog/tmdb/titles/${kind}/${tmdbId}`),
  season: (tmdbId: number, seasonNo: number) => http.get<ExploreSeasonDetail>(`/api/catalog/tmdb/titles/tv/${tmdbId}/seasons/${seasonNo}`),
  episode: (tmdbId: number, seasonNo: number, episodeNo: number) =>
    http.get<ExploreEpisodeDetail>(`/api/catalog/tmdb/titles/tv/${tmdbId}/seasons/${seasonNo}/episodes/${episodeNo}`),
  person: (tmdbId: number) => http.get<ExplorePersonDetail>(`/api/catalog/tmdb/people/${tmdbId}`),
  coWorkers: (tmdbId: number) => http.get<ExploreCoWorkers>(`/api/catalog/tmdb/people/${tmdbId}/co-workers`),
}
