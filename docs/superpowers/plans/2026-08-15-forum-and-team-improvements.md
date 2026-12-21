# 论坛/队伍/志愿者六项改动 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 完成用户提出的六项改动：删除副队长、身份标签与大学生端筛选、高中生不可加精华、删除端口预览、学生首页精选问答滚动修复并双端展示、志愿者目标高中改为选填。

**Architecture:** 六项改动彼此独立，按“并行代理”模式拆成 6 个工作流（WS1-WS6），每个工作流由独立子代理在独立 worktree/分支上完成；根代理负责调度、集成、全量验证与推送。WS0 为集成前置（修复 main 上两个过期的契约测试），使全量后端测试保持绿色。

**Tech Stack:** Java 17 / Spring Boot 3.2 / MyBatis-Plus 3.5.5 / uni-app (Vue3) / MySQL 8 / Maven / npm。

---

## 并行代理编排（分别代理）

服务器有 4 个并发槽（含根代理），因此最多 3 个子代理同时运行：

- **Wave A（同时跑 3 个）**：WS1（副队长删除）、WS2（身份标签+筛选）、WS3（精华限制）
- **Wave B（同时跑 3 个）**：WS4（删端口预览）、WS5（首页滚动+双端展示）、WS6（目标高中选填）
- **集成**：全部完成后由根代理依次合并分支 → 全量验证 → 提交推送 `xzq1`（用户指定分支）。

每个子代理的任务书必须包含：明确范围、起始分支、禁止越界文件清单、输出要求（改动摘要+测试结果）。各工作流触碰文件互不重叠（见各任务 Files），冲突风险极低；集成时以 `git log --oneline --name-only` 复查。

---

## 文件结构总览

| 工作流 | 主要改动文件 |
| --- | --- |
| WS0 | `JwtAuthVolunteerLookupContractTest.java`, `QuestionAnswerMapperCategoryContractTest.java` |
| WS1 | `PromoTeam/TeamMember/TeamRoleApplication/TeamVO/MemberVO/MemberDetailVO`, `TeamService/VolunteerService/TeamController`, `schema.sql/team_upgrade.sql`, 迁移 SQL, `team-view/team-audit/audit-list/team-list/team-detail` 页面, 契约测试 |
| WS2 | `src/utils/format.js`, `QuestionItem.vue`, `qa-detail.vue`, `qa-center.vue`, `qa-forum.vue`, `my-comments.vue`, 前端契约测试 |
| WS3 | `ForumModerationService.java`, `forum-moderation.vue`, 迁移 SQL, 契约测试 |
| WS4 | `teacher/home.vue`, 前端契约测试 |
| WS5 | `student/home.vue`, `volunteer/home.vue` |
| WS6 | `VolunteerApplyDTO.java`, `VolunteerService.java`, `register.vue`, `VolunteerHighSchoolRequiredContractTest.java` |

---

## WS0: 集成前置 — 修正 main 上两个过期契约测试

**Files:**
- Modify: `backend/src/test/java/com/demo/miniprogram/config/JwtAuthVolunteerLookupContractTest.java`
- Modify: `backend/src/test/java/com/demo/miniprogram/mapper/QuestionAnswerMapperCategoryContractTest.java`

背景：main 基线 `mvn test` 有 2 个失败，均来自测试与代码脱节（不是本次六项改动引入）：
1. `JwtAuthFilter` 已改为“不限状态”的 `selectList`（含 CANCELLED/PENDING 志愿者，注释说明原因），测试却仍断言 `Volunteer::getStatus, "APPROVED"`。
2. `QuestionAnswerMapper.selectForumPosts` 已是 6 参数签名，测试仍反射 2 参数签名。

- [ ] **Step 1: 修改 JWT 契约测试，匹配当前有意行为**

把 `JwtAuthVolunteerLookupContractTest.qaRequestsHandleMultipleVolunteerRowsForOneOpenid` 中
```java
assertTrue(source.contains("Volunteer::getStatus, \"APPROVED\""));
```
替换为：
```java
// main 有意识别全部志愿者身份（含 CANCELLED/PENDING），仅要求按 openid+时间排序
assertTrue(source.contains("eq(Volunteer::getOpenid, openid)"));
assertTrue(source.contains("orderByDesc(Volunteer::getUpdatedAt)"));
```

- [ ] **Step 2: 修改分类契约测试的反射签名**

`QuestionAnswerMapperCategoryContractTest` 中 `getMethod("selectForumPosts", Page.class, String.class)` 改为 6 参签名：
```java
Method method = QuestionAnswerMapper.class.getMethod(
        "selectForumPosts",
        com.baomidou.mybatisplus.extension.plugins.pagination.Page.class,
        String.class, String.class, Integer.class, Integer.class, String.class
);
```

- [ ] **Step 3: 运行后端全量测试确认全绿**

```bash
mvn -f backend/pom.xml test
```
Expected: `Tests run: 21, Failures: 0, Errors: 0`。

- [ ] **Step 4: 提交**

```bash
git add backend/src/test/java/com/demo/miniprogram/config/JwtAuthVolunteerLookupContractTest.java backend/src/test/java/com/demo/miniprogram/mapper/QuestionAnswerMapperCategoryContractTest.java
git commit -m "test: 对齐 JWT 志愿者判定与 forum 列表签名的契约测试"
```

---

## WS1: 删除副队长（先审计，再删除）

**Files:**
- Modify: `backend/src/main/java/com/demo/miniprogram/entity/PromoTeam.java:41-42`, `TeamMember.java:31`, `TeamRoleApplication.java:13/33`, `TeamVO.java:49-50`, `MemberVO.java:37`, `MemberDetailVO.java:39`
- Modify: `backend/src/main/java/com/demo/miniprogram/service/TeamService.java`（副队长相关分支，见步骤）
- Modify: `backend/src/main/java/com/demo/miniprogram/service/VolunteerService.java:336-350`
- Modify: `backend/src/main/java/com/demo/miniprogram/controller/TeamController.java:181-210`
- Modify: `backend/src/main/resources/schema.sql:161/175/182-198`, `db/team_upgrade.sql:9/25/31-45`
- Create: `backend/src/main/resources/db/vice_captain_removal.sql`
- Modify: `src/pages/volunteer/team-view.vue:90/128-129/212/380/390/404`, `src/pages/admin/team-audit.vue:97-104`, `src/pages/admin/audit-list.vue:293-301/375/765`, `src/pages/admin/team-list.vue:98`, `src/pages/teacher/team-detail.vue:59`, `src/api/team.js:71-74`, `src/api/admin.js:304-312`
- Create: `backend/src/test/java/com/demo/miniprogram/service/ViceCaptainRemovalContractTest.java`

- [ ] **Step 1: 审计副队长的实际作用**

逐条核对以下使用点，确认副队长只承担“队长离队时自动接任”的展示性角色，无独立业务价值：
`TeamService` 253-267（接任）、302-304（退队清位）、523（排序）、647-800（申请/审核）、969-975（详情字段）、1198-1211（移出清位）；`VolunteerService` 336-350（取消清位）；前端仅角色徽标与“申请副队长”按钮。

Expected: 审计结论写进提交信息，删除是安全的（队长离队改为直接推举其他成员或解散，原逻辑已有兜底分支）。

- [ ] **Step 2: 后端实体与 VO 删除副队长**

`PromoTeam.java` 删除字段 `viceCaptainVolunteerId`；`TeamMember.java` 角色注释改为 `CAPTAIN/MEMBER`；`TeamRoleApplication.java` 注释去掉 VICE_CAPTAIN；`TeamVO.java` 删除 `viceCaptainName`；`MemberVO/MemberDetailVO` 角色注释去掉 VICE_CAPTAIN。

- [ ] **Step 3: TeamService 删除副队长分支**

删除/改写以下逻辑：
- 253-267：队长离队接任分支只保留“推举其他成员或解散”，删除 `viceCaptain` 查询与 `setViceCaptainVolunteerId(null)`；
- 302-304：删除 `else if ("VICE_CAPTAIN".equals(member.getRole()))` 清位分支；
- 523：`ORDER BY CASE role WHEN 'CAPTAIN' THEN 0 WHEN 'VICE_CAPTAIN' THEN 1 ELSE 2 END` 改为 `ORDER BY CASE role WHEN 'CAPTAIN' THEN 0 ELSE 1 END`；
- 650-800：`applyForRole` 删除 VICE_CAPTAIN 校验分支；`auditRoleApplication` 删除 `else if ("VICE_CAPTAIN".equals(...))` 分支；
- 969-975：删除副队长姓名填充；1198-1211：删除 `viceCaptainVolunteerId` 清空与日志。

`TeamController.applyForRole` 校验改为：
```java
if (!"CAPTAIN".equals(applyRole) && !"CAPTAIN_TRANSFER".equals(applyRole)) {
    throw new BusinessException("仅支持申请队长或队长转让");
}
```

- [ ] **Step 4: VolunteerService 清理副队长引用**

`VolunteerService.java` 336-350 删除 `clearedViceCaptain` 的 update 与日志拼接，仅保留队长清理。

- [ ] **Step 5: 数据库迁移**

新建 `backend/src/main/resources/db/vice_captain_removal.sql`（幂等，可重复执行）：
```sql
-- 1) 现有副队长降为普通成员
UPDATE team_member SET role='MEMBER' WHERE role='VICE_CAPTAIN';
-- 2) 拒绝遗留的副队长申请
UPDATE team_role_application SET status='REJECTED', reviewed_at=NOW()
WHERE apply_role='VICE_CAPTAIN' AND status='PENDING';
-- 3) 删除 promo_team 副队长列（幂等）
SET @has_col := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='promo_team' AND COLUMN_NAME='vice_captain_volunteer_id');
SET @sql := IF(@has_col > 0, 'ALTER TABLE promo_team DROP COLUMN vice_captain_volunteer_id', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
```
同步更新 `schema.sql` 与 `db/team_upgrade.sql` 中 `vice_captain_volunteer_id`、`VICE_CAPTAIN` 相关定义。

- [ ] **Step 6: 前端删除副队长入口与徽标**

`team-view.vue`：删除“申请副队长”按钮（128-129）、`VICE_CAPTAIN` 徽标分支（90）、角色文案（212/380）、`isViceCaptain`/`hasViceCaptain`（390/404）。
`team-audit.vue`/`audit-list.vue`：删除 `role === 'VICE_CAPTAIN'` 文案与样式分支。
`team-list.vue`/`team-detail.vue`：删除 `VICE_CAPTAIN` 标签分支。
`api/team.js`/`api/admin.js`：注释去掉“副队长”。

- [ ] **Step 7: 新增删除契约测试**

`ViceCaptainRemovalContractTest.java` 断言（读源码文本）：
```java
assertFalse(teamSource.contains("VICE_CAPTAIN"));
assertFalse(teamSource.contains("viceCaptainVolunteerId"));
assertFalse(promoTeamSource.contains("viceCaptainVolunteerId"));
assertTrue(migrationSql.contains("ALTER TABLE promo_team DROP COLUMN vice_captain_volunteer_id"));
```
同时 `git grep -n "VICE_CAPTAIN" -- backend/src tests` 应无残留（迁移 SQL 中用于 UPDATE 的历史值除外，可加注释说明）。

- [ ] **Step 8: 运行测试与提交**

```bash
mvn -f backend/pom.xml test
npm run build:mp-weixin
git add -A && git commit -m "feat: 删除副队长角色，队长离队改为推举成员或解散队伍"
```

---

## WS2: 身份标签（-高中生 / -大学生）与大学生端身份筛选

**Files:**
- Modify: `src/utils/format.js`
- Modify: `src/components/QuestionItem.vue`, `src/pages/common/qa-detail.vue`, `src/pages/volunteer/qa-center.vue`, `src/pages/student/qa-forum.vue`, `src/pages/common/my-comments.vue`
- Create: `tests/identity-label-contract.test.mjs`

后端无需改动：`/api/qa/forum` 已支持 `authorType` 参数，`QAVO.authorType`、评论 `userType` 均已返回。

- [ ] **Step 1: 新增统一标签函数**

`src/utils/format.js` 追加：
```js
export function formatIdentityName(name, type) {
  const suffix = type === 'student' ? '-高中生' : '-大学生'
  return (name || '匿名用户') + suffix
}
```

- [ ] **Step 2: 帖子列表作者名加标签**

`QuestionItem.vue`：`{{ data.askerName }}` → `{{ formatIdentityName(data.askerName, data.authorType) }}`，并 `import { formatIdentityName } from '@/utils/format'`。
`qa-forum.vue` 的 `forum__post-author-name` 与 `qa-center.vue` 的 `forum__post-author-name` 同样替换。

- [ ] **Step 3: 详情页作者/回答/评论加标签**

`qa-detail.vue`：
- 帖子作者 `detail__author-name`：`{{ formatIdentityName(post.authorName, post.authorRole) }}`（authorRole 已计算为 student/volunteer）；
- 回答作者 `detail__answer-author-name`：`{{ formatIdentityName(answer.authorName, 'volunteer') }}`；
- 评论作者 `detail__comment-author-name` 与子评论 `detail__comment-child-name`：`{{ formatIdentityName(comment.userName, comment.userType) }}`。

- [ ] **Step 4: 我的评论页加标签**

`my-comments.vue` 作者名后按当前用户身份追加标签（`userStore.isVolunteer ? '-大学生' : '-高中生'`），与后端 `getMyComments` 返回一致。

- [ ] **Step 5: 大学生端问答广场加身份筛选**

`qa-center.vue`：新增第二行筛选（放在分类标签行下方）：
```html
<scroll-view scroll-x class="forum__tags-scroll">
  <view class="forum__tags-list">
    <view v-for="t in authorTypes" :key="t.value"
          :class="['forum__tag', activeAuthorType === t.value && 'forum__tag--active']"
          @tap="switchAuthorType(t.value)">
      <text class="forum__tag-text">{{ t.label }}</text>
    </view>
  </view>
</scroll-view>
```
脚本：
```js
const authorTypes = [
  { label: '全部', value: 'all' },
  { label: '大学生', value: 'volunteer' },
  { label: '高中生', value: 'student' }
]
const activeAuthorType = ref('all')

async function loadPosts(category = activeTag.value, authorType = activeAuthorType.value) {
  const params = { page: 1, size: 50 }
  if (category !== 'all') params.category = category
  if (authorType !== 'all') params.authorType = authorType
  const res = await qaApi.getForumPosts(params)
  posts.value = (res?.records || []).map(post => ({ ...post, askerAvatar: normalizeAvatar(post.askerAvatar) }))
}

async function switchAuthorType(value) {
  activeAuthorType.value = value
  await loadPosts()
}
```
`switchTag` 同步改为 `loadPosts(tag)`。

- [ ] **Step 6: 前端契约测试**

`tests/identity-label-contract.test.mjs`（node --test 风格，参照现有 `tests/*.test.mjs`）断言：
1. `src/utils/format.js` 含 `formatIdentityName` 且 `type === 'student' ? '-高中生' : '-大学生'`；
2. `qa-center.vue` 含 `authorType` 请求参数与 `activeAuthorType`；
3. `qa-detail.vue` 含 `formatIdentityName`。

- [ ] **Step 7: 验证与提交**

```bash
node --test tests/identity-label-contract.test.mjs
npm run build:mp-weixin
git add -A && git commit -m "feat: 帖子/评论作者显示身份标签，大学生端支持按身份筛选"
```

---

## WS3: 高中生内容不能设为精华

**Files:**
- Modify: `backend/src/main/java/com/demo/miniprogram/service/ForumModerationService.java:174-184`
- Modify: `src/pages/volunteer/forum-moderation.vue:21-26`
- Create: `backend/src/main/resources/db/featured_student_restriction.sql`
- Create: `backend/src/test/java/com/demo/miniprogram/service/ForumFeaturedRestrictionContractTest.java`

- [ ] **Step 1: 后端拒绝高中生帖子加精华**

`setFeatured` 在 `requireScopedPost` 与审核公开校验之后插入：
```java
if (featured && "student".equals(post.getAuthorType())) {
    throw new BusinessException("高中生发布的帖子不能设为精华");
}
```

- [ ] **Step 2: 审核页隐藏/禁用精华按钮**

`forum-moderation.vue` 的 `featured` tab：当 `item.authorType === 'student'` 时不显示“设为精华”按钮，显示“高中生内容不可设精华”灰字。

- [ ] **Step 3: 历史数据收敛迁移**

`featured_student_restriction.sql`（幂等）：
```sql
UPDATE Youtube SET is_featured=0, featured_by_type=NULL, featured_by_id=NULL, featured_at=NULL
WHERE author_type='student' AND is_featured=1;
```

- [ ] **Step 4: 契约测试**

`ForumFeaturedRestrictionContractTest.java` 断言 `ForumModerationService` 源码含 `"student".equals(post.getAuthorType())` 与“不能设为精华”，并断言迁移 SQL 存在。

- [ ] **Step 5: 验证与提交**

```bash
mvn -f backend/pom.xml test
npm run build:mp-weixin
git add -A && git commit -m "feat: 限制高中生内容进入精华"
```

---

## WS4: 删除“端口预览”

**Files:**
- Modify: `src/pages/teacher/home.vue`
- Create: `tests/remove-port-preview-contract.test.mjs`

- [ ] **Step 1: 全库确认出现位置**

```bash
git grep -n "端口预览" -- src
```
Expected: 仅 `src/pages/teacher/home.vue`。

- [ ] **Step 2: 删除模板区块**

删除 `teacher/home.vue` 中“预览切换”整段（约 108-127 行，含“👁️ 端口预览”标题与两个 `menu-card`）。

- [ ] **Step 3: 删除脚本与样式**

删除 `switchToStudent`、`switchToVolunteer` 两个函数（254-262）及仅被它们使用的 `menu-card__icon--student/--volunteer` 样式；保留 `promotion.vue` 的“预览效果”（属于宣传资料编辑预览，与端口预览无关）。

- [ ] **Step 4: 契约测试**

`tests/remove-port-preview-contract.test.mjs` 断言 `teacher/home.vue` 不含 `端口预览`、`switchToStudent`、`switchToVolunteer`。

- [ ] **Step 5: 验证与提交**

```bash
node --test tests/remove-port-preview-contract.test.mjs
npm run build:mp-weixin
git add -A && git commit -m "chore: 移除老师端端口预览入口"
```

---

## WS5: 学生首页精选问答滚动修复 + 双端展示

**Files:**
- Modify: `src/pages/student/home.vue`
- Modify: `src/pages/volunteer/home.vue`

- [ ] **Step 1: 复现并定位滚动问题**

微信开发者工具打开学生首页，检查：
1. 页面根节点 `page` 是否被 `height:100%`/`overflow:hidden` 限制；
2. 自定义 `TabBar` 是否 `position:fixed` 覆盖底部内容导致最后几条精选问答不可见/不可点击；
3. 精选问答区块下方是否存在遮挡层。
Expected: 复现“精选问答无法下滑查看其他消息”。

- [ ] **Step 2: 修复学生首页滚动/遮挡**

`student/home.vue` 样式：`.student-home` 增加底部留白，避免固定 TabBar 遮挡：
```scss
.student-home {
  min-height: 100vh;
  background: #F2F6FB;
  padding-bottom: calc(140rpx + env(safe-area-inset-bottom));
}
```
若 Step 1 发现 `page` 高度约束，移除对应 `height/overflow` 限制，确保页面走默认纵向滚动。

- [ ] **Step 3: 大学生端首页增加精选问答区块**

`volunteer/home.vue` 大学生视图（`v-else` 的 `home__body`）中，“今日热搜”区块前插入：
```html
<!-- 精选问答 -->
<view class="home__section">
  <view class="home__section-header">
    <text class="home__section-title">精选问答</text>
    <text class="home__section-more" @tap="goVolunteerPage('/pages/volunteer/qa-center')">查看全部 ›</text>
  </view>
  <view class="home__featured-list">
    <view class="home__featured-item" v-for="qa in featuredQA" :key="qa.id" @tap="goVolunteerPage(`/pages/common/qa-detail?id=${qa.id}`)">
      <text class="home__featured-text">{{ qa.title || qa.questionContent }}</text>
      <text class="home__featured-badge" v-if="qa.isFeatured">精华</text>
    </view>
  </view>
  <view class="home__empty" v-if="featuredQA.length === 0">
    <text class="home__empty-icon">💡</text>
    <text class="home__empty-text">暂无精选问答</text>
  </view>
</view>
```
脚本：新增 `const featuredQA = ref([])`；在 `onShow` 的志愿者分支（或公共段）加载：
```js
const featRes = await qaApi.getFeaturedQA({ page: 1, size: 5 }).catch(() => null)
featuredQA.value = featRes?.records || featRes || []
```
样式按 `home__section` 既有模式补 `.home__featured-list/.home__featured-item/.home__featured-text/.home__featured-badge`。

- [ ] **Step 4: 验证**

```bash
npm run build:mp-weixin
```
开发者工具双端人工验证：学生端首页可下滑查看全部精选问答；大学生端首页显示精选问答并可进入详情。

- [ ] **Step 5: 提交**

```bash
git add -A && git commit -m "fix: 学生首页精选问答滚动遮挡修复，大学生端同步展示精选问答"
```

---

## WS6: 志愿者报名目标高中改为选填

**Files:**
- Modify: `backend/src/main/java/com/demo/miniprogram/dto/VolunteerApplyDTO.java:48-50`
- Modify: `backend/src/main/java/com/demo/miniprogram/service/VolunteerService.java:152-163`
- Modify: `src/pages/volunteer/register.vue`
- Modify: `backend/src/test/java/com/demo/miniprogram/service/VolunteerHighSchoolRequiredContractTest.java`

- [ ] **Step 1: DTO 去掉必填约束**

`VolunteerApplyDTO.java` 删除 `@NotNull(message = "目标高中不能为空")`，注释改为“目标高中ID（选填，报名时可暂不选择）”：
```java
/** 目标高中ID（选填：我要去哪个高中宣传，报名后可再指定） */
private Integer targetHighSchoolId;
```

- [ ] **Step 2: 服务去掉强制校验并保护关联表写入**

`VolunteerService.java` 删除“目标高中强制必填校验”的 if-throw；多对多写入改为：
```java
if (dto.getTargetHighSchoolId() != null) {
    VolunteerHighSchool vhs = new VolunteerHighSchool();
    vhs.setVolunteerId(volunteer.getId());
    vhs.setHighSchoolId(dto.getTargetHighSchoolId());
    volunteerHighSchoolMapper.insert(vhs);
}
```

- [ ] **Step 3: 报名页表单改为选填**

`register.vue`：目标高中 label 去掉 `*`；提示改为“选填：选择你要去宣传的高中，用于匹配队伍和通讯录，可后续指定”；删除 `handleSubmit` 中 `if (!form.targetHighSchoolId)` 校验。

- [ ] **Step 4: 更新契约测试**

`VolunteerHighSchoolRequiredContractTest.applyDTORequiresTargetHighSchool` 改为断言“不再必填”：
```java
String source = Files.readString(Path.of("src/main/java/com/demo/miniprogram/dto/VolunteerApplyDTO.java"));
assertFalse(source.contains("@NotNull(message = \"目标高中不能为空\")"));
assertTrue(source.contains("private Integer targetHighSchoolId;"));
```
保留 `createTeamRequiresTargetHighSchool` 与 `assignHighSchoolsRejectsEmptyList`（建队与管理员分配仍要求目标高中，属既有设计，不随本次改动放宽）。

- [ ] **Step 5: 验证与提交**

```bash
mvn -f backend/pom.xml test
npm run build:mp-weixin
git add -A && git commit -m "feat: 志愿者报名目标高中改为选填"
```

---

## 集成阶段（根代理）

- [ ] **Step 1: 合并**

依次把 WS0-WS6 分支合并到 `xzq1`（用户指定分支），合并顺序 WS0 → WS1 → WS2 → WS3 → WS4 → WS5 → WS6；每次合并后 `git log --oneline --name-only` 检查无意外文件。

- [ ] **Step 2: 全量验证**

```bash
mvn -f backend/pom.xml test
node --test tests/*.test.mjs
npm run build:mp-weixin
git diff --check
```
Expected: 后端全部测试绿；前端契约测试绿；小程序构建成功；diff 无空白错误。

- [ ] **Step 3: 数据库迁移核对**

确认 `vice_captain_removal.sql`、`featured_student_restriction.sql` 已进入提交；部署时需在线上 MySQL 执行，并先备份。

- [ ] **Step 4: 推送**

```bash
git push origin xzq1
```

---

## 自检（Self-Review）

- **Spec 覆盖**：六项需求分别对应 WS1-WS6；WS0 为测试修复，集成阶段保证合入与推送。
- **占位符扫描**：无 TBD/TODO；每步含具体文件、代码或命令。
- **类型/命名一致性**：`formatIdentityName(name, type)` 在 WS2 中统一使用；`authorType` 与后端 `QAVO.authorType` 一致；`VICE_CAPTAIN` 在 WS1 中从代码与 UI 移除。
- **风险提示**：WS1 涉及 DB 迁移（先备份再执行）；WS5 需要真机/开发者工具人工验证滚动；WS6 保留建队与管理员分配的目标高中必填约束，属有意行为。
