package com.sleekydz86.contentmeta.tmdb.infrastructure;

public record TmdbCreditRow(
        long id,
        String name,
        String originalName,
        String role,
        String department,
        String job,
        String character,
        Integer episodes,
        int order,
        String profilePath
) {
}
