package com.ktb4.team16.mulo.place.dto.response;

import java.util.List;

public record PopularMapClustersResponse(
        String message,
        List<PopularMapClusterMarkerResponse> data
) {
}
