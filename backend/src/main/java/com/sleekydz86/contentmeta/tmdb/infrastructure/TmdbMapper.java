package com.sleekydz86.contentmeta.tmdb.infrastructure;

import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface TmdbMapper {

    void callTitleTmdbApply(TmdbApplyCall call);

    void callTitleTmdbCreditApply(TmdbCreditCall call);

    List<Long> findTitlesForCredits(@Param("onlyMissing") boolean onlyMissing, @Param("limit") int limit);
}
