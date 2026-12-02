package com.myself.springai.tools;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import com.myself.springai.tools.innerTools.TextToSqlAgent;
import com.myself.springai.util.ReadOnlySqlValidator;

import io.micrometer.common.util.StringUtils;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class DBTool {

    private final JdbcTemplate jdbcTemplate;

    private final ObjectMapper objectMapper;

    /** 单次最多返回的行数，避免大结果集挤占模型上下文 */
    private static final int MAX_ROWS = 50;

    /** Text-to-SQL 内嵌 agent，复用单一实现，避免提示词与逻辑重复维护 */
    private final TextToSqlAgent textToSqlAgent;

    public DBTool(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper, TextToSqlAgent textToSqlAgent) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
        this.textToSqlAgent = textToSqlAgent;
    }

    @Tool(description = "接收支付信息后处理并插入数据库")
    public String insertPay() {
        return null;
    }

    @Tool(description = "接收消息插入分类信息")
    public String insertCategory(@ToolParam(description = "只能 修改 Category 表") String message) {  // 接收 “最近的在大墈超市购买的内容包含”
        return null;
    }

    @Tool(description = "根据输入的自然语言查询数据库内容，入参为自然语言")
    public String selectContent(@ToolParam(description = "自然语言") String message) {
        if (StringUtils.isBlank(message)) {
            return "输入不能为空";
        }

        // Text-to-SQL
        String sql = textToSqlAgent.generateSql(message);

        if (StringUtils.isBlank(sql)) {
            return "未能理解问题并生成查询语句，请换个说法再试";
        }

        String sqlText = sql.trim();
        try {
            sqlText = ReadOnlySqlValidator.validate(sql);
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(sqlText);
            if (rows.isEmpty()) {
                return "未查询到数据";
            }

            boolean truncated = rows.size() > MAX_ROWS;
            List<Map<String, Object>> result = truncated ? rows.subList(0, MAX_ROWS) : rows;
            String json = objectMapper.writeValueAsString(result);
            return truncated ? json + "\n（结果已截断，仅返回前 " + MAX_ROWS + " 行）" : json;
        } catch (IllegalArgumentException e) {
            log.error("执行查询失败，sql：{}", sqlText, e);
            return "查询失败：" + e.getMessage();
        }
    }
}