package com.openauth.broker.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 绑定确认请求
 * 目标系统后端在用户登录成功后调用, 完成绑定并获取授权码
 */
@Data
public class BindConfirmRequest {

    @NotBlank(message = "bindToken不能为空")
    private String bindToken;

    @NotBlank(message = "应用ID不能为空")
    private String appId;

    @NotBlank(message = "应用密钥不能为空")
    private String appSecret;

    @NotBlank(message = "目标系统用户ID不能为空")
    private String targetUserId;

    /**
     * 额外信息 (可选, JSON格式, 如用户昵称等)
     */
    private String extraInfo;
}
