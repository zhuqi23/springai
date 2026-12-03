package com.myself.springai.tools.innerTools;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.time.Duration;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;

import com.myself.springai.common.bean.Result;
import com.myself.springai.common.enums.ResultEnum;
import com.myself.springai.util.DbConnectionFailures;
import com.myself.springai.util.ReadOnlySqlValidator;

import jakarta.annotation.PreDestroy;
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

    /** 提示词文件缺失时的内置兜底：表结构随提示词注入，禁止再查系统表 */
    private static final String FALLBACK_PROMPT = """
            你是一个 Text-to-SQL 智能体：把用户问题转换为一条可直接执行的只读 SELECT 语句。
            当前数据库为 H2（MySQL 兼容模式），业务表结构附在提示词末尾；
            禁止查询 information_schema、pg_catalog 等系统表，禁止猜测不存在的表名和列名；
            你唯一的工具是 executeSql，它只能执行单条 SELECT/WITH 语句；
            它返回统一 Result：成功时 code 为 0000，data 含 rowCount/truncated/rows；
            SQL 执行失败时 code 为 1002，message 为失败原因；数据库连接失败时 code 为 1001。
            基于给定表结构直接写 SQL，并调用 executeSql 验证一次，失败时阅读 code 与 message 修正后重试；
            最终只输出一条查询业务表的 SELECT 语句，放在 ```sql 代码块中，不要任何解释。
            """;

    private static final Pattern SQL_BLOCK = Pattern.compile("```(?:sql)?\\s*([\\s\\S]*?)```", Pattern.CASE_INSENSITIVE);

    /** 生成并验证 SQL 的最大尝试次数，连续失败达到该次数则直接返回失败 */
    private static final int MAX_SQL_ATTEMPTS = 3;

    /** 单次请求的总时间预算：内层工具循环的模型往返次数不可预期，超时直接失败 */
    private static final Duration GENERATE_TIMEOUT = Duration.ofSeconds(30);

    private final JdbcTemplate jdbcTemplate;

    /** 专用内层客户端：不带主 ChatClient 的 weatherTool/dbTool，避免工具递归调用 */
    private final ChatClient chatClient;

    /** 生成逻辑跑在虚拟线程里，便于 future.get 施加总超时 */
    private final ExecutorService generateExecutor = Executors.newVirtualThreadPerTaskExecutor();

    /** 基础提示词 + 业务表结构，首次使用时加载并缓存 */
    private volatile String systemPrompt;

    /** 首次加载 schema 时是否发现业务表；无表时直接失败，避免模型白跑多轮往返 */
    private volatile boolean hasBusinessTable = true;

    public TextToSqlAgent(ChatModel chatModel, JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
        this.chatClient = ChatClient.builder(chatModel).build();
    }

    /**
     * 把自然语言转换为一条只读 SQL。
     * 整段生成受 {@link #GENERATE_TIMEOUT} 总预算约束，超时直接失败；
     * 工具循环由 Spring AI 2.0 的 ToolCallingAdvisor 自动驱动，无需手写 while。
     * 每次生成后会试执行一次校验；连续 {@value #MAX_SQL_ATTEMPTS} 次生成或校验失败则直接返回失败。
     *
     * @return 生成结果，成功时 data 为 SQL；连续多次失败返回 code 为 {@link Result#FAILURE_CODE} 的 Result；
     *         数据库连接失败返回 code 为 1001 的 Result（不再重试）
     */
    public Result<String> generateSql(String message) {
        // 先触发提示词与 schema 懒加载；库里没有任何业务表时直接失败，不再消耗模型往返
        systemPrompt();
        if (!hasBusinessTable) {
            log.warn("Text-to-SQL 跳过生成：当前数据库没有任何业务表，问题：{}", message);
            return Result.fail("当前数据库没有任何业务表，请先执行 schema.sql 初始化");
        }
        Future<Result<String>> future = generateExecutor.submit(() -> doGenerateSql(message));
        try {
            return future.get(GENERATE_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            future.cancel(true);
            log.error("Text-to-SQL 超过 {}s 总预算，直接返回失败，问题：{}", GENERATE_TIMEOUT.toSeconds(), message);
            return Result.fail("Text-to-SQL 生成超时");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("Text-to-SQL 生成被中断，问题：{}", message);
            return Result.fail("Text-to-SQL 生成被中断");
        } catch (ExecutionException e) {
            log.error("Text-to-SQL 生成异常，问题：{}", message, e.getCause());
            return Result.fail("Text-to-SQL 生成失败");
        }
    }

    /** 生成逻辑本体：最多 {@value #MAX_SQL_ATTEMPTS} 次“生成 + 校验”，由 generateSql 施加总超时 */
    private Result<String> doGenerateSql(String message) {
        SqlExplorer explorer = new SqlExplorer(jdbcTemplate, PREVIEW_ROWS);
        for (int attempt = 1; attempt <= MAX_SQL_ATTEMPTS; attempt++) {
            try {
                String answer = chatClient.prompt()
                        .options(ChatOptions.builder().temperature(0.0))
                        .system(systemPrompt())
                        .user(message)
                        .tools(explorer)
                        .call()
                        .content();

                // 内层工具已返回连接失败：重试没有意义，直接以 1001 结束
                if (explorer.isConnectionFailed()) {
                    log.error("Text-to-SQL 内层工具数据库连接失败，直接返回 1001，问题：{}", message);
                    return Result.fail(ResultEnum.DB_LINK_ERROR);
                }

                String sql = extractSql(answer);
                if (isSystemTableSql(sql)) {
                    // 系统表查询能执行但不是用户要的业务答案，宁可兜底也不要当最终 SQL 返回
                    log.warn("Text-to-SQL 第 {}/{} 次模型返回系统表查询，已丢弃：{}", attempt, MAX_SQL_ATTEMPTS, sql);
                    sql = "";
                }
                if (sql.isBlank()) {
                    // 兜底：模型跑偏时退回到“最后一次成功执行的业务 SQL”
                    sql = explorer.getLastVerifiedSql();
                }
                if (sql.isBlank()) {
                    log.warn("Text-to-SQL 第 {}/{} 次未生成有效 SQL，问题：{}，模型输出：{}",
                            attempt, MAX_SQL_ATTEMPTS, message, answer);
                    continue;
                }
                if (!verifySql(sql)) {
                    log.warn("Text-to-SQL 第 {}/{} 次生成的 SQL 执行失败，问题：{}，SQL：{}",
                            attempt, MAX_SQL_ATTEMPTS, message, sql);
                    continue;
                }
                log.info("Text-to-SQL 第 {}/{} 次生成 SQL：{}", attempt, MAX_SQL_ATTEMPTS, sql);
                return Result.success(sql);
            } catch (DbConnectionFailureException e) {
                log.error("Text-to-SQL 校验 SQL 时数据库连接失败，直接返回 1001，问题：{}，原因：{}", message, e.getMessage());
                return Result.fail(ResultEnum.DB_LINK_ERROR);
            } catch (Exception e) {
                log.error("Text-to-SQL 第 {}/{} 次调用失败，问题：{}", attempt, MAX_SQL_ATTEMPTS, message, e);
            }
        }
        log.error("Text-to-SQL 连续 {} 次生成并校验 SQL 失败，直接返回失败，问题：{}", MAX_SQL_ATTEMPTS, message);
        return Result.fail("连续 " + MAX_SQL_ATTEMPTS + " 次生成并校验 SQL 失败");
    }

    /** 试执行生成的 SQL，数据库能接受后才算成功 */
    private boolean verifySql(String sql) {
        try {
            jdbcTemplate.queryForList(ReadOnlySqlValidator.validate(sql));
            return true;
        } catch (Exception e) {
            if (DbConnectionFailures.isConnectionFailure(e)) {
                throw new DbConnectionFailureException(e);
            }
            log.warn("Text-to-SQL 校验 SQL 失败，sql：{}，原因：{}", sql, e.getMessage());
            return false;
        }
    }

    /** 校验阶段发现连接失败时抛出，用于跳出重试循环 */
    private static class DbConnectionFailureException extends RuntimeException {

        DbConnectionFailureException(Throwable cause) {
            super(cause.getMessage(), cause);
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

    /** 判断 SQL 是否在查系统表，这种语句能执行但给不出业务答案 */
    private boolean isSystemTableSql(String sql) {
        String lower = sql.toLowerCase(Locale.ROOT);
        return lower.contains("information_schema") || lower.contains("pg_catalog") || lower.contains("pg_tables");
    }

    /** 基础提示词 + 业务表结构，首次调用时加载并缓存；schema 变更后需重启生效 */
    private String systemPrompt() {
        if (systemPrompt == null) {
            synchronized (this) {
                if (systemPrompt == null) {
                    systemPrompt = loadSystemPrompt() + "\n\n" + loadSchemaDescription();
                }
            }
        }
        return systemPrompt;
    }

    /** 从 JDBC 元数据读业务表与列，避免内层模型在运行期反复探索系统表 */
    private String loadSchemaDescription() {
        StringBuilder sb = new StringBuilder("当前数据库的业务表结构：\n");
        boolean found = false;
        try (Connection connection = jdbcTemplate.getDataSource().getConnection()) {
            DatabaseMetaData metaData = connection.getMetaData();
            try (ResultSet tables = metaData.getTables(null, null, "%", null)) {
                while (tables.next()) {
                    String schema = tables.getString("TABLE_SCHEM");
                    String type = tables.getString("TABLE_TYPE");
                    if (schema != null && schema.equalsIgnoreCase("INFORMATION_SCHEMA")) {
                        continue;
                    }
                    if (!"TABLE".equalsIgnoreCase(type) && !"BASE TABLE".equalsIgnoreCase(type)) {
                        continue;
                    }
                    String table = tables.getString("TABLE_NAME");
                    sb.append("\n表 ").append(table).append("：\n");
                    appendColumns(sb, metaData, schema, table);
                    found = true;
                }
            }
        } catch (Exception e) {
            log.warn("读取数据库表结构失败，内层模型需自行用 information_schema 探索：{}", e.getMessage());
            return "未能读取表结构，可用 executeSql 查询 information_schema.tables / information_schema.columns 探索，禁止查询 pg_catalog。";
        }
        hasBusinessTable = found;
        if (!found) {
            sb.append("（当前库没有任何业务表）\n");
        }
        return sb.toString();
    }

    private void appendColumns(StringBuilder sb, DatabaseMetaData metaData, String schema, String table) throws Exception {
        try (ResultSet columns = metaData.getColumns(null, schema, table, "%")) {
            while (columns.next()) {
                sb.append("  ").append(columns.getString("COLUMN_NAME"))
                        .append(' ').append(columns.getString("TYPE_NAME"))
                        .append('\n');
            }
        }
    }

    @PreDestroy
    public void shutdown() {
        generateExecutor.shutdownNow();
    }
}
