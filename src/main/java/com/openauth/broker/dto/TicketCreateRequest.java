package com.openauth.broker.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 创建 Ticket 请求
 * 源系统后端调用此接口生成 ticket, 然后用 ticket 重定向用户到 Broker
 */
@Data
public class TicketCreateRequest {

    @NotBlank(message = "应用ID不能为空")
    private String appId;

    @NotBlank(message = "应用密钥不能为空")
    private String appSecret;

    @NotBlank(message = "源用户ID不能为空")
    private String sourceUserId;

    @NotBlank(message = "目标应用ID不能为空")
    private String targetAppId;

    /**
     * 自定义状态参数, 会透传给目标系统回调
     */
    private String state;
}
