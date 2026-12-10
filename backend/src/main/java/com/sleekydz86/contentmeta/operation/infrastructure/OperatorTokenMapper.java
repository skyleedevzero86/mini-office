package com.sleekydz86.contentmeta.operation.infrastructure;

import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface OperatorTokenMapper {

    void callOperatorTokenCud(OperatorTokenCudCall call);

    List<OperatorTokenRow> findTokens(@Param("status") String status, @Param("keyword") String keyword,
                                      @Param("offset") int offset, @Param("limit") int limit);

    long countTokens(@Param("status") String status, @Param("keyword") String keyword);

    List<OperatorTokenStatusCount> countByStatus();

    Long findUsableTokenId(@Param("tokenHash") String tokenHash);

    int touch(@Param("tokenId") long tokenId);
}
