package com.sleekydz86.contentmeta.tmdb.infrastructure;

public record TmdbRelationRow(
        String type,
        String kind,
        long id,
        String title,
        String originalTitle,
        String posterPath,
        String date,
        Double vote,
        int rank
) {
}
