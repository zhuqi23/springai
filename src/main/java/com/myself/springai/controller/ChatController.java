package com.myself.springai.controller;

import com.myself.springai.bean.dto.QueryDTO;
import com.myself.springai.bean.dto.QueryWeatherDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping("/chat")
@Tag(name = "聊天接口", description = "Spring AI 聊天和天气查询接口")
public class ChatController {

    private final ChatClient chatClient;

    public ChatController(ChatClient chatClient) {
        this.chatClient = chatClient;
    }

    @Operation(summary = "与 AI 对话", description = "将用户消息发送给当前配置的 AI 模型并返回回答。")
    @PostMapping("/chat")
    public String chat(@RequestBody QueryDTO queryDTO) {
        log.info("收到聊天请求");

        String response = chatClient.prompt()
                .system("""
                        你是一个个人助手。根据用户输入，判断是否需要调用工具。
                        如果调用了工具，基于工具返回的真实数据回答，不要编造。
                        如果不需要工具，直接回答。
                        """)
                .user(queryDTO.getContent())
                .call()
                .content();

        log.info("聊天请求处理完成");
        return response;
    }

    @Operation(summary = "健康检查", description = "检查聊天服务是否可以正常访问。")
    @GetMapping("/hello")
    public String sayHello() {
        log.info("收到健康检查请求");
        return "聊天服务运行正常";
    }

    @Operation(summary = "天气问答", description = "将天气相关问题发送给 AI，并在需要时调用天气工具。")
    @PostMapping("/queryWeather")
    public String queryWeather(@RequestBody QueryWeatherDTO queryWeatherDTO) {
        log.info("收到天气问答请求");

        String response = chatClient.prompt()
                .system("""
                        你是一个天气助手。用户会询问天气信息。
                        你可以调用工具来查询天气数据。
                        如果工具返回了数据，基于数据回答；如果没有查到，如实告知。
                        """)
                .user(queryWeatherDTO.getContent())
                .call()
                .content();

        log.info("天气问答请求处理完成");
        return response;
    }
}
