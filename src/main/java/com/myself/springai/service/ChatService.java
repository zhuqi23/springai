package com.myself.springai.service;

import com.myself.springai.bean.dto.StringDTO;
import com.myself.springai.common.bean.Result;

/**
 * 聊天业务接口。
 */
public interface ChatService {

    /**
     * 将用户消息发送给 AI 模型并返回回答。
     *
     * @param stringDTO 用户消息
     * @return 统一返回结果，data 为 AI 回答
     */
    Result<String> chat(StringDTO stringDTO);

    /**
     * 微信公众号场景下的对话，回复保持简洁。
     *
     * @param stringDTO 用户消息
     * @return 统一返回结果，data 为 AI 回答
     */
    Result<String> wxChat(StringDTO stringDTO);
}