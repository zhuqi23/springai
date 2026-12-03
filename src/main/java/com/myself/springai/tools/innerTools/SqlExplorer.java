package com.myself.springai.tools.innerTools;

import java.sql.Connection;
import java.util.Locale;
import java.util.Map;

import javax.sql.DataSource;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.jdbc.core.JdbcTemplate;
import java.util.List;

import com.myself.springai.common.bean.Result;
import com.myself.springai.common.enums.ResultEnum;
import com.myself.springai.util.DbConnectionFailures;
import com.myself.springai.util.ReadOnlySqlValidator;

import lombok.extern.slf4j.Slf4j;

/**
 * Text-to-SQL 内层 agent 的 execute_sql 工具。
 * 先探测数据库连接，连不上直接返回 {@link ResultEnum#DB_LINK_ERROR}；
 * 校验失败或执行异常时返回 {@link ResultEnum#DB_SQL_ERROR} 而不是抛异常，让模型读取错误后自我纠正。
 */
@Slf4j 
public class SqlExplorer {
     private final JdbcTemplate jdbcTemplate;

    /** 连接可用性探测的超时时间（秒） */
    private static final int CONNECTION_VALIDATION_TIMEOUT_SECONDS = 2;

    /** 单次返回的最大行数，避免探查阶段把大结果塞进内层上下文 */
    private final int previewRows;

    /** 最后一次成功执行的业务 SQL（排除 information_schema 探查），用于兜底 */
    private String lastVerifiedSql = "";

    /** 本次工具调用中是否出现过数据库连接失败，连接断了重试没有意义 */
    private boolean connectionFailed;

    public SqlExplorer(JdbcTemplate jdbcTemplate, int previewRows) {
        this.jdbcTemplate = jdbcTemplate;
        this.previewRows = previewRows;
    }

    @Tool(description = "执行一条只读 SQL（仅 SELECT/WITH），执行前会先探测数据库连接；返回统一 Result：成功 code=0000，data 含 rowCount/truncated/rows；SQL 执行失败 code=1002，message 为原因；数据库连接失败 code=1001；业务表结构已在提示词中给出，无需查询系统表")
    public Result<Map<String, Object>> executeSql(@ToolParam(description = "单条只读 SELECT 语句，禁止分号、注释和写操作") String sql) {
        // 先探测连接：连不上就没必要再校验和执行 SQL，也不该让模型把连接故障误当成 SQL 错误去改写
        if (!isDatabaseAvailable()) {
            connectionFailed = true;
            log.error("内层 executeSql 数据库连接失败，sql：{}", sql);
            return Result.fail(ResultEnum.DB_LINK_ERROR);
        }
        try {
            String safeSql = ReadOnlySqlValidator.validate(sql);
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(safeSql);

            String lower = safeSql.toLowerCase(Locale.ROOT);
            if (!lower.contains("information_schema") && !lower.contains("pg_catalog")
                    && !lower.startsWith("show")) {
                lastVerifiedSql = safeSql;
            }

            boolean truncated = rows.size() > previewRows;
            List<Map<String, Object>> preview = truncated ? rows.subList(0, previewRows) : rows;
            return Result.success(Map.of(
                    "rowCount", rows.size(),
                    "truncated", truncated,
                    "rows", preview));
        } catch (Exception e) {
            if (DbConnectionFailures.isConnectionFailure(e)) {
                connectionFailed = true;
                log.error("内层 executeSql 数据库连接失败，sql：{}，原因：{}", sql, e.getMessage());
                return Result.fail(ResultEnum.DB_LINK_ERROR);
            }
            log.warn("内层 executeSql 执行失败，sql：{}，原因：{}", sql, e.getMessage());
            return Result.fail(ResultEnum.DB_SQL_ERROR);
        }
    }

    /** 本次调用是否出现过数据库连接失败，用于让外层 agent 直接终止重试 */
    public boolean isConnectionFailed() {
        return connectionFailed;
    }

    /**
     * 从连接池取一次连接并校验可用性，用完立即归还。
     * 不执行 SELECT 1 之类的语句，避免依赖具体数据库方言。
     */
    private boolean isDatabaseAvailable() {
        DataSource dataSource = jdbcTemplate.getDataSource();
        if (dataSource == null) {
            log.error("内层 executeSql 未配置 DataSource");
            return false;
        }
        try (Connection connection = dataSource.getConnection()) {
            return connection.isValid(CONNECTION_VALIDATION_TIMEOUT_SECONDS);
        } catch (Exception e) {
            log.error("内层 executeSql 获取数据库连接失败，原因：{}", e.getMessage());
            return false;
        }
    }

    /** 最近一次成功执行的业务 SQL，未成功过则为空串 */
    public String getLastVerifiedSql() {
        return lastVerifiedSql;
    }
}
