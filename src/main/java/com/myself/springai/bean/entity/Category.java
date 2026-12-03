package com.myself.springai.bean.entity;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 分类字典实体，对应表 category：封闭集合，财务口径的主维度（餐饮/交通/购物…），
 * 由 aliases 别名把“吃饭/出行”等口语归一到大类。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Category {

    /** 主键，Oracle IDENTITY 自增 */
    private Long id;

    /** 分类名：餐饮/交通/购物，全局唯一 */
    private String name;

    /** 别名（逗号分隔）：吃饭,吃喝,外卖 */
    private String aliases;

    /** 创建时间 */
    private LocalDateTime createTime;
}
