package com.myself.springai.bean.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class QueryDTO {

    @Schema(description = "发送给 AI 助手的消息", example = "你好")
    private String content;
}
