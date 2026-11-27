package com.myself.springai.controller.config;

import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@Hidden
@RestController
@RequestMapping("/v3/api-docs")
public class ApiDocsConfigController {

    @GetMapping("/swagger-config")
    public Map<String, String> swaggerConfig() {
        return Map.of(
                "configUrl", "/api/v3/api-docs/swagger-config",
                "url", "/api/v3/api-docs",
                "validatorUrl", ""
        );
    }
}
