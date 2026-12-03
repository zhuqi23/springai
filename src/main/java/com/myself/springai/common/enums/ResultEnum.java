package com.myself.springai.common.enums;

import lombok.Getter;

/**
 * 统一返回状态码与提示信息。
 *
 * <p>包名使用 enums 而非 enum，因为 enum 是 Java 关键字，不能作为包名或标识符。</p>
 */
@Getter
public enum ResultEnum {

    /** 成功 */
    SUCCESS("0000", "成功"),
    DB_LINK_ERROR("1001", "数据库连接失败"),
    DB_SQL_ERROR("1002", "数据库 SQL 错误"),
    /** 失败 */
    FAIL("1111", "失败");

    /** 状态码，与 Result 中的状态码常量保持一致 */
    private final String code;

    /** 提示信息 */
    private final String message;

    ResultEnum(String code, String message) {
        this.code = code;
        this.message = message;
    }
}
