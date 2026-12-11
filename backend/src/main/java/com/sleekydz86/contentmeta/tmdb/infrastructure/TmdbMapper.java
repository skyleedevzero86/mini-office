package com.sleekydz86.contentmeta.tmdb.infrastructure;

import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface TmdbMapper {

    void callTitleTmdbApply(TmdbApplyCall call);

    void callTitleTmdbApplyRevert(TmdbApplyRevertCall call);

    void callTitleTmdbCreditApply(TmdbCreditCall call);

    void callPersonTmdbProfileApply(PersonProfileCall call);

    List<Long> findTmdbPeopleForProfile(@Param("onlyMissing") boolean onlyMissing, @Param("limit") int limit);

    void callTitleTmdbRelationApply(TmdbRelationCall call);

    List<RelationCandidateRow> findRelationCandidates(@Param("limit") int limit);

    List<Long> findTitlesForCredits(@Param("onlyMissing") boolean onlyMissing, @Param("limit") int limit);

    void callTitleTmdbEpisodeCreditApply(TmdbEpisodeCreditCall call);

    List<Long> findTvTitlesForEpisodeCredits(@Param("onlyMissing") boolean onlyMissing, @Param("limit") int limit);
}
