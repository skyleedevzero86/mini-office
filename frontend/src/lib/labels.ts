
export const titleTypeLabel: Record<string, string> = {
  MOVIE: '영화',
  SERIES: '시리즈',
  MOVIE_ANIMATION: '애니메이션 영화',
  SERIES_ANIMATION: '애니메이션 시리즈',
}

export const titleStatusLabel: Record<string, string> = {
  RELEASED: '공개됨',
  RETURNING: '방영 중',
  ENDED: '완결',
  PLANNED: '공개 예정',
  CANCELED: '중단',
  DELETED: '예전 시스템에서 삭제됨',
}

export const runStatusLabel: Record<string, string> = {
  CREATED: '대기',
  RUNNING: '실행 중',
  COMPLETED: '완료',
  COMPLETED_WITH_ISSUES: '완료, 확인할 문제 있음',
  FAILED: '실패',
}

export const modeLabel: Record<string, string> = {
  BACKFILL: '기존 자료 옮기기',
  SYNC: '바뀐 내용 옮기기',
  VERIFY: '옮긴 자료 맞춰 보기',
}

export const jobLabel: Record<string, string> = {
  LEGACY_SYNC: '바뀐 내용 옮기기',
  LEGACY_VERIFY: '옮긴 자료 맞춰 보기',
  QUALITY_CHECK: '데이터 품질 점검',
}

export const roleLabel: Record<string, string> = {
  DIRECTOR: '감독',
  CREATOR: '원작·기획',
  WRITER: '각본',
  CAST: '출연',
}

export const issueTypeLabel: Record<string, string> = {
  REQUIRED_MISSING: '필수값 없음',
  INVALID_FORMAT: '형식 오류',
  CODE_MAPPING_FAILED: '분류 값을 찾지 못함',
  DUPLICATE_SOURCE_KEY: '예전 번호 중복',
  DUPLICATE_EXTERNAL_ID: '외부 ID 중복',
  EXTERNAL_ID_MISSING: '외부 ID 없음',
  EPISODE_RANGE_INVALID: '회차 범위 오류',
}

export const sourceTableLabel: Record<string, string> = {
  movies: '영화',
  MergedTVShow: 'TV (MergedTVShow)',
  cartoon_video: '애니메이션',
}

export const providerLabel: Record<string, string> = {
  TMDB_MOVIE: 'TMDB 영화',
  TMDB_TV: 'TMDB TV',
  TMDB_PERSON: 'TMDB 인물',
  IMDB: 'IMDb',
  KOBIS: 'KOBIS',
}

export function providerLink(provider: string, id: string): string | null {
  switch (provider) {
    case 'TMDB_MOVIE': return `https://www.themoviedb.org/movie/${id}`
    case 'TMDB_TV': return `https://www.themoviedb.org/tv/${id}`
    case 'TMDB_PERSON': return `https://www.themoviedb.org/person/${id}`
    case 'IMDB': return id.startsWith('nm') ? `https://www.imdb.com/name/${id}/` : `https://www.imdb.com/title/${id}/`
    default: return null
  }
}

export const label = (map: Record<string, string>, code: string | null | undefined) => (code ? map[code] ?? code : '-')

export const sourceLabel: Record<string, string> = {
  LEGACY: '예전 시스템',
  TMDB: 'TMDB에서 가져옴',
  MANUAL: '운영자 수정',
  API: '외부 사이트에서 찾음',
}

export const readSourceLabel = (value: string | undefined) => (value === 'NEW' ? '새 시스템' : '예전 시스템')

export const languageLabel: Record<string, string> = {
  ko: '한국어',
  en: '영어',
  ja: '일본어',
  zh: '중국어',
  es: '스페인어',
  fr: '프랑스어',
  de: '독일어',
}

export const languageName = (code: string | null | undefined) => (code ? languageLabel[code] ?? code : '-')

export const countryLabel: Record<string, string> = {
  KR: '한국', US: '미국', GB: '영국', JP: '일본', CN: '중국', FR: '프랑스', DE: '독일', ES: '스페인', IT: '이탈리아', CA: '캐나다', AU: '호주', IN: '인도', NZ: '뉴질랜드', TW: '대만', HK: '홍콩',
}
