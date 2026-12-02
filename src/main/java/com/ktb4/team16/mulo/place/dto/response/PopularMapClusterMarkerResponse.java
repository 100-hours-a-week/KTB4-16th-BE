package com.ktb4.team16.mulo.place.dto.response;

import java.math.BigDecimal;

public record PopularMapClusterMarkerResponse(
        int row,
        int column,
        BigDecimal latitude,
        BigDecimal longitude,
        long placeCount,
        long recordsCount
) {
}
