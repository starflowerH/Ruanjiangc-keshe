package com.demo.miniprogram.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 论坛帖子发布审核开关 DTO
 */
@Data
public class ForumAuditConfigDTO {

    /** true=开启帖子审核（需审核后展示）；false=关闭帖子审核（发帖免审核直接公开） */
    @NotNull(message = "请指定帖子审核开关状态")
    private Boolean postAuditEnabled;
}
