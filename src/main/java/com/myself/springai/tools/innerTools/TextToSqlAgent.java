package com.myself.springai.tools.innerTools;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;

import java.util.regex.Pattern;
import java.util.regex.Matcher;

import lombok.extern.slf4j.Slf4j;

/**
 * 内嵌的 Text-to-SQL Agent：参考 text2sql-framework 的 agentic 逻辑，
 * 只给内层模型一个 executeSql 只读工具，让它自己探索 schema、执行验证并自我纠错。
 */
@Slf4j 
@Component 
public class TextToSqlAgent {
    /** 内层 agent 探索阶段单次返回的最大行数 */
    private static final int PREVIEW_ROWS = 20;

    /** 系统提示词外置，便于调整业务规则而不用改代码 */
    private static final String PROMPT_PATH = "prompts/text2sql-system.txt";

    /** 提示词文件缺失时的内置兜底 */
    private static final String FALLBACK_PROMPT = """
            你是一个 Text-to-SQL 智能体：把用户问题转换为一条可直接执行的只读 SELECT 语句。
            你唯一的工具是 executeSql，它只能执行单条 SELECT/WITH 语句；
            成功返回 JSON，失败返回 {"error": "原因"}。
            先查 information_schema 确认表结构，禁止猜测表名和列名；
            写完必须调用 executeSql 验证，出错后阅读 error 并修正；
            最终只输出一条 SELECT 语句，放在 ```sql 代码块中，不要任何解释。
            """;

    private static final Pattern SQL_BLOCK = Pattern.compile("```(?:sql)?\\s*([\\s\\S]*?)```", Pattern.CASE_INSENSITIVE);

    private final JdbcTemplate jdbcTemplate;

    private final ObjectMapper objectMapper;

    /** 专用内层客户端：不带主 ChatClient 的 weatherTool/dbTool，避免工具递归调用 */
    private final ChatClient chatClient;

    public TextToSqlAgent(ChatModel chatModel, JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
        this.chatClient = ChatClient.builder(chatModel)
                .defaultSystem(loadSystemPrompt())
                .build();
    }

    /**
     * 把自然语言转换为一条只读 SQL。
     * 工具循环由 Spring AI 2.0 的 ToolCallingAdvisor 自动驱动，无需手写 while。
     *
     * @return 生成的 SQL；生成失败返回空串，由调用方决定如何提示
     */
    public String generateSql(String message) {
        SqlExplorer explorer = new SqlExplorer(jdbcTemplate, objectMapper, PREVIEW_ROWS);
        try {
            String answer = chatClient.prompt()
                    .user(message)
                    .tools(explorer)
                    .call()
                    .content();

            String sql = extractSql(answer);
            if (sql.isBlank()) {
                // 兜底：模型跑偏时退回到“最后一次成功执行的业务 SQL”
                sql = explorer.getLastVerifiedSql();
            }
            if (sql.isBlank()) {
                log.warn("Text-to-SQL 未生成有效 SQL，问题：{}，模型输出：{}", message, answer);
                return "";
            }
            log.info("Text-to-SQL 生成 SQL：{}", sql);
            return sql;
        } catch (Exception e) {
            log.error("Text-to-SQL 调用失败，问题：{}", message, e);
            return "";
        }
    }

    /** 从模型输出提取 SQL：优先 ```sql 代码块，其次整段文本 */
    private String extractSql(String answer) {
        if (answer == null || answer.isBlank()) {
            return "";
        }
        Matcher matcher = SQL_BLOCK.matcher(answer);
        String sql = matcher.find() ? matcher.group(1) : answer;
        sql = sql.replaceFirst("(?i)^\\s*sql\\s*[:：]", "").trim();
        while (sql.endsWith(";")) {
            sql = sql.substring(0, sql.length() - 1).trim();
        }
        return sql;
    }

    /** 从 classpath 加载提示词，失败时回退到内置提示词 */
    private String loadSystemPrompt() {
        ClassPathResource resource = new ClassPathResource(PROMPT_PATH);
        if (!resource.exists()) {
            return FALLBACK_PROMPT;
        }
        try (InputStream in = resource.getInputStream()) {
            return StreamUtils.copyToString(in, StandardCharsets.UTF_8);
        } catch (IOException e) {
            log.warn("读取 Text-to-SQL 提示词失败，使用内置提示词：{}", e.getMessage());
            return FALLBACK_PROMPT;
        }
    }
}
