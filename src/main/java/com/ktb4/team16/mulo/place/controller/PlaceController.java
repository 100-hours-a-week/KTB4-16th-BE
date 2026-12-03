package com.ktb4.team16.mulo.place.controller;

import static com.ktb4.team16.mulo.place.dto.request.PopularClusterTracksSearchRequest.MAX_CLUSTER_LEVEL;
import static com.ktb4.team16.mulo.place.dto.request.PopularClusterTracksSearchRequest.MIN_CLUSTER_LEVEL;

import com.ktb4.team16.mulo.place.dto.request.MapBoundsQuery;
import com.ktb4.team16.mulo.place.dto.request.PopularClusterTracksSearchRequest;
import com.ktb4.team16.mulo.place.dto.request.PopularTracksSearchRequest;
import com.ktb4.team16.mulo.place.dto.response.AllRecordMarkerResponse;
import com.ktb4.team16.mulo.place.dto.response.AllRecordMarkersResponse;
import com.ktb4.team16.mulo.place.dto.response.PopularMapClustersResponse;
import com.ktb4.team16.mulo.place.dto.response.PopularTracksResponse;
import com.ktb4.team16.mulo.place.exception.InvalidMapBoundsException;
import com.ktb4.team16.mulo.place.message.PlaceMessage;
import com.ktb4.team16.mulo.place.service.PlaceService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/places")
@RequiredArgsConstructor
public class PlaceController {
    private final PlaceService placeService;

    @GetMapping(value = "/popular", params = "!clusterLevel")
    public AllRecordMarkersResponse getAllRecordMarkers(
            @Valid @ModelAttribute MapBoundsQuery query
    ){
        if (!query.hasValidBounds()) {
            throw new InvalidMapBoundsException();
        }

        List<AllRecordMarkerResponse> markers = placeService.getAllRecordMarkersInBounds(query);

        return new AllRecordMarkersResponse(
                PlaceMessage.ALL_RECORD_MARKERS_RETRIEVED.message(),
                markers
        );
    }

    /** 지정한 지도 수준의 화면 범위를 격자별 마커로 반환한다. */
    @Operation(hidden = true) // 공유 경로의 공개 OpenAPI에는 기존 장소별 마커 응답을 표시한다.
    @GetMapping(value = "/popular", params = "clusterLevel")
    public PopularMapClustersResponse getPopularMapClusters(
            @Valid @ModelAttribute MapBoundsQuery viewport,
            @RequestParam @Min(MIN_CLUSTER_LEVEL) @Max(MAX_CLUSTER_LEVEL) int clusterLevel
    ) {
        if (!viewport.hasValidBounds()) {
            throw new InvalidMapBoundsException();
        }
        return new PopularMapClustersResponse(
                PlaceMessage.ALL_RECORD_MARKERS_RETRIEVED.message(),
                placeService.getPopularMapClusters(viewport, clusterLevel)
        );
    }

    @PostMapping(value = "/popular-tracks/search", params = "cluster!=true")
    public PopularTracksResponse searchPopularTracks(
            @Valid @RequestBody PopularTracksSearchRequest request
    ) {
        return new PopularTracksResponse(
                PlaceMessage.POPULAR_TRACKS_RETRIEVED.message(),
                placeService.getPopularTracks(request.placeIds())
        );
    }

    /** 선택한 격자의 화면 내 장소를 기준으로 인기곡 응답을 반환한다. */
    @Operation(hidden = true) // 공유 경로의 공개 OpenAPI에는 기존 장소 ID 목록 요청을 표시한다.
    @PostMapping(value = "/popular-tracks/search", params = "cluster=true")
    public PopularTracksResponse searchPopularClusterTracks(
            @Valid @RequestBody PopularClusterTracksSearchRequest request
    ) {
        return new PopularTracksResponse(
                PlaceMessage.POPULAR_TRACKS_RETRIEVED.message(),
                placeService.getPopularClusterTracks(request)
        );
    }
}
