package com.demo.miniprogram.controller;

import com.demo.miniprogram.common.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 健康检查接口 - 供部署脚本判断后端是否真正就绪。
 *
 * 不做任何数据库读写，不会因表结构或数据问题失败；
 * 已加入 JwtAuthFilter 白名单（/api/health），无需登录即可访问。
 */
@RestController
@RequiredArgsConstructor
public class HealthController {

    /**
     * 存活探针：进程起来且 Spring MVC 能处理请求即返回 200。
     * remote-restart.sh 用它确认重启成功，避免"端口被别的进程占用"导致的误报。
     */
    @GetMapping("/api/health")
    public Result<Map<String, Object>> health() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("status", "UP");
        data.put("service", "zhaosheng-miniprogram");
        data.put("time", LocalDateTime.now().toString());
        return Result.ok(data);
    }
}
