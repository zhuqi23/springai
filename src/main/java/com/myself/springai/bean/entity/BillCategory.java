package com.myself.springai.bean.entity;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 账单分类关系实体，对应表 bill_category：账单与分类的关联结果。
 * 入库时把映射表给出的分类与 tags 一并固化，查询阶段直读，不再回溯映射表。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class BillCategory {

    /** 主键，Oracle IDENTITY 自增 */
    private Long id;

    /** 账单，逻辑外键 bill.id */
    private Long billId;

    /** 分类，逻辑外键 category.id */
    private Long categoryId;

    /** 消费标签（冗余自映射表）：湘菜 */
    private String tags;

    /** 本次分类来源：RULE / LLM / USER */
    private String source;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    private LocalDateTime createTime;
}
