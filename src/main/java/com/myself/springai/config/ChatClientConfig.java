package com.myself.springai.config;

import com.myself.springai.tools.DBTool;
import com.myself.springai.tools.WeatherTool;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Slf4j
@Configuration
public class ChatClientConfig {

    @Bean
    public ChatClient chatClient(ChatModel chatModel, WeatherTool weatherTool, DBTool dbTool) {
        ChatOptions options = chatModel.getOptions();
        log.info("当前使用的聊天模型：{}", options.getModel());
        log.info("已将天气查询、数据库查询工具注册到 ChatClient");

        return ChatClient.builder(chatModel)
                .defaultTools(weatherTool, dbTool)
                .build();
    }
}
