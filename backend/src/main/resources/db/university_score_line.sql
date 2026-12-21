-- 幂等建表脚本：广东生源大学录取分数线表
CREATE TABLE IF NOT EXISTS university_score_line (
  `id` int(11) NOT NULL AUTO_INCREMENT,
  `university_id` int(11) NOT NULL COMMENT '关联 university.id',
  `year` int(11) NOT NULL COMMENT '年份',
  `local_type` varchar(32) DEFAULT NULL COMMENT '科类：物理类/历史类',
  `local_batch` varchar(64) DEFAULT NULL COMMENT '批次：本科批/专科批/本科提前批',
  `min_score` int(11) DEFAULT NULL COMMENT '最低分',
  `min_section` int(11) DEFAULT NULL COMMENT '最低位次',
  `filing` int(11) DEFAULT NULL COMMENT '投档线',
  `avg_score` int(11) DEFAULT NULL COMMENT '平均分',
  `created_at` datetime DEFAULT current_timestamp(),
  PRIMARY KEY (`id`),
  KEY `idx_university_year` (`university_id`, `year`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='大学录取分数线表';
