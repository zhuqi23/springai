package com.myself.springai.controller;

import com.myself.springai.bean.dto.StringDTO;
import com.myself.springai.common.bean.Result;
import com.myself.springai.service.ChatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalTime;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping("/chat")
@Tag(name = "聊天接口", description = "Spring AI 聊天和天气查询接口")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @Operation(summary = "与 AI 对话", description = "将用户消息发送给当前配置的 AI 模型并返回回答。")
    @PostMapping(value = "/chat", produces = "application/json;charset=UTF-8")
    public Result<String> chat(@RequestBody StringDTO content) {
        LocalTime startTime = LocalTime.now();
        log.info("收到聊天请求");
        Result<String> result = chatService.chat(content);
        log.info("聊天请求处理完成，耗时：{} ms", LocalTime.now().minusNanos(startTime.toNanoOfDay()).toNanoOfDay() / 1_000_000);
        return result;
    }
}
