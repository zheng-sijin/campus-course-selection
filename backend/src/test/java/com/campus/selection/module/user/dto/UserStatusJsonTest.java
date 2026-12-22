package com.campus.selection.module.user.dto;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * status 严格 JSON 反序列化：只接受整型 0/1，拒绝字符串/浮点/布尔/越界整数（防止误禁用）。
 */
class UserStatusJsonTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void shouldAcceptIntegerZero() throws Exception {
        UserStatusRequest request = objectMapper.readValue("{\"status\":0}", UserStatusRequest.class);
        assertEquals(0, request.getStatus());
    }

    @Test
    void shouldAcceptIntegerOne() throws Exception {
        UserStatusRequest request = objectMapper.readValue("{\"status\":1}", UserStatusRequest.class);
        assertEquals(1, request.getStatus());
    }

    @Test
    void shouldRejectStringStatus() {
        assertThrows(JsonProcessingException.class,
                () -> objectMapper.readValue("{\"status\":\"0\"}", UserStatusRequest.class));
    }

    @Test
    void shouldRejectFloatStatus() {
        assertThrows(JsonProcessingException.class,
                () -> objectMapper.readValue("{\"status\":1.5}", UserStatusRequest.class));
    }

    @Test
    void shouldRejectBooleanStatus() {
        assertThrows(JsonProcessingException.class,
                () -> objectMapper.readValue("{\"status\":true}", UserStatusRequest.class));
    }

    @Test
    void shouldRejectOutOfRangeIntegerStatus() {
        assertThrows(JsonProcessingException.class,
                () -> objectMapper.readValue("{\"status\":2}", UserStatusRequest.class));
    }
}
