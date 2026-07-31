package com.openauth.broker.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class AppRegisterRequest {

    @NotBlank(message = "应用ID不能为空")
    private String appId;

    @NotBlank(message = "应用名称不能为空")
    private String appName;

    @NotBlank(message = "回调地址不能为空")
    private String callbackUrl;

    /**
     * 绑定登录地址 (目标系统的登录页, 用户首次授权时跳转到此页面)
     */
    private String bindUrl;

    private String homeUrl;

    private String description;
}
