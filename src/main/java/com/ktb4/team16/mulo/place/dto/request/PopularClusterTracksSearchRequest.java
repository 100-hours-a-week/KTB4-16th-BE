package com.ktb4.team16.mulo.place.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record PopularClusterTracksSearchRequest(
        @NotNull(message = "SW_LAT_REQUIRED")
        @DecimalMin(value = "-90", message = "INVALID_LATITUDE")
        @DecimalMax(value = "90", message = "INVALID_LATITUDE")
        BigDecimal swLat,
        @NotNull(message = "SW_LNG_REQUIRED")
        @DecimalMin(value = "-180", message = "INVALID_LONGITUDE")
        @DecimalMax(value = "180", message = "INVALID_LONGITUDE")
        BigDecimal swLng,
        @NotNull(message = "NE_LAT_REQUIRED")
        @DecimalMin(value = "-90", message = "INVALID_LATITUDE")
        @DecimalMax(value = "90", message = "INVALID_LATITUDE")
        BigDecimal neLat,
        @NotNull(message = "NE_LNG_REQUIRED")
        @DecimalMin(value = "-180", message = "INVALID_LONGITUDE")
        @DecimalMax(value = "180", message = "INVALID_LONGITUDE")
        BigDecimal neLng,
        // JSON 소수 입력은 자르지 않고 검증 단계에서 거절한다.
        @NotNull(message = "CLUSTER_LEVEL_REQUIRED")
        @Digits(integer = 2, fraction = 0, message = "INVALID_CLUSTER_LEVEL")
        @Min(value = MIN_CLUSTER_LEVEL, message = "INVALID_CLUSTER_LEVEL")
        @Max(value = MAX_CLUSTER_LEVEL, message = "INVALID_CLUSTER_LEVEL")
        BigDecimal clusterLevel,
        @NotNull(message = "CLUSTER_ROW_REQUIRED")
        @Digits(integer = 10, fraction = 0, message = "INVALID_CLUSTER_ROW")
        @Min(value = Integer.MIN_VALUE, message = "INVALID_CLUSTER_ROW")
        @Max(value = Integer.MAX_VALUE, message = "INVALID_CLUSTER_ROW")
        BigDecimal row,
        @NotNull(message = "CLUSTER_COLUMN_REQUIRED")
        @Digits(integer = 10, fraction = 0, message = "INVALID_CLUSTER_COLUMN")
        @Min(value = Integer.MIN_VALUE, message = "INVALID_CLUSTER_COLUMN")
        @Max(value = Integer.MAX_VALUE, message = "INVALID_CLUSTER_COLUMN")
        BigDecimal column
) {
    public static final int MIN_CLUSTER_LEVEL = 7;
    public static final int MAX_CLUSTER_LEVEL = 14;

    /** 지도에서 이 격자를 조회할 때 사용한 화면 범위를 반환한다. */
    public MapBoundsQuery viewport() {
        return new MapBoundsQuery(swLat, swLng, neLat, neLng);
    }
}
