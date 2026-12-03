package com.myself.springai.common.bean;

import lombok.AllArgsConstructor;
import lombok.Data;
import com.myself.springai.common.enums.ResultEnum;

/**
 * 统一返回结果。
 *
 * @param <T> 业务数据类型
 */
@Data
@AllArgsConstructor
public class Result<T> {

    /** 成功状态码 */
    public static final String SUCCESS_CODE = "0000";

    /** 失败状态码 */
    public static final String FAILURE_CODE = "1111";

    /** 常见提示信息 */
    public static final String SUCCESS_MESSAGE = "操作成功";
    public static final String FAILURE_MESSAGE = "操作失败";
    public static final String PARAM_ERROR_MESSAGE = "参数校验失败";
    public static final String UNAUTHORIZED_MESSAGE = "未登录或登录已过期";
    public static final String FORBIDDEN_MESSAGE = "没有访问权限";
    public static final String NOT_FOUND_MESSAGE = "资源不存在";
    public static final String SYSTEM_ERROR_MESSAGE = "系统繁忙，请稍后重试";
    public static final String AI_ERROR_MESSAGE = "AI 服务调用失败";

    private String code;

    private String message;

    private T data;

    /**
     * 通用构造：指定状态码、提示信息和数据。
     */
    public static <T> Result<T> of(String code, String message, T data) {
        return new Result<>(code, message, data);
    }

    public static <T> Result<T> success() {
        return of(SUCCESS_CODE, SUCCESS_MESSAGE, null);
    }

    public static <T> Result<T> success(T data) {
        return of(SUCCESS_CODE, SUCCESS_MESSAGE, data);
    }

    public static <T> Result<T> success(String message, T data) {
        return of(SUCCESS_CODE, message, data);
    }

    public static <T> Result<T> fail() {
        return of(FAILURE_CODE, FAILURE_MESSAGE, null);
    }

    public static <T> Result<T> fail(String message) {
        return of(FAILURE_CODE, message, null);
    }

    public static <T> Result<T> fail(String message, T data) {
        return of(FAILURE_CODE, message, data);
    }

    public static <T> Result<T> fail(String code, String message, T data) {
        return of(code, message, data);
    }

    public static <T> Result<T> fail(ResultEnum resultEnum) {
        return of(resultEnum.getCode(), resultEnum.getMessage(), null);
    }

    /**
     * 是否成功。
     */
    public boolean isSuccess() {
        return SUCCESS_CODE.equals(code);
    }
}