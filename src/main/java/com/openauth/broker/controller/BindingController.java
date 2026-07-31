package com.openauth.broker.controller;

import com.openauth.broker.dto.ApiResponse;
import com.openauth.broker.entity.UserBinding;
import com.openauth.broker.repository.UserBindingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 绑定关系管理接口
 */
@RestController
@RequestMapping("/api/binding")
@RequiredArgsConstructor
public class BindingController {

    private final UserBindingRepository userBindingRepository;

    /**
     * 查询用户的所有绑定关系
     * GET /api/binding/list?source_app_id=xxx&source_user_id=xxx
     */
    @GetMapping("/list")
    public ApiResponse<List<UserBinding>> listBindings(
            @RequestParam("source_app_id") String sourceAppId,
            @RequestParam("source_user_id") String sourceUserId) {
        List<UserBinding> bindings = userBindingRepository
                .findBySourceAppIdAndSourceUserId(sourceAppId, sourceUserId);
        return ApiResponse.success(bindings);
    }

    /**
     * 解绑 (停用绑定关系)
     * POST /api/binding/{id}/unbind
     */
    @PostMapping("/{id}/unbind")
    public ApiResponse<String> unbind(@PathVariable Long id) {
        return userBindingRepository.findById(id)
                .map(binding -> {
                    binding.setStatus("DISABLED");
                    userBindingRepository.save(binding);
                    return ApiResponse.success("解绑成功", "OK");
                })
                .orElse(ApiResponse.error(404, "绑定关系不存在"));
    }

    /**
     * 重新绑定 (启用绑定关系)
     * POST /api/binding/{id}/rebind
     */
    @PostMapping("/{id}/rebind")
    public ApiResponse<String> rebind(@PathVariable Long id) {
        return userBindingRepository.findById(id)
                .map(binding -> {
                    binding.setStatus("ACTIVE");
                    userBindingRepository.save(binding);
                    return ApiResponse.success("重新绑定成功", "OK");
                })
                .orElse(ApiResponse.error(404, "绑定关系不存在"));
    }
}
