package com.sleekydz86.contentmeta.tmdb.application;

import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

public final class TmdbViews {

    private TmdbViews() {
    }

    @Schema(description = "TMDB 설정 상태입니다.")
    public record Status(
            @Schema(description = "서버에 TMDB 키가 설정되어 있으면 true입니다. 환경변수 TMDB_API_KEY가 비어 있으면 false입니다.", example = "true")
            boolean configured,
            @Schema(description = "TMDB를 부를 때 쓰는 언어입니다. 기본값은 ko-KR입니다.", example = "ko-KR")
            String language
    ) {
    }

    @Schema(description = "TMDB 출연자 한 명입니다.")
    public record Person(
            @Schema(description = "TMDB 인물 ID입니다.", example = "1253360")
            long tmdbPersonId,
            @Schema(description = "인물 이름입니다. TMDB가 서버 설정 언어로 준 값입니다.", example = "윤계상")
            String name,
            @Schema(description = "배역 이름입니다. 없으면 비어 있습니다.", example = "강이안")
            String character,
            @Schema(description = "인물 사진 주소입니다. 가로 185 크기의 TMDB 이미지 주소이고 사진이 없으면 비어 있습니다.", example = "https://image.tmdb.org/t/p/w185/abc123.jpg")
            String profileUrl
    ) {
    }

    @Schema(description = "작품에 연결된 TMDB 상세입니다. 키가 없거나 연결이 없으면 configured와 linked만 채우고 나머지 값은 비어 있으며 목록은 빈 목록입니다.")
    public record Title(
            @Schema(description = "서버에 TMDB 키가 설정되어 있으면 true입니다.", example = "true")
            boolean configured,
            @Schema(description = "작품에 TMDB_MOVIE나 TMDB_TV 외부 ID가 연결되어 있어 TMDB 상세를 불러왔으면 true입니다.", example = "true")
            boolean linked,
            @Schema(description = "불러온 TMDB 종류입니다. TMDB_MOVIE는 영화, TMDB_TV는 시리즈입니다. 연결이 없으면 비어 있습니다.",
                    example = "TMDB_MOVIE", allowableValues = {"TMDB_MOVIE", "TMDB_TV"})
            String provider,
            @Schema(description = "TMDB 영화 ID나 TMDB 시리즈 ID입니다.", example = "585511")
            Long tmdbId,
            @Schema(description = "서버 설정 언어로 받은 제목입니다.", example = "유체이탈자")
            String title,
            @Schema(description = "TMDB의 원제입니다. 새 메타의 원제를 바꾸지 않습니다.", example = "유체이탈자")
            String originalTitle,
            @Schema(description = "서버 설정 언어로 받은 줄거리입니다.", example = "정체불명의 사고 뒤 12시간마다 다른 사람의 몸에서 깨어나는 남자가 자신을 쫓는 이들을 추적합니다.")
            String overview,
            @Schema(description = "홍보 문구입니다. 없으면 비어 있습니다.", example = "나를 쫓는 자, 나는 누구인가")
            String tagline,
            @Schema(description = "TMDB 포스터 경로입니다. 빗금으로 시작하는 파일 경로이고 없으면 비어 있습니다.", example = "/abc123.jpg")
            String posterPath,
            @Schema(description = "포스터 주소입니다. 가로 500 크기의 TMDB 이미지 주소이고 없으면 비어 있습니다.", example = "https://image.tmdb.org/t/p/w500/abc123.jpg")
            String posterUrl,
            @Schema(description = "배경 이미지 주소입니다. 가로 1280 크기의 TMDB 이미지 주소이고 없으면 비어 있습니다.", example = "https://image.tmdb.org/t/p/w1280/def456.jpg")
            String backdropUrl,
            @Schema(description = "TMDB의 공개일입니다. 영화는 개봉일, 시리즈는 첫 방영일이고 연월일 글자 그대로입니다. 없으면 비어 있습니다. 새 메타의 공개일을 바꾸지 않습니다.", example = "2021-11-24")
            String releaseDate,
            @Schema(description = "상영 시간입니다. 분 단위이고 시리즈는 첫 번째 회차 길이입니다. 없으면 비어 있습니다. 새 메타의 상영 시간을 바꾸지 않습니다.", example = "108")
            Integer runtime,
            @Schema(description = "TMDB 평점입니다. 10점 만점입니다.", example = "6.4")
            Double voteAverage,
            @Schema(description = "TMDB 평가 수입니다.", example = "150")
            Integer voteCount,
            @ArraySchema(arraySchema = @Schema(description = "TMDB 장르 이름 목록입니다. 서버 설정 언어로 받은 이름입니다."), schema = @Schema(example = "액션"))
            List<String> genres,
            @ArraySchema(arraySchema = @Schema(description = "영화는 감독 이름 목록입니다. 시리즈는 기획자 이름 목록이고, 기획자가 없으면 감독 이름 목록입니다."), schema = @Schema(example = "윤재근"))
            List<String> directors,
            @Schema(description = "출연자 목록입니다. TMDB 순서대로 최대 12명입니다.")
            List<Person> cast,
            @Schema(description = "TMDB가 알려 준 IMDb ID입니다. 없으면 비어 있습니다.", example = "tt12345678")
            String imdbId,
            @Schema(description = "공식 누리집 주소입니다. 없으면 비어 있습니다.", example = "https://example.com/spiritwalker")
            String homepage,
            @Schema(description = "TMDB 작품 쪽 주소입니다.", example = "https://www.themoviedb.org/movie/585511")
            String tmdbUrl,
            @Schema(description = "TMDB가 준 상태 글자 그대로입니다. 영화는 Released 같은 값, 시리즈는 Ended 같은 값입니다. 새 메타의 상태를 바꾸지 않습니다.", example = "Released")
            String status,
            @Schema(description = "시리즈의 시즌 수입니다. 영화이면 비어 있습니다.", example = "2")
            Integer seasons,
            @Schema(description = "시리즈의 전체 회차 수입니다. 영화이면 비어 있습니다.", example = "16")
            Integer episodes,
            @ArraySchema(arraySchema = @Schema(description = "시리즈를 방영한 방송사나 서비스 이름 목록입니다. 영화이면 빈 목록입니다."), schema = @Schema(example = "Netflix"))
            List<String> networks,
            @Schema(description = "유튜브 예고편 목록입니다. 한국어를 먼저, 그다음 영어를 두고 최대 5개입니다.")
            List<Trailer> trailers
    ) {

        public static Title notConfigured() {
            return new Title(false, false, null, null, null, null, null, null, null, null, null, null, null, null, null,
                    List.of(), List.of(), List.of(), null, null, null, null, null, null, List.of(), List.of());
        }

        public static Title notLinked() {
            return new Title(true, false, null, null, null, null, null, null, null, null, null, null, null, null, null,
                    List.of(), List.of(), List.of(), null, null, null, null, null, null, List.of(), List.of());
        }
    }

    @Schema(description = "TMDB 출연진 저장 결과입니다.")
    public record CreditResult(
            @Schema(description = "작품 번호입니다.", example = "9")
            long titleId,
            @Schema(description = "TMDB에서 받은 줄 수입니다. 한 사람이 배역을 여럿 맡으면 줄도 여럿입니다.", example = "180")
            int received,
            @Schema(description = "같은 줄을 합친 뒤 저장한 줄 수입니다.", example = "176")
            int saved
    ) {
    }

    @Schema(description = "TMDB 출연진과 관계 한꺼번에 받기의 진행 상태입니다. 서버를 다시 띄우면 IDLE로 돌아갑니다.")
    public record CreditCollectProgress(
            @Schema(description = "IDLE 아직 돌린 적 없음, RUNNING 받는 중, DONE 끝남, FAILED 중간에 멈춤입니다.", example = "RUNNING",
                    allowableValues = {"IDLE", "RUNNING", "DONE", "FAILED"})
            String status,
            @Schema(description = "true이면 출연진을 아직 받지 않은 작품만 골랐습니다.", example = "true")
            boolean onlyMissing,
            @Schema(description = "받으려고 고른 작품 수입니다.", example = "122")
            int total,
            @Schema(description = "지금까지 처리한 작품 수입니다. 성공과 실패를 합한 값입니다.", example = "40")
            int done,
            @Schema(description = "저장에 성공한 작품 수입니다.", example = "39")
            int succeeded,
            @Schema(description = "저장한 출연진 줄 수를 모두 더한 값입니다.", example = "3100")
            int savedRows,
            @Schema(description = "저장한 비슷한 작품과 추천 작품 줄 수를 모두 더한 값입니다.", example = "2400")
            int savedRelations,
            @Schema(description = "실패한 작품과 이유입니다. 없으면 빈 목록입니다.")
            List<BulkCreditFailure> failed,
            @Schema(description = "시작한 때입니다. 돌린 적이 없으면 null입니다.", nullable = true)
            Instant startedAt,
            @Schema(description = "끝난 때입니다. 받는 중이면 null입니다.", nullable = true)
            Instant finishedAt,
            @Schema(description = "중간에 멈춘 이유입니다. 멈추지 않았으면 null입니다.", nullable = true)
            String message
    ) {
        public static CreditCollectProgress idle() {
            return new CreditCollectProgress("IDLE", true, 0, 0, 0, 0, 0, List.of(), null, null, null);
        }
    }

    @Schema(description = "출연진 저장에 실패한 작품 하나입니다.")
    public record BulkCreditFailure(
            @Schema(description = "작품 번호입니다.", example = "12")
            long titleId,
            @Schema(description = "실패한 이유입니다.", example = "TMDB 응답을 받지 못했습니다.")
            String reason
    ) {
    }

    @Schema(description = "TMDB 시리즈 하나의 회차별 출연진을 저장한 결과입니다.")
    public record EpisodeCreditResult(
            @Schema(description = "작품 번호입니다.", example = "11")
            long titleId,
            @Schema(description = "TMDB 시리즈 번호입니다.", example = "85937")
            long tmdbId,
            @Schema(description = "저장한 시즌 수입니다.", example = "2")
            int seasons,
            @Schema(description = "출연진을 받은 회차 수입니다.", example = "16")
            int episodes,
            @Schema(description = "저장한 회차별 출연 줄 수입니다.", example = "240")
            int saved
    ) {
    }

    @Schema(description = "TMDB 회차별 출연진을 뒤에서 한꺼번에 받는 작업의 진행 상황입니다.")
    public record EpisodeCreditProgress(
            @Schema(description = "IDLE 한 번도 돌리지 않음, RUNNING 받는 중, DONE 끝남, FAILED 중간에 멈춤입니다.", example = "RUNNING")
            String status,
            @Schema(description = "아직 받지 않은 작품만 골랐으면 true입니다.", example = "true")
            boolean onlyMissing,
            @Schema(description = "고른 시리즈 수입니다.", example = "34")
            int total,
            @Schema(description = "처리한 시리즈 수입니다.", example = "10")
            int done,
            @Schema(description = "저장에 성공한 시리즈 수입니다.", example = "10")
            int succeeded,
            @Schema(description = "출연진을 받은 회차 수입니다.", example = "420")
            int episodes,
            @Schema(description = "저장한 회차별 출연 줄 수입니다.", example = "5100")
            int saved,
            @Schema(description = "실패한 작품과 사유입니다.")
            List<EpisodeCreditFailure> failed,
            @Schema(description = "시작한 때입니다.", nullable = true)
            Instant startedAt,
            @Schema(description = "끝난 때입니다.", nullable = true)
            Instant finishedAt,
            @Schema(description = "중간에 멈췄을 때 사유입니다.", nullable = true)
            String message
    ) {
        public static EpisodeCreditProgress idle() {
            return new EpisodeCreditProgress("IDLE", true, 0, 0, 0, 0, 0, List.of(), null, null, null);
        }
    }

    @Schema(description = "TMDB 회차별 출연진을 받지 못한 작품 하나입니다.")
    public record EpisodeCreditFailure(
            @Schema(description = "작품 번호입니다.", example = "11")
            long titleId,
            @Schema(description = "실패 사유입니다.")
            String reason
    ) {
    }

    @Schema(description = "TMDB 인물 정보를 뒤에서 한꺼번에 받는 작업의 진행 상황입니다.")
    public record PersonCollectProgress(
            @Schema(description = "IDLE 한 번도 돌리지 않음, RUNNING 받는 중, DONE 끝남, FAILED 중간에 멈춤입니다.", example = "RUNNING")
            String status,
            @Schema(description = "아직 받지 않은 인물만 골랐으면 true입니다.", example = "true")
            boolean onlyMissing,
            @Schema(description = "고른 인물 수입니다.", example = "300")
            int total,
            @Schema(description = "처리한 인물 수입니다.", example = "120")
            int done,
            @Schema(description = "저장에 성공한 인물 수입니다.", example = "118")
            int succeeded,
            @Schema(description = "저장한 출연작 줄 수입니다.", example = "5400")
            int savedWorks,
            @Schema(description = "실패한 인물과 사유입니다.")
            List<PersonCollectFailure> failed,
            @Schema(description = "시작한 때입니다.", nullable = true)
            Instant startedAt,
            @Schema(description = "끝난 때입니다.", nullable = true)
            Instant finishedAt,
            @Schema(description = "중간에 멈췄을 때 사유입니다.", nullable = true)
            String message
    ) {
        public static PersonCollectProgress idle() {
            return new PersonCollectProgress("IDLE", true, 0, 0, 0, 0, List.of(), null, null, null);
        }
    }

    @Schema(description = "TMDB 인물 정보를 받지 못한 인물 하나입니다.")
    public record PersonCollectFailure(
            @Schema(description = "TMDB 인물 번호입니다.", example = "1253360")
            long tmdbPersonId,
            @Schema(description = "실패 사유입니다.")
            String reason
    ) {
    }

    @Schema(description = "TMDB 인물 정보를 저장한 결과입니다.")
    public record PersonProfileResult(
            @Schema(description = "TMDB 인물 번호입니다.", example = "1253360")
            long tmdbPersonId,
            @Schema(description = "TMDB 인물 이름입니다.", example = "손석구")
            String name,
            @Schema(description = "저장한 출연작과 제작 참여작 줄 수입니다.", example = "42")
            int savedWorks,
            @Schema(description = "저장 내역입니다. 소개 저장, IMDb 번호 연결이나 건너뜀, 출연작 줄 수가 들어갑니다.")
            String note
    ) {
    }

    @Schema(description = "TMDB 반영 전에 항목마다 지금 값과 TMDB 값을 견준 결과입니다.")
    public record ApplyPreview(
            @Schema(description = "작품 번호입니다.", example = "9")
            long titleId,
            @Schema(description = "연결된 TMDB 종류입니다.", example = "TMDB_TV")
            String provider,
            @Schema(description = "연결된 TMDB 번호입니다.", example = "1399")
            long tmdbId,
            @Schema(description = "포스터, IMDb 번호, 영어 제목과 줄거리 세 항목입니다.")
            List<PreviewItem> items
    ) {
    }

    @Schema(description = "반영할 항목 하나의 바꾸기 전과 후입니다.")
    public record PreviewItem(
            @Schema(description = "항목 이름입니다. 반영할 때 fields 에 이 값을 넣습니다.", example = "POSTER", allowableValues = {"POSTER", "IMDB", "EN_LOCALIZATION"})
            String field,
            @Schema(description = "화면에 보일 항목 이름입니다.", example = "포스터")
            String label,
            @Schema(description = "지금 값입니다. 없으면 null입니다. 영어 제목과 줄거리는 줄바꿈으로 이어 붙입니다.", nullable = true)
            String current,
            @Schema(description = "TMDB 값입니다. 없으면 null입니다.", nullable = true)
            String tmdb,
            @Schema(description = "CHANGE 반영하면 바뀜, SAME 같음, KEEP 지키는 값이라 바꾸지 않음, BLOCKED 다른 작품과 겹쳐 못 바꿈, NONE TMDB 값 없음입니다.",
                    example = "CHANGE", allowableValues = {"CHANGE", "SAME", "KEEP", "BLOCKED", "NONE"})
            String action,
            @Schema(description = "결과를 풀어 쓴 말입니다.", example = "포스터를 바꿉니다.")
            String reason
    ) {
    }

    @Schema(description = "유튜브 예고편 하나입니다.")
    public record Trailer(
            @Schema(description = "예고편 이름입니다.", example = "공식 예고편")
            String name,
            @Schema(description = "유튜브 영상 번호입니다.", example = "KPLWWIOCOOQ")
            String youtubeKey,
            @Schema(description = "예고편 언어입니다. 모르면 비어 있습니다.", example = "ko")
            String language
    ) {
    }

    @Schema(description = "TMDB 연결 후보 하나입니다.")
    public record Candidate(
            @Schema(description = "후보의 제공처입니다. 영화 검색이면 TMDB_MOVIE, 시리즈 검색이면 TMDB_TV입니다. 외부 ID 연결 주소의 provider에 그대로 씁니다.",
                    example = "TMDB_MOVIE", allowableValues = {"TMDB_MOVIE", "TMDB_TV"})
            String provider,
            @Schema(description = "TMDB 영화 ID나 TMDB 시리즈 ID입니다. 외부 ID 연결 주소의 externalId에 그대로 씁니다.", example = "585511")
            long tmdbId,
            @Schema(description = "서버 설정 언어로 받은 제목입니다.", example = "유체이탈자")
            String title,
            @Schema(description = "TMDB의 원제입니다.", example = "유체이탈자")
            String originalTitle,
            @Schema(description = "영화는 개봉일, 시리즈는 첫 방영일입니다. TMDB가 준 연월일 글자 그대로이고 없으면 비어 있거나 빈 글자입니다.", example = "2021-11-24")
            String date,
            @Schema(description = "포스터 주소입니다. 가로 185 크기의 TMDB 이미지 주소이고 없으면 비어 있습니다.", example = "https://image.tmdb.org/t/p/w185/abc123.jpg")
            String posterUrl,
            @Schema(description = "서버 설정 언어로 받은 줄거리입니다.", example = "정체불명의 사고 뒤 12시간마다 다른 사람의 몸에서 깨어나는 남자가 자신을 쫓는 이들을 추적합니다.")
            String overview,
            @Schema(description = "TMDB 평점입니다. 10점 만점입니다.", example = "6.4")
            Double voteAverage,
            @Schema(description = "이 TMDB ID가 이미 작품에 연결되어 있으면 그 작품 ID입니다. 아직 어느 작품에도 연결되지 않았으면 비어 있습니다.", example = "1")
            Long linkedTitleId,
            @Schema(description = "한국 개봉일입니다. 영화 후보 가운데 앞쪽 5건만 TMDB 상세를 더 불러 채웁니다. 한국 극장 개봉일을 먼저 쓰고 없으면 한국의 다른 공개일 가운데 가장 이른 날을 씁니다. 시리즈이거나 TMDB에 한국 공개일이 없거나 상세를 불러오지 못하면 비어 있습니다.", example = "2021-11-24")
            String koreaReleaseDate,
            @Schema(description = "상영 시간입니다. 분 단위입니다. 앞쪽 5건만 TMDB 상세를 더 불러 채우고 시리즈는 회차 하나의 상영 시간입니다. 모르면 비어 있습니다.", example = "108")
            Integer runtimeMin,
            @Schema(description = "TMDB가 알려 준 IMDb ID입니다. 앞쪽 5건만 TMDB 상세를 더 불러 채웁니다. 모르면 비어 있습니다.", example = "tt12345678")
            String imdbId
    ) {
    }

    @Schema(description = "TMDB 정보 반영 결과입니다.")
    public record ApplyResult(
            @Schema(description = "반영한 작품 ID입니다.", example = "1")
            long titleId,
            @Schema(description = "프로시저가 남긴 반영 내역입니다. 항목마다 세미콜론으로 끊습니다. 포스터 반영, 포스터 같음, IMDB 연결, IMDB 이미 연결됨, 다른 대상에 연결되어 있어 건너뜀, IMDB 형식 오류로 건너뜀, 영어 현지화 등록, 영어 현지화 갱신, 영어 줄거리 채움, 영어 현지화는 레거시 값 유지, 영어 현지화는 운영자 값 유지 같은 문구가 들어갑니다.",
                    example = "포스터 반영; IMDB tt12345678 연결; 영어 현지화 등록; ")
            String note,
            @Schema(description = "TMDB가 준 포스터 경로입니다. 서버 설정 언어 값이 없으면 영어 값을 씁니다. 실제로 바뀌었는지는 note로 확인합니다. 없으면 비어 있습니다.", example = "/abc123.jpg")
            String posterPath,
            @Schema(description = "TMDB가 알려 준 IMDb ID입니다. 실제로 연결되었는지는 note로 확인합니다. 없으면 비어 있습니다.", example = "tt12345678")
            String imdbId
    ) {
    }

    @Schema(description = "TMDB에는 있는데 내부에 없는 회차 하나입니다. 승인을 받아 넣을 초안입니다.")
    public record EpisodeDraft(
            @Schema(description = "회차 번호입니다.", example = "3")
            int episodeNo,
            @Schema(description = "TMDB 회차 제목입니다. TMDB가 서버 설정 언어로 준 값입니다.", example = "Lord Snow")
            String episodeName,
            @Schema(description = "방영일입니다. 모르면 비어 있습니다.", example = "2011-05-01")
            String airDate,
            @Schema(description = "회차 길이입니다. 분 단위이고 모르면 비어 있습니다.", example = "58")
            Integer runtimeMin
    ) {
    }

    @Schema(description = "TMDB 시즌 회차와 내부 회차를 견준 결과입니다.")
    public record EpisodeGap(
            @Schema(description = "작품 ID입니다.", example = "9")
            long titleId,
            @Schema(description = "연결된 TMDB 시리즈 ID입니다.", example = "1399")
            long tmdbId,
            @Schema(description = "시즌 번호입니다.", example = "1")
            int seasonNo,
            @Schema(description = "TMDB 시즌 이름입니다.", example = "Season 1")
            String seasonName,
            @Schema(description = "TMDB 시즌 첫 방영일입니다.", example = "2011-04-17")
            String seasonAirDate,
            @Schema(description = "내부에 이 시즌이 이미 있으면 true입니다.", example = "false")
            boolean seasonExists,
            @Schema(description = "내부 시즌에 적힌 원본 회차 수입니다. 시즌이 없거나 비어 있으면 비어 있습니다.", example = "10")
            Integer recordedEpisodes,
            @Schema(description = "TMDB 회차 수입니다.", example = "10")
            int tmdbEpisodes,
            @Schema(description = "내부 회차 수입니다.", example = "0")
            int internalEpisodes,
            @Schema(description = "TMDB에는 있는데 내부에 없는 회차 목록입니다. 회차 번호 순서입니다.")
            List<EpisodeDraft> missing,
            @ArraySchema(arraySchema = @Schema(description = "내부에는 있는데 TMDB에 없는 회차 번호 목록입니다. 넣지도 지우지도 않고 알려만 줍니다."),
                    schema = @Schema(example = "11"))
            List<Integer> extra
    ) {
    }
}
