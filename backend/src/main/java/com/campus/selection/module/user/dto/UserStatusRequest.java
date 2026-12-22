package com.campus.selection.module.user.dto;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.io.IOException;

/**
 * 启用/禁用用户请求：status 仅允许整型 0（禁用）/ 1（启用），其他值返回 40000。
 *
 * <p>Jackson 默认会把 {@code "0"} 强转成 0、把 {@code 1.5} 截断成 1；这里用严格反序列化拒绝
 * 字符串/浮点/布尔等非 0/1 的 JSON 值，避免「误把用户禁用」。</p>
 */
@Getter
@Setter
public class UserStatusRequest {

    @NotNull(message = "状态不能为空")
    @Min(value = 0, message = "状态只能是 0（禁用）或 1（启用）")
    @Max(value = 1, message = "状态只能是 0（禁用）或 1（启用）")
    @JsonDeserialize(using = StrictStatusDeserializer.class)
    private Integer status;

    /**
     * 只接受 JSON 整型 0/1；字符串 "0"、浮点 1.5、布尔 true、整数 2 等均拒绝。
     */
    public static class StrictStatusDeserializer extends JsonDeserializer<Integer> {

        @Override
        public Integer deserialize(JsonParser parser, DeserializationContext context) throws IOException {
            if (!parser.hasToken(JsonToken.VALUE_NUMBER_INT)) {
                throw JsonMappingException.from(parser, "状态必须是数字 0（禁用）或 1（启用）");
            }
            int value = parser.getIntValue();
            if (value != 0 && value != 1) {
                throw JsonMappingException.from(parser, "状态只能是 0（禁用）或 1（启用）");
            }
            return value;
        }
    }
}
