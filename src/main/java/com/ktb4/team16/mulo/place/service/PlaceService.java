package com.ktb4.team16.mulo.place.service;

import static com.ktb4.team16.mulo.place.dto.request.PopularClusterTracksSearchRequest.MIN_CLUSTER_LEVEL;

import com.ktb4.team16.mulo.place.dto.MyPlaceMarkerResponse;
import com.ktb4.team16.mulo.place.dto.PopularTrackAggregateDto;
import com.ktb4.team16.mulo.place.dto.PopularTracksResponseDto;
import com.ktb4.team16.mulo.place.dto.request.MapBoundsQuery;
import com.ktb4.team16.mulo.place.dto.request.PopularClusterTracksSearchRequest;
import com.ktb4.team16.mulo.place.dto.response.AllRecordMarkerResponse;
import com.ktb4.team16.mulo.place.dto.response.PopularMapClusterMarkerResponse;
import com.ktb4.team16.mulo.place.exception.InvalidMapBoundsException;
import com.ktb4.team16.mulo.record.repository.RecordRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PlaceService {

    private final RecordRepository recordRepository;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<AllRecordMarkerResponse> getAllRecordMarkersInBounds(
            MapBoundsQuery query
    ) {
        if (!query.hasValidBounds()) {
            throw new InvalidMapBoundsException();
        }

        return recordRepository.findAllRecordMarkersInBounds(
                query.swLat(), query.swLng(), query.neLat(), query.neLng(), recentRecordsCutoff());
    }

    /** 주어진 화면 범위의 최근 활성 장소를 고정 격자별로 집계한다. */
    @Transactional(readOnly = true)
    public List<PopularMapClusterMarkerResponse> getPopularMapClusters(
            MapBoundsQuery viewport, int clusterLevel
    ) {
        if (!viewport.hasValidBounds()) {
            throw new InvalidMapBoundsException();
        }

        // 격자 크기의 역수는 항상 유한소수여서 DB에서 곱셈으로 정확한 격자 번호를 구한다.
        BigDecimal cellsPerDegree = BigDecimal.ONE.divide(cellSize(clusterLevel));
        return recordRepository.findPopularMapClusters(
                viewport.swLat(), viewport.swLng(), viewport.neLat(), viewport.neLng(),
                cellsPerDegree, recentRecordsCutoff());
    }

    @Transactional(readOnly = true)
    public List<MyPlaceMarkerResponse> getMyPlaceMarkersInBounds(
            Long userId,
            BigDecimal swLat,
            BigDecimal swLng,
            BigDecimal neLat,
            BigDecimal neLng
    ) {
        return recordRepository.findMyPlaceMarkersInBounds(
                userId, swLat, swLng, neLat, neLng);
    }

    /** 최근 7일의 전체 곡 집계에서 순위와 전체 기록 건수를 함께 구성한다. */
    @Transactional(readOnly = true)
    public PopularTracksResponseDto getPopularTracks(List<Long> placeIds) {
        return toPopularTracksResponse(
                recordRepository.findPopularTrackAggregates(placeIds, recentRecordsCutoff()));
    }

    /** viewport와 선택한 격자의 교집합 안에서 인기곡을 조회한다. */
    @Transactional(readOnly = true)
    public PopularTracksResponseDto getPopularClusterTracks(PopularClusterTracksSearchRequest request) {
        MapBoundsQuery viewport = request.viewport();
        if (!viewport.hasValidBounds()) {
            throw new InvalidMapBoundsException();
        }

        BigDecimal step = cellSize(request.clusterLevel().intValueExact());
        BigDecimal cellSwLat = step.multiply(request.row());
        BigDecimal cellSwLng = step.multiply(request.column());
        return toPopularTracksResponse(recordRepository.findPopularTrackAggregatesInCluster(
                viewport.swLat(), viewport.swLng(), viewport.neLat(), viewport.neLng(),
                cellSwLat, cellSwLng, cellSwLat.add(step), cellSwLng.add(step), recentRecordsCutoff()));
    }

    /** 지도 확대 수준에 대응하는 격자 한 변의 길이를 도 단위로 계산한다. */
    private BigDecimal cellSize(int clusterLevel) {
        return BigDecimal.valueOf(1L << (clusterLevel - MIN_CLUSTER_LEVEL), 2);
    }

    /** 기존 인기 장소·곡 조회와 같은 JVM 시간대의 최근 7일 경계를 계산한다. */
    private LocalDateTime recentRecordsCutoff() {
        return LocalDateTime.now(clock.withZone(ZoneId.systemDefault())).minusDays(7);
    }

    /** 쿼리가 정렬한 곡의 순위를 매기고 각 집계 건수를 전체 기록 건수로 합산한다. */
    private PopularTracksResponseDto toPopularTracksResponse(List<PopularTrackAggregateDto> aggregates) {
        // LIMIT 없는 전체 집계이므로 각 기록이 포함된 그룹의 건수를 합해 중복 COUNT를 생략한다.
        long recordCount = aggregates.stream().mapToLong(PopularTrackAggregateDto::count).sum();

        List<PopularTracksResponseDto.Music> music = new ArrayList<>(aggregates.size());
        for (int index = 0; index < aggregates.size(); index++) {
            PopularTrackAggregateDto aggregate = aggregates.get(index);
            music.add(new PopularTracksResponseDto.Music(
                    index + 1,
                    aggregate.musicTrackId(),
                    aggregate.title(),
                    aggregate.artistName(),
                    aggregate.count(),
                    aggregate.externalUrl()
            ));
        }

        return new PopularTracksResponseDto(recordCount, music);
    }
}
