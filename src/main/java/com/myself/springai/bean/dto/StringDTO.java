package com.myself.springai.bean.dto;

import com.fasterxml.jackson.annotation.JsonAlias;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class StringDTO {
    @JsonAlias({"value", "stringDTO", "content"})
    private String value;
}
