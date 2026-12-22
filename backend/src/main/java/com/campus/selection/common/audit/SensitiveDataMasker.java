package com.campus.selection.common.audit;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.node.TextNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 操作日志敏感信息脱敏：递归遍历 JSON，把敏感字段值替换为 {@value #MASK}。
 *
 * <p>敏感字段判定：字段名（忽略大小写）包含 password / passwd / pwd / token / secret / credential / authorization
 * 任一关键字，因此 password、oldPassword、token、refreshToken、accessToken、clientSecret 等都会被脱敏。
 * 递归覆盖嵌套对象、Map、数组/集合。</p>
 */
public final class SensitiveDataMasker {

    /** 脱敏占位符 */
    public static final String MASK = "***";

    /** 字段名（忽略大小写）包含任一关键字即视为敏感字段 */
    private static final List<String> SENSITIVE_KEY_PARTS = List.of(
            "password", "passwd", "pwd", "token", "secret", "credential", "authorization");

    private SensitiveDataMasker() {
    }

    /**
     * 字段名是否为敏感字段（忽略大小写，按子串匹配）。
     */
    public static boolean isSensitiveKey(String key) {
        if (key == null || key.isEmpty()) {
            return false;
        }
        String lower = key.toLowerCase(Locale.ROOT);
        for (String part : SENSITIVE_KEY_PARTS) {
            if (lower.contains(part)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 返回脱敏后的 JSON 树（不修改入参）。
     */
    public static JsonNode mask(JsonNode node) {
        if (node == null) {
            return null;
        }
        return maskNode(node.deepCopy());
    }

    /**
     * 将对象序列化为 JSON 并递归脱敏；value 为 null 时返回 null。
     *
     * @throws IllegalArgumentException 序列化失败（例如对象不可序列化/存在循环引用），由调用方兜底
     */
    public static String toMaskedJson(Object value, ObjectMapper objectMapper) {
        if (value == null) {
            return null;
        }
        try {
            JsonNode tree = objectMapper.valueToTree(value);
            JsonNode masked = mask(tree);
            return objectMapper.writeValueAsString(masked);
        } catch (JsonProcessingException | IllegalArgumentException e) {
            throw new IllegalArgumentException("敏感信息脱敏序列化失败: " + e.getMessage(), e);
        }
    }

    private static JsonNode maskNode(JsonNode node) {
        if (node.isObject()) {
            ObjectNode objectNode = (ObjectNode) node;
            List<String> fieldNames = new ArrayList<>();
            objectNode.fieldNames().forEachRemaining(fieldNames::add);
            for (String fieldName : fieldNames) {
                if (isSensitiveKey(fieldName)) {
                    objectNode.set(fieldName, TextNode.valueOf(MASK));
                } else {
                    objectNode.set(fieldName, maskNode(objectNode.get(fieldName)));
                }
            }
            return objectNode;
        }
        if (node.isArray()) {
            ArrayNode arrayNode = (ArrayNode) node;
            for (int i = 0; i < arrayNode.size(); i++) {
                arrayNode.set(i, maskNode(arrayNode.get(i)));
            }
            return arrayNode;
        }
        return node;
    }
}
