package com.myself.springai.tools;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Locale;
import java.util.Map;

@Slf4j
@Component
public class DBTool {

    /** 单次最多返回的行数，避免大结果集挤占模型上下文 */
    private static final int MAX_ROWS = 50;

    private final JdbcTemplate jdbcTemplate;

    private final ObjectMapper objectMapper;

    public DBTool(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    @Tool(description = "接收支付信息后处理并插入数据库")
    public String insertPay() {

        return null;
    }

    @Tool(description = "接收消息插入分类信息")
    public String insertCategory(@ToolParam(description = "只能 修改 Category 表") String message) {  // 接收 “最近的在大墈超市购买的内容包含”
        return null;
    }

    @Tool(description = "根据输入的自然语言查询数据库内容，入参为模型生成的只读 SELECT 语句")
    public String selectContent(@ToolParam(description = "只读 SELECT 查询语句，禁止增删改、DDL 与多语句") String sql) {
        if (sql == null || sql.isBlank()) {
            return "查询语句不能为空";
        }

        // 允许模型带一个结尾分号，其余分号视为多语句直接拒绝
        String sqlText = sql.trim();
        while (sqlText.endsWith(";")) {
            sqlText = sqlText.substring(0, sqlText.length() - 1).trim();
        }
        String normalized = sqlText.toLowerCase(Locale.ROOT);
        if (!normalized.startsWith("select") && !normalized.startsWith("with")) {
            return "仅支持 SELECT 查询";
        }
        if (normalized.contains(";") || normalized.contains("--") || normalized.contains("/*")
                || normalized.contains("into outfile") || normalized.contains("for update")) {
            return "查询语句不合法：禁止多语句、注释、写文件与加锁查询";
        }

        try {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(sqlText);
            if (rows.isEmpty()) {
                return "未查询到数据";
            }

            boolean truncated = rows.size() > MAX_ROWS;
            List<Map<String, Object>> result = truncated ? rows.subList(0, MAX_ROWS) : rows;
            String json = objectMapper.writeValueAsString(result);
            return truncated ? json + "\n（结果已截断，仅返回前 " + MAX_ROWS + " 行）" : json;
        } catch (Exception e) {
            log.error("执行查询失败，sql：{}", sqlText, e);
            return "查询失败：" + e.getMessage();
        }
    }
}