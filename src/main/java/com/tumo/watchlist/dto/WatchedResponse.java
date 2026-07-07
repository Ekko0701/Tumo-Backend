package com.tumo.watchlist.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "관심종목 여부 응답")
public record WatchedResponse(
        @Schema(description = "관심종목 등록 여부", example = "true")
        boolean watched
) {
}
