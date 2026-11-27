package com.myself.springai.bean.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 微信服务器回调时下发在 URL 查询参数上的字段。
 */
@Data
@NoArgsConstructor
@Schema(name = "WxSignatureDTO", description = "微信回调的查询参数")
public class WxSignatureDTO {

    @Schema(description = "微信加密签名", example = "c7077761a4153401fac7d746b5447e903a5e5b5f")
    private String signature;

    @Schema(description = "时间戳", example = "1700000000")
    private String timestamp;

    @Schema(description = "随机数", example = "1324567890")
    private String nonce;

    @Schema(description = "随机字符串，仅服务器配置校验时需要原样返回", example = "1759157827")
    private String echostr;
}