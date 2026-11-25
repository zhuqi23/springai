package com.myself.springai.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

	@Bean
	OpenAPI springAiOpenApi() {
		return new OpenAPI()
				.info(new Info()
						.title("Spring AI 接口文档")
						.description("Spring AI 聊天与天气查询接口文档")
						.version("v1"));
	}

}
