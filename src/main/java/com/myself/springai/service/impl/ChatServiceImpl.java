package com.myself.springai.service.impl;

import com.myself.springai.bean.dto.StringDTO;
import com.myself.springai.common.bean.Result;
import com.myself.springai.service.ChatService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class ChatServiceImpl implements ChatService {

    private static final String PERSONAL_SYSTEM_PROMPT = """
            你是一个个人助手。根据用户输入，判断是否需要调用工具。
            如果调用了工具，基于工具返回的真实数据回答，不要编造。
            如果不需要工具，直接回答。
            """;

    private static final String WX_SYSTEM_PROMPT = """
            你是一个微信公众号助手。根据用户输入，判断是否需要调用工具。
            如果调用了工具，基于工具返回的真实数据回答，不要编造。
            如果不需要工具，直接回答，回答保持简洁。
            """;

    private final ChatClient chatClient;

    public ChatServiceImpl(ChatClient chatClient) {
        this.chatClient = chatClient;
    }

    @Override
    public Result<String> chat(StringDTO stringDTO) {
        return doChat(stringDTO, PERSONAL_SYSTEM_PROMPT);
    }

    @Override
    public Result<String> wxChat(StringDTO stringDTO) {
        return doChat(stringDTO, WX_SYSTEM_PROMPT);
    }

    /**
     * 调用 AI 模型，统一校验入参并包装返回结果。
     */
    private Result<String> doChat(StringDTO stringDTO, String systemPrompt) {
        String content = stringDTO == null ? null : stringDTO.getValue();
        if (content == null || content.isBlank()) {
            log.warn("聊天消息内容为空");
            return Result.fail(Result.PARAM_ERROR_MESSAGE);
        }

        try {
            String response = chatClient.prompt()
                    .system(systemPrompt)
                    .user(content)
                    .call()
                    .content();

            if (response == null || response.isBlank()) {
                log.warn("AI 未返回有效内容");
                return Result.fail(Result.AI_ERROR_MESSAGE);
            }

            log.info("聊天请求处理完成");
            return Result.success(response);
        } catch (Exception e) {
            log.error("聊天请求处理失败", e);
            return Result.fail(Result.AI_ERROR_MESSAGE);
        }
    }
}