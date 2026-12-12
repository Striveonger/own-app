package com.striveonger.app.service;

import cn.dev33.satoken.stp.StpUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.striveonger.app.AppLaunch;
import jakarta.annotation.Resource;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(
        classes = AppLaunch.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.liquibase.drop-first=false"
)
@ActiveProfiles("test")
class MocapIntegrationTest {

    private static final String ADMIN_USER_ID = "1372736285084483585";

    @Resource
    private TestRestTemplate rest;

    @Resource
    private JdbcTemplate jdbcTemplate;

    @LocalServerPort
    private int port;

    @Test
    void capturesAndQueriesSuccessfulBusinessCalls() throws InterruptedException {
        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM t_database_changelog WHERE ID = ?",
                Integer.class,
                "create-table-mocap"));
        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM t_resource WHERE code = ?",
                Integer.class,
                "app-mocap"));

        LocalDateTime since = LocalDateTime.now().minusSeconds(1);
        String key = "mocap_it_" + UUID.randomUUID().toString().replace("-", "");
        String token = adminToken();
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.set("Authorization", token);
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<Map<String, String>> saveRequest = new HttpEntity<>(
                    Map.of("value", "captured", "description", "mocap integration test"),
                    headers);
            ResponseEntity<JsonNode> saved = rest.exchange(
                    "http://localhost:" + port + "/api/v1/storage/" + key,
                    HttpMethod.POST,
                    saveRequest,
                    JsonNode.class);
            assertEquals(HttpStatus.OK, saved.getStatusCode());
            assertNotNull(saved.getBody());
            assertEquals(200, saved.getBody().path("state").asInt());
            awaitCapture(since);

            HttpEntity<Void> request = new HttpEntity<>(headers);

            ResponseEntity<JsonNode> records = null;
            long deadline = System.currentTimeMillis() + 10_000;
            do {
                records = rest.exchange(
                        "http://localhost:" + port + "/api/mocap/list?tag=MemoryStorageController&motion=save&form=1&size=50",
                        HttpMethod.GET,
                        request,
                        JsonNode.class);
                JsonNode body = records.getBody();
                if (records.getStatusCode() == HttpStatus.OK && body != null
                        && body.toString().contains("\"tag\":\"MemoryStorageController\"")
                        && body.toString().contains("\"motion\":\"save\"")
                        && body.toString().contains("\"state\":1")) {
                    break;
                }
                Thread.sleep(100);
            } while (System.currentTimeMillis() < deadline);

            assertNotNull(records);
            assertEquals(HttpStatus.OK, records.getStatusCode());
            assertNotNull(records.getBody());
            assertTrue(records.getBody().toString().contains("\"tag\":\"MemoryStorageController\""));
            assertTrue(records.getBody().toString().contains("\"motion\":\"save\""));
            assertTrue(records.getBody().toString().contains("\"state\":1"));

            ResponseEntity<JsonNode> tags = rest.exchange(
                    "http://localhost:" + port + "/api/mocap/tags?keyword=MemoryStorageController&form=1&size=50",
                    HttpMethod.GET,
                    request,
                    JsonNode.class);
            assertEquals(HttpStatus.OK, tags.getStatusCode());
            assertNotNull(tags.getBody());
            assertTrue(tags.getBody().toString().contains("\"tag\":\"MemoryStorageController\""));
            assertTrue(tags.getBody().toString().contains("\"motion\":\"save\""));

            String storageUserId = jdbcTemplate.queryForObject(
                    "SELECT id FROM t_user WHERE username = ?",
                    String.class,
                    "storage001");
            assertNotNull(storageUserId);
            String storageToken = loginToken(storageUserId);
            try {
                HttpHeaders storageHeaders = new HttpHeaders();
                storageHeaders.set("Authorization", storageToken);
                ResponseEntity<JsonNode> forbidden = rest.exchange(
                        "http://localhost:" + port + "/api/mocap/list",
                        HttpMethod.GET,
                        new HttpEntity<>(storageHeaders),
                        JsonNode.class);
                assertEquals(HttpStatus.OK, forbidden.getStatusCode());
                assertNotNull(forbidden.getBody());
                assertEquals(403, forbidden.getBody().path("state").asInt());
            } finally {
                StpUtil.logoutByTokenValue(storageToken);
            }
        } finally {
            StpUtil.logoutByTokenValue(token);
        }
    }

    private void awaitCapture(LocalDateTime since) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 10_000;
        int count;
        do {
            count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM t_mocap WHERE tag = ? AND motion = ? AND state = 1 "
                            + "AND target = ? AND create_time >= ?",
                    Integer.class,
                    "MemoryStorageController",
                    "save",
                    "MemoryStorageController#save",
                    Timestamp.valueOf(since));
            if (count > 0) {
                return;
            }
            Thread.sleep(100);
        } while (System.currentTimeMillis() < deadline);
        assertTrue(count > 0, "expected the successful service call to be captured");
    }

    private String adminToken() {
        return loginToken(ADMIN_USER_ID);
    }

    private String loginToken(String userId) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request, response));
        try {
            StpUtil.login(userId);
            return StpUtil.getTokenValue();
        } finally {
            RequestContextHolder.resetRequestAttributes();
        }
    }
}
