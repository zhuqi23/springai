package com.myself.springai.util;

import java.net.ConnectException;
import java.net.UnknownHostException;
import java.sql.SQLException;
import java.sql.SQLNonTransientConnectionException;
import java.sql.SQLRecoverableException;
import java.sql.SQLTransientConnectionException;

import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.CannotGetJdbcConnectionException;

/**
 * 判断 JDBC 异常是否属于“数据库连接失败”。
 *
 * <p>连接层故障重试没有意义，调用方应据此直接返回 {@code 1001} 而不再重试。</p>
 */
public final class DbConnectionFailures {

    private DbConnectionFailures() {
    }

    public static boolean isConnectionFailure(Throwable throwable) {
        Throwable current = throwable;
        while (current != null) {
            if (current instanceof CannotGetJdbcConnectionException
                    || current instanceof DataAccessResourceFailureException
                    || current instanceof SQLTransientConnectionException
                    || current instanceof SQLNonTransientConnectionException
                    || current instanceof SQLRecoverableException
                    || current instanceof ConnectException
                    || current instanceof UnknownHostException) {
                return true;
            }
            // SQLState 以 08 开头表示连接异常（如 08001、08S01）
            if (current instanceof SQLException sqlException
                    && sqlException.getSQLState() != null
                    && sqlException.getSQLState().startsWith("08")) {
                return true;
            }
            Throwable cause = current.getCause();
            current = cause == current ? null : cause;
        }
        return false;
    }
}
