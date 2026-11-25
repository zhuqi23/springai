package com.myself.springai.bean.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class QueryWeatherDTO {

    @Schema(description = "发送给 AI 助手的天气问题", example = "北京天气怎么样？")
    private String content;
}
