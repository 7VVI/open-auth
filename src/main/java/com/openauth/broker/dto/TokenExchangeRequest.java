package com.openauth.broker.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 授权码换取Token请求
 */
@Data
public class TokenExchangeRequest {

    @NotBlank(message = "授权码不能为空")
    private String code;

    @NotBlank(message = "应用ID不能为空")
    private String appId;

    @NotBlank(message = "应用密钥不能为空")
    private String appSecret;
}
