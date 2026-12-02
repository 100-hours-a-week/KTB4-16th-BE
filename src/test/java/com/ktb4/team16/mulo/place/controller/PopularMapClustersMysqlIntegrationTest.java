package com.ktb4.team16.mulo.place.controller;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.sql.Statement;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest
@Transactional
class PopularMapClustersMysqlIntegrationTest {
    private static final String MARKERS_URL = "/api/places/popular";
    private static final String TRACKS_URL = "/api/places/popular-tracks/search";
    private static final String BOUNDS = """
            "swLat":-37.500,"swLng":-126.997,"neLat":-37.490,"neLng":-126.992
            """;
    private static final Clock FIXED_CLOCK = Clock.fixed(
            Instant.parse("2026-11-24T04:00:00Z"), ZoneId.systemDefault());
    private static final LocalDateTime CUTOFF = LocalDateTime.now(FIXED_CLOCK).minusDays(7);

    @Autowired private JdbcTemplate jdbc;
    @Autowired private WebApplicationContext context;
    @TestBean private Clock clock;

    private MockMvc mvc;
    private long userId;

    // 7일 경계를 실제 DB 초 단위로 고정한다.
    static Clock clock() {
        return FIXED_CLOCK;
    }

    // 실제 MVC·보안 설정을 사용하고 테스트마다 기록 소유자를 준비한다.
    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        userId = insert("INSERT INTO users (email, password_hash, nickname) VALUES (?, ?, ?)",
                "cluster-" + suffix + "@example.test", "test-password-hash", "cl" + suffix);
    }

    // 음수 격자와 viewport 경계에 걸린 장소만 집계하며 장소별 API 응답도 유지한다.
    @Test
    void groupsDistinctPlacesWithExactCellAndViewportEdges() throws Exception {
        long track = track("Visible");
        long southwest = place("-37.5000000", "-126.9970000");
        long lastInCell = place("-37.4900001", "-126.9930000");
        long northeast = place("-37.4900000", "-126.9920000");
        record(southwest, track, CUTOFF, null);
        record(southwest, track, CUTOFF.plusSeconds(1), null);
        record(lastInCell, track, CUTOFF.plusSeconds(1), null);
        record(northeast, track, CUTOFF.plusSeconds(1), null);
        record(place("-37.4990000", "-126.9980000"), track, CUTOFF, null);
        record(place("-37.4990000", "-126.9940000"), track, CUTOFF.minusSeconds(1), null);
        record(place("-37.4980000", "-126.9940000"), track, CUTOFF, CUTOFF.plusDays(1));

        mvc.perform(get(MARKERS_URL)
                        .param("swLat", "-37.500").param("swLng", "-126.997")
                        .param("neLat", "-37.490").param("neLng", "-126.992")
                        .param("clusterLevel", "7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].row").value(-3750))
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].column").value(-12700))
                .andExpect(jsonPath("$.data[0].latitude").value(-37.49500005))
                .andExpect(jsonPath("$.data[0].longitude").value(-126.995))
                .andExpect(jsonPath("$.data[0].placeCount").value(2))
                .andExpect(jsonPath("$.data[0].recordsCount").value(3))
                .andExpect(jsonPath("$.data[1].row").value(-3749))
                .andExpect(jsonPath("$.data[1].placeCount").value(1))
                .andExpect(jsonPath("$.data[1].recordsCount").value(1));

        mvc.perform(get(MARKERS_URL)
                        .param("swLat", "-37.500").param("swLng", "-126.997")
                        .param("neLat", "-37.490").param("neLng", "-126.992"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(3))
                .andExpect(jsonPath("$.data[?(@.placeId == %s)].recordsCount", southwest).value(2))
                .andExpect(jsonPath("$.data[0].row").doesNotExist());
    }

    // 클러스터 인기곡은 100개를 넘는 장소를 포함하고 기존 순위 결정 조건을 사용한다.
    @Test
    void ranksTracksForEveryCoveredPlaceWithoutPassingPlaceIds() throws Exception {
        long mostPlayed = track("Most played");
        long sameTimeFirst = track("Smaller ID");
        long sameTimeSecond = track("Larger ID");
        long earlier = track("Earlier");
        for (int index = 0; index < 101; index++) {
            String latitude = new BigDecimal("-37.500").add(BigDecimal.valueOf(index, 6)).toPlainString();
            long place = place(latitude, "-126.997");
            record(place, mostPlayed, CUTOFF, null);
        }
        long place = place("-37.4930000", "-126.9950000");
        record(place, earlier, CUTOFF, null);
        record(place, sameTimeSecond, CUTOFF.plusSeconds(1), null);
        record(place, sameTimeFirst, CUTOFF.plusSeconds(1), null);
        record(place, sameTimeFirst, CUTOFF.minusSeconds(1), null);
        record(place, sameTimeFirst, CUTOFF, CUTOFF.plusDays(1));
        record(place("-37.4900000", "-126.9950000"), earlier, CUTOFF, null);
        record(place("-37.4920000", "-126.9910000"), earlier, CUTOFF, null);
        record(place("-37.4920000", "-126.9980000"), earlier, CUTOFF, null);

        mvc.perform(clusterSearch(clusterBody("7", "-3750", "-12700")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.recordCount").value(104))
                .andExpect(jsonPath("$.data.music.length()").value(4))
                .andExpect(jsonPath("$.data.music[0].rank").value(1))
                .andExpect(jsonPath("$.data.music[0].musicTrackId").value(mostPlayed))
                .andExpect(jsonPath("$.data.music[0].count").value(101))
                .andExpect(jsonPath("$.data.music[1].musicTrackId").value(sameTimeFirst))
                .andExpect(jsonPath("$.data.music[2].musicTrackId").value(sameTimeSecond))
                .andExpect(jsonPath("$.data.music[3].musicTrackId").value(earlier));

        mvc.perform(get(MARKERS_URL)
                        .param("swLat", "-37.500").param("swLng", "-126.997")
                        .param("neLat", "-37.490").param("neLng", "-126.992")
                        .param("clusterLevel", "14"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].row").value(-30))
                .andExpect(jsonPath("$.data[0].column").value(-100))
                .andExpect(jsonPath("$.data[0].placeCount").value(103))
                .andExpect(jsonPath("$.data[0].recordsCount").value(105));
    }

    // 비어 있는 범위와 격자의 응답 형식, 정수 입력 및 기존 CSRF 보호를 확인한다.
    @Test
    void returnsEmptyResultsAndValidatesClusterRequests() throws Exception {
        mvc.perform(get(MARKERS_URL)
                        .param("swLat", "-37.500").param("swLng", "-126.997")
                        .param("neLat", "-37.490").param("neLng", "-126.992")
                        .param("clusterLevel", "7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));
        mvc.perform(clusterSearch(clusterBody("7", "-3750", "-12700")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.recordCount").value(0))
                .andExpect(jsonPath("$.data.music.length()").value(0));
        mvc.perform(get(MARKERS_URL)
                        .param("swLat", "-37.500").param("swLng", "-126.997")
                        .param("neLat", "-37.490").param("neLng", "-126.992")
                        .param("clusterLevel", "15"))
                .andExpect(status().isBadRequest());
        mvc.perform(clusterSearch(clusterBody("7.5", "-3750", "-12700")))
                .andExpect(status().isBadRequest());
        mvc.perform(post(TRACKS_URL).param("cluster", "true")
                        .contentType(APPLICATION_JSON).content(clusterBody("7", "-3750", "-12700")))
                .andExpect(status().isForbidden());
    }

    // 실험 핸들러가 같은 경로의 기존 공개 API 명세를 덮어쓰지 않는지 확인한다.
    @Test
    void keepsExistingOpenApiOperationsForSharedPaths() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/places/popular'].get.operationId")
                        .value("getAllRecordMarkers"))
                .andExpect(jsonPath("$.paths['/api/places/popular'].get.parameters[?(@.name == 'clusterLevel')]")
                        .isEmpty())
                .andExpect(jsonPath("$.paths['/api/places/popular-tracks/search'].post.operationId")
                        .value("searchPopularTracks"))
                .andExpect(jsonPath("$.paths['/api/places/popular-tracks/search'].post"
                        + ".requestBody.content['application/json'].schema['$ref']")
                        .value("#/components/schemas/PopularTracksSearchRequest"));
    }

    // 공개 CSRF 발급 경로에서 받은 쿠키를 SPA와 동일한 헤더에 전달한다.
    private MockHttpServletRequestBuilder clusterSearch(String body) throws Exception {
        var cookie = Objects.requireNonNull(mvc.perform(get("/api/csrf"))
                .andExpect(status().isNoContent()).andReturn().getResponse().getCookie("XSRF-TOKEN"));
        return post(TRACKS_URL).param("cluster", "true")
                .cookie(cookie).header("X-XSRF-TOKEN", cookie.getValue())
                .contentType(APPLICATION_JSON).content(body);
    }

    // 격자 클릭 요청에 조회 당시 범위와 격자 좌표를 포함한다.
    private String clusterBody(String level, String row, String column) {
        return "{" + BOUNDS + ",\"clusterLevel\":" + level + ",\"row\":" + row + ",\"column\":" + column + "}";
    }

    // 좌표를 스키마의 소수점 단위 그대로 저장한다.
    private long place(String latitude, String longitude) {
        return insert("INSERT INTO places (latitude, longitude) VALUES (?, ?)",
                new BigDecimal(latitude), new BigDecimal(longitude));
    }

    // 각 테스트에 고유한 곡을 생성해 순위 동률의 ID 우선순위를 검증한다.
    private long track(String title) {
        return insert("""
                INSERT INTO music_tracks (external_track_id, title, artist_name, album_image_url, external_url)
                VALUES (?, ?, 'Artist', 'https://example.test/cover', 'https://example.test/track')
                """, UUID.randomUUID().toString().substring(0, 22), title);
    }

    // 기록 생성·삭제 시간을 제어해 정확한 7일 경계값을 만든다.
    private void record(long placeId, long trackId, LocalDateTime createdAt, LocalDateTime deletedAt) {
        jdbc.update("""
                INSERT INTO records (user_id, place_id, music_track_id, mood_score, created_at, deleted_at)
                VALUES (?, ?, ?, 0, ?, ?)
                """, userId, placeId, trackId, createdAt, deletedAt);
    }

    // MySQL이 발급한 ID를 같은 트랜잭션 안에서 다른 fixture 행에 연결한다.
    private long insert(String sql, Object... values) {
        var keys = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            var statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            for (int index = 0; index < values.length; index++) {
                statement.setObject(index + 1, values[index]);
            }
            return statement;
        }, keys);
        return Objects.requireNonNull(keys.getKey()).longValue();
    }
}
