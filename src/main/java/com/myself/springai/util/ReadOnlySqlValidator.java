package com.myself.springai.util;

import org.apache.commons.lang3.StringUtils;
import java.util.Locale;

public class ReadOnlySqlValidator {
    private ReadOnlySqlValidator() {
    }

    /**
     * 归一化并校验只读 SQL。
     *
     * @param sql 待校验 SQL
     * @return 去掉结尾分号后的 SQL
     * @throws IllegalArgumentException 校验不通过，message 可直接返回给模型
     */
    public static String validate(String sql) {
        if (StringUtils.isBlank(sql)) {
            throw new IllegalArgumentException("SQL 不能为空");
        }

        String sqlText = sql.trim();
        while (sqlText.endsWith(";")) {
            sqlText = sqlText.substring(0, sqlText.length() - 1).trim();
        }

        // 允许模型带一个结尾分号，其余分号视为多语句直接拒绝
        String normalized = sqlText.toLowerCase(Locale.ROOT);
        if (!normalized.startsWith("select") && !normalized.startsWith("with")) {
            throw new IllegalArgumentException("仅支持 SELECT 查询");
        }
        if (normalized.contains(";") || normalized.contains("--") || normalized.contains("/*")
                || normalized.contains("into outfile") || normalized.contains("for update")) {
            throw new IllegalArgumentException("查询语句不合法：禁止多语句、注释、写文件与加锁查询");
        }
        return sqlText;
    }
}
