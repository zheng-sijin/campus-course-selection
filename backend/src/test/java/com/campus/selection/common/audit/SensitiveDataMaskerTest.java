package com.campus.selection.common.audit;

import com.campus.selection.module.user.dto.UserCreateRequest;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 敏感信息递归脱敏：password/token/refreshToken/accessToken/secret 等字段值替换为 ***。
 */
class SensitiveDataMaskerTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void shouldMaskFlatSensitiveFieldsAndKeepOthers() throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("username", "student02");
        body.put("password", "123456");
        body.put("oldPassword", "old-pass");
        body.put("refreshToken", "refresh-abc");
        body.put("accessToken", "access-abc");
        body.put("token", "token-abc");
        body.put("clientSecret", "secret-abc");
        body.put("authorization", "Bearer header-value");
        body.put("realName", "张同学");

        JsonNode masked = objectMapper.readTree(SensitiveDataMasker.toMaskedJson(body, objectMapper));

        assertEquals("student02", masked.get("username").asText());
        assertEquals("张同学", masked.get("realName").asText());
        for (String key : List.of("password", "oldPassword", "refreshToken", "accessToken",
                "token", "clientSecret", "authorization")) {
            assertEquals("***", masked.get(key).asText(), "字段未脱敏: " + key);
        }
    }

    @Test
    void shouldMaskSensitiveFieldsRecursivelyInPojoMapsAndArrays() throws Exception {
        UserCreateRequest request = new UserCreateRequest();
        request.setUsername("student02");
        request.setPassword("123456");
        request.setRoles(List.of("STUDENT"));

        Map<String, Object> nested = new LinkedHashMap<>();
        nested.put("secret", "s3cr3t");
        nested.put("name", "nested");
        Map<String, Object> tokenItem = new LinkedHashMap<>();
        tokenItem.put("refreshToken", "rt-1");
        tokenItem.put("accessToken", "at-1");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("request", request);
        body.put("meta", nested);
        // 注意：字段名 "tokens" 含 token，会被整体脱敏；这里用非敏感字段名验证数组元素的递归脱敏
        body.put("items", List.of(tokenItem));

        String json = SensitiveDataMasker.toMaskedJson(body, objectMapper);
        JsonNode root = objectMapper.readTree(json);

        assertEquals("***", root.get("request").get("password").asText());
        assertEquals("student02", root.get("request").get("username").asText());
        assertEquals("***", root.get("meta").get("secret").asText());
        assertEquals("nested", root.get("meta").get("name").asText());
        assertEquals("***", root.get("items").get(0).get("refreshToken").asText());
        assertEquals("***", root.get("items").get(0).get("accessToken").asText());
        assertFalse(json.contains("123456"), json);
        assertFalse(json.contains("s3cr3t"), json);
        assertFalse(json.contains("rt-1"), json);
        assertFalse(json.contains("at-1"), json);
    }

    @Test
    void shouldMaskSensitiveKeyEvenWhenValueIsNull() throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("password", null);
        body.put("username", "student02");

        String json = SensitiveDataMasker.toMaskedJson(body, objectMapper);

        assertTrue(json.contains("\"password\":\"***\""), json);
        assertTrue(json.contains("\"username\":\"student02\""), json);
    }

    @Test
    void shouldHandleNullInputAndRecognizeSensitiveKeysCaseInsensitively() {
        assertNull(SensitiveDataMasker.toMaskedJson(null, objectMapper));
        assertTrue(SensitiveDataMasker.isSensitiveKey("password"));
        assertTrue(SensitiveDataMasker.isSensitiveKey("NewPassword"));
        assertTrue(SensitiveDataMasker.isSensitiveKey("refreshToken"));
        assertTrue(SensitiveDataMasker.isSensitiveKey("accessToken"));
        assertTrue(SensitiveDataMasker.isSensitiveKey("ACCESS_TOKEN"));
        assertTrue(SensitiveDataMasker.isSensitiveKey("clientSecret"));
        assertFalse(SensitiveDataMasker.isSensitiveKey("username"));
        assertFalse(SensitiveDataMasker.isSensitiveKey("realName"));
        assertFalse(SensitiveDataMasker.isSensitiveKey(null));
        assertFalse(SensitiveDataMasker.isSensitiveKey(""));
    }
}
