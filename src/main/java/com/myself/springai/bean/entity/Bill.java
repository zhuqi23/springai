package com.myself.springai.bean.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 账单流水实体，对应表 bill：微信支付原始交易记录，只存事实不做加工。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Bill {

    /** 主键，Oracle IDENTITY 自增 */
    private Long id;

    /** 交易时间 */
    private LocalDateTime tradeTime;

    /** 交易类型：商户消费/转账/红包 */
    private String tradeType;

    /** 交易对方（收单机构）：深圳地铁、高德打车 */
    private String tradeTarget;

    /** 商品：湘味小厨、乘车码 */
    private String product;

    /** 收/支：EXPENSE / INCOME */
    private String direction;

    /** 金额（元） */
    private BigDecimal amount;

    /** 支付方式：零钱/银行卡 */
    private String payMethod;

    /** 当前状态：支付成功/已退款 */
    private String status;

    /** 交易单号（幂等键，防微信重复推送） */
    private String tradeNo;

    /** 商户单号 */
    private String merchantNo;

    /** 备注 */
    private String remark;

    /** 入库时间 */
    private LocalDateTime createTime;
}
