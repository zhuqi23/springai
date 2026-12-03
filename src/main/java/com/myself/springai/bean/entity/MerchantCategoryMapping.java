package com.myself.springai.bean.entity;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 商户映射实体，对应表 merchant_category_mapping：
 * 商户关键词 → 分类/标签的规则缓存。入库时先查本表，命中直接复用分类；
 * 未命中走 LLM 判断并回写，保证同一商户归类稳定、避免重复调用模型。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MerchantCategoryMapping {

    /** 主键，Oracle IDENTITY 自增 */
    private Long id;

    /** 商户关键词：湘味小厨/深圳地铁/高德打车，全局唯一 */
    private String keyword;

    /** 归属分类，逻辑外键 category.id */
    private Long categoryId;

    /** 消费标签（逗号分隔）：湘菜,湖南 */
    private String tags;

    /** 规则来源：RULE / LLM / USER，用户修正优先 */
    private String source;

    /** 创建时间 */
    private LocalDateTime createTime;
}
