package com.myself.springai.tools;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class WeatherTool {

    @Tool(description = "查询指定城市的天气信息")
    public String getWeather(@ToolParam(description = "城市名称") String city) {
        log.info("天气工具被调用，城市={}", city);

        // 这里可以调外部 API、查数据库，随便什么逻辑
        String result = city + " 今天晴，25度";
        log.info("天气工具执行完成，结果={}", result);
        return result;
    }

}
