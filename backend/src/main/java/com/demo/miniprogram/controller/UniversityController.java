package com.demo.miniprogram.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.demo.miniprogram.common.Result;
import com.demo.miniprogram.entity.University;
import com.demo.miniprogram.entity.UniversityScoreLine;
import com.demo.miniprogram.mapper.UniversityMapper;
import com.demo.miniprogram.mapper.UniversityScoreLineMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 高校信息公开接口 - 供前端小程序展示高校列表和详情
 */
@RestController
@RequestMapping("/api/university")
@RequiredArgsConstructor
public class UniversityController {

    private final UniversityMapper universityMapper;
    private final UniversityScoreLineMapper scoreLineMapper;

    /** 参与位次比较的批次：本科批 */
    private static final String BATCH_UNDERGRADUATE = "本科批";

    /**
     * 获取高校列表。
     *
     * 排序规则（按办学层次 + 录取位次）：
     *   1) 先按办学层次分层：本科在前、专科在后（level 字段）；
     *   2) 同层次内，按【本科批】在【最近年份】的最低位次升序
     *      （min_section > 0，数字越小=排名越靠前=越知名）；
     *   3) 无本科批数据的学校，在同层次内置后，再按创建时间倒序 + ID 升序兜底。
     *
     * 注意：位次只在【同一批次】内可比。本科提前批与专科批的位次区间存在大量重叠，
     *       跨批次直接比较会得出错误结论（如专科提前批排到本科批前面），因此只取【本科批】参与位次比较。
     */
    @GetMapping("/list")
    public Result<List<University>> list() {
        List<University> list = universityMapper.selectList(
                new LambdaQueryWrapper<University>()
        );

        List<UniversityScoreLine> lines = scoreLineMapper.selectList(
                new LambdaQueryWrapper<UniversityScoreLine>()
        );

        // 每所大学【本科批】最近出现的有效年份（忽略 min_section <= 0 的异常占位数据）
        Map<Integer, Integer> latestYear = new HashMap<>();
        for (UniversityScoreLine line : lines) {
            if (line.getUniversityId() == null || line.getYear() == null) continue;
            if (!BATCH_UNDERGRADUATE.equals(line.getLocalBatch())) continue;
            if (line.getMinSection() == null || line.getMinSection() <= 0) continue;
            latestYear.merge(line.getUniversityId(), line.getYear(), Math::max);
        }

        // 最近年份内【本科批】的最低位次（排名越靠前数字越小）
        Map<Integer, Integer> bestSection = new HashMap<>();
        for (UniversityScoreLine line : lines) {
            if (line.getUniversityId() == null || line.getYear() == null) continue;
            if (!BATCH_UNDERGRADUATE.equals(line.getLocalBatch())) continue;
            Integer uid = line.getUniversityId();
            if (line.getYear().intValue() != latestYear.getOrDefault(uid, -1)) continue;
            if (line.getMinSection() == null || line.getMinSection() <= 0) continue;
            bestSection.merge(uid, line.getMinSection(), Math::min);
        }

        Comparator<University> byReputation = (a, b) -> {
            // 1) 办学层次优先：本科在前、专科在后
            int levelCmp = Integer.compare(levelOrder(a.getLevel()), levelOrder(b.getLevel()));
            if (levelCmp != 0) return levelCmp;

            // 2) 同层次内按本科批位次升序
            Integer sa = bestSection.get(a.getId());
            Integer sb = bestSection.get(b.getId());
            if (sa == null && sb == null) return byCreatedDesc(a, b);
            if (sa == null) return 1; // 无本科批位次数据排后面
            if (sb == null) return -1;
            int cmp = Integer.compare(sa, sb);
            if (cmp != 0) return cmp;
            return byCreatedDesc(a, b);
        };
        list.sort(byReputation);

        return Result.ok(list);
    }

    /** 办学层次排序权重：本科=0，专科=1，其余=2 */
    private static int levelOrder(String level) {
        if (level == null) return 2;
        if (level.contains("本科")) return 0;
        if (level.contains("专科")) return 1;
        return 2;
    }

    /** 创建时间倒序（null 稳定排后，符合 TimSort 传递性契约，ID 升序兜底） */
    private int byCreatedDesc(University a, University b) {
        int timeCmp = Comparator.nullsLast(Comparator.<java.time.LocalDateTime>reverseOrder())
                .compare(a.getCreatedAt(), b.getCreatedAt());
        if (timeCmp != 0) return timeCmp;
        return Comparator.nullsLast(Comparator.<Integer>naturalOrder())
                .compare(a.getId(), b.getId());
    }

    /**
     * 获取高校详情
     */
    @GetMapping("/{id}")
    public Result<University> detail(@PathVariable Integer id) {
        University university = universityMapper.selectById(id);
        if (university == null) {
            return Result.fail(404, "高校不存在");
        }
        return Result.ok(university);
    }

    /**
     * 获取高校录取分数线（广东生源，掌上高考真实数据）
     */
    @GetMapping("/{id}/score-lines")
    public Result<List<UniversityScoreLine>> scoreLines(@PathVariable Integer id) {
        List<UniversityScoreLine> lines = scoreLineMapper.selectList(
                new LambdaQueryWrapper<UniversityScoreLine>()
                        .eq(UniversityScoreLine::getUniversityId, id)
                        .orderByDesc(UniversityScoreLine::getYear)
                        .orderByAsc(UniversityScoreLine::getLocalType)
        );
        return Result.ok(lines);
    }
}
