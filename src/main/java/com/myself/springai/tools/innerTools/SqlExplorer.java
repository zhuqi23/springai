package com.myself.springai.tools.innerTools;

import java.util.Locale;
import java.util.Map;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.ObjectMapper;
import java.util.List;

import com.myself.springai.util.ReadOnlySqlValidator;

import lombok.extern.slf4j.Slf4j;

/**
 * Text-to-SQL 内层 agent 的 execute_sql 工具。
 * 校验失败或执行异常时返回 {"error": ...} 而不是抛异常，让模型读取错误后自我纠正。
 */
@Slf4j 
public class SqlExplorer {
     private final JdbcTemplate jdbcTemplate;

    private final ObjectMapper objectMapper;

    /** 单次返回的最大行数，避免探查阶段把大结果塞进内层上下文 */
    private final int previewRows;

    /** 最后一次成功执行的业务 SQL（排除 information_schema 探查），用于兜底 */
    private String lastVerifiedSql = "";

    public SqlExplorer(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper, int previewRows) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
        this.previewRows = previewRows;
    }

    @Tool(description = "执行一条只读 SQL（仅 SELECT/WITH），成功返回行数据 JSON，失败返回 {\"error\": 原因}；可用于查询 information_schema 了解表结构")
    public String executeSql(@ToolParam(description = "单条只读 SELECT 语句，禁止分号、注释和写操作") String sql) {
        try {
            String safeSql = ReadOnlySqlValidator.validate(sql);
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(safeSql);

            String lower = safeSql.toLowerCase(Locale.ROOT);
            if (!lower.contains("information_schema") && !lower.startsWith("show")) {
                lastVerifiedSql = safeSql;
            }

            boolean truncated = rows.size() > previewRows;
            List<Map<String, Object>> preview = truncated ? rows.subList(0, previewRows) : rows;
            return objectMapper.writeValueAsString(Map.of(
                    "rowCount", rows.size(),
                    "truncated", truncated,
                    "rows", preview));
        } catch (Exception e) {
            log.warn("内层 executeSql 执行失败，sql：{}，原因：{}", sql, e.getMessage());
            try {
                return objectMapper.writeValueAsString(Map.of("error", String.valueOf(e.getMessage())));
            } catch (Exception ignored) {
                return "{\"error\":\"SQL 执行失败\"}";
            }
        }
    }

    /** 最近一次成功执行的业务 SQL，未成功过则为空串 */
    public String getLastVerifiedSql() {
        return lastVerifiedSql;
    }
}
