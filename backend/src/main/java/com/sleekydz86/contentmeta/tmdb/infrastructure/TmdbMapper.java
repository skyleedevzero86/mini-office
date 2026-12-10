package com.sleekydz86.contentmeta.tmdb.infrastructure;

import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface TmdbMapper {

    void callTitleTmdbApply(TmdbApplyCall call);

    void callTitleTmdbCreditApply(TmdbCreditCall call);

    void callTitleTmdbRelationApply(TmdbRelationCall call);

    List<RelationCandidateRow> findRelationCandidates(@Param("limit") int limit);

    List<Long> findTitlesForCredits(@Param("onlyMissing") boolean onlyMissing, @Param("limit") int limit);
}
