# 高中生端真实数据接入 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 将高中生端论坛、高校、首页和个人中心完全改用服务端真实数据，并移除一对一咨询入口和演示数据。

**Architecture:** 扩展现有问答、通知和高校接口，不建立第二套论坛。后端返回稳定 VO，前端只通过 `src/api` 加载和提交，操作成功后重新读取服务端状态。

**Tech Stack:** Vue 3、uni-app、Pinia、Spring Boot、MyBatis-Plus、MySQL、Node `node:test`、Maven/JUnit 5。

---

## Files

- Create: `backend/src/main/java/com/demo/miniprogram/vo/StudentProfileSummaryVO.java`
- Create: `backend/src/main/java/com/demo/miniprogram/vo/UniversityListVO.java`
- Create: `backend/src/main/java/com/demo/miniprogram/service/StudentProfileSummaryService.java`
- Create: `backend/src/main/java/com/demo/miniprogram/service/UniversityService.java`
- Modify: `backend/src/main/java/com/demo/miniprogram/controller/QAController.java`
- Modify: `backend/src/main/java/com/demo/miniprogram/controller/StudentController.java`
- Modify: `backend/src/main/java/com/demo/miniprogram/controller/UniversityController.java`
- Modify: `backend/src/main/java/com/demo/miniprogram/service/QAService.java`
- Modify: `backend/src/main/java/com/demo/miniprogram/mapper/QuestionAnswerMapper.java`
- Modify: `backend/src/main/java/com/demo/miniprogram/mapper/UniversityMapper.java`
- Modify: `backend/src/main/java/com/demo/miniprogram/vo/QAVO.java`
- Modify: `src/api/student.js`, `src/api/qa.js`, `src/api/university.js`, `src/api/comment.js`, `src/api/forum.js`, `src/api/notification.js`
- Modify: `src/components/StudentCommunityPrototype.vue`, `src/components/StudentForumPrototype.vue`, `src/components/StudentUniversityPrototype.vue`, `src/components/StudentProfilePrototype.vue`

## Task 1: 公开论坛查询

**Tests:** `backend/src/test/java/com/demo/miniprogram/mapper/QuestionAnswerMapperStudentForumContractTest.java`

- [ ] **Step 1: 写失败测试。** 读取 `QuestionAnswerMapper.java`，断言存在 `@Param("keyword")`、`AS author_name` 和 `LIKE CONCAT('%', #{keyword}, '%')`。
- [ ] **Step 2: 运行 `mvn.cmd -f backend/pom.xml -Dtest=QuestionAnswerMapperStudentForumContractTest test`，确认因缺少参数而失败。**
- [ ] **Step 3: 修改 `QAVO`，新增 `authorName`、`authorAvatar`、`authorRole`、`authorMajor`，保留现有 `asker*` 字段。
- [ ] **Step 4: 将 `selectForumPosts` 和 `QAService.listForumPosts` 增加 `keyword`、`relatedId`、`identityRole` 参数；SQL 用 `COALESCE(hss.nickname, hss.name, av.name)` 填充作者，并匹配标题、正文和高校名称。保留 `target_volunteer_id IS NULL`、`audit_status='APPROVED'`、`is_public=1`。
- [ ] **Step 5: 在 `QAController` 的 `/forum` 和 `/featured` 透传关键词、分类、排序及 JWT 身份；运行上述 Maven 测试，预期 PASS。
- [ ] **Step 6: 提交：** `git add backend/src/main/java/com/demo/miniprogram/controller/QAController.java backend/src/main/java/com/demo/miniprogram/service/QAService.java backend/src/main/java/com/demo/miniprogram/mapper/QuestionAnswerMapper.java backend/src/main/java/com/demo/miniprogram/vo/QAVO.java backend/src/test/java/com/demo/miniprogram/mapper/QuestionAnswerMapperStudentForumContractTest.java`；`git commit -m "feat: add searchable student forum query"`。

## Task 2: 高中生个人统计

**Tests:** `backend/src/test/java/com/demo/miniprogram/service/StudentProfileSummaryContractTest.java`

- [ ] **Step 1: 写失败测试。** 断言新 VO 包含 `questionCount`、`favoriteCount`、`replyCount`、`unreadCount`、`profileProgress`、`profileTotal`。
- [ ] **Step 2: 运行 `mvn.cmd -f backend/pom.xml -Dtest=StudentProfileSummaryContractTest test`，确认 VO 不存在导致失败。**
- [ ] **Step 3: 创建 `StudentProfileSummaryVO` 和 `StudentProfileSummaryService`。按 student id 查询公开帖子数、收藏数、互动通知总数、互动未读数；资料字段 `name`、`nickname`、`phone`、`highSchoolId`、`avatarUrl`、`openid` 非空项作为进度，`profileTotal=6`。
- [ ] **Step 4: 在 `StudentController` 增加 `GET /api/student/profile-summary`，仅允许 `relatedType=student`；未认证返回 403。
- [ ] **Step 5: 运行测试，预期 PASS；提交新增 VO、服务、控制器及所需 Mapper，提交信息为 `feat: add student profile summary`。

## Task 3: 高校真实列表

**Tests:** `backend/src/test/java/com/demo/miniprogram/mapper/UniversityListContractTest.java`

- [ ] **Step 1: 写失败测试。** 断言 `UniversityListVO` 有 `Integer id` 和 `Integer volunteerCount`。
- [ ] **Step 2: 运行 `mvn.cmd -f backend/pom.xml -Dtest=UniversityListContractTest test`，确认失败。**
- [ ] **Step 3: 创建 `UniversityListVO`，字段为 `id`、`name`、`logoUrl`、`type`、`summary`、`volunteerCount`；创建 `UniversityService.list(keyword,type)`。
- [ ] **Step 4: 修改 `UniversityController.list` 接收 `keyword`、`type` 并调用服务；Mapper 以真实大学 id 查询，关键词匹配名称，仅统计 `volunteer.status='APPROVED'` 的志愿者；详情 `/api/university/{id}` 保持数字 id。
- [ ] **Step 5: 运行测试，预期 PASS；提交信息为 `feat: add searchable university list`。

## Task 4: 首页服务端推荐与搜索

**Tests:** `tests/student-real-data-api-contract.test.cjs`

- [ ] **Step 1: 写失败测试。** 断言 `StudentCommunityPrototype.vue` 调用 `getFeaturedQA({ ... keyword ... })`、`getForumPosts({ ... keyword ... })`，且不存在 `answers = ref([`。
- [ ] **Step 2: 运行 `node --test tests/student-real-data-api-contract.test.cjs`，确认失败。**
- [ ] **Step 3: 在 `src/api/student.js` 增加 `getProfileSummary()`；首页用 300ms 防抖将关键词和分类传给精选与论坛接口，不再对当前数组做字符串筛选；失败时使用空数组和空态，不回退演示内容。
- [ ] **Step 4: 删除首页“我的咨询”一对一入口，保留公开论坛和高校入口；运行测试和 `npm.cmd run build:mp-weixin`，预期均成功；提交信息为 `feat: load student home from real data`。

## Task 5: 论坛和讨论详情交互

**Tests:** `tests/student-forum-real-data-contract.test.cjs`

- [ ] **Step 1: 写失败测试。** 断言论坛组件不存在静态 `posts = ref([`，且调用 `qaApi.getForumPosts`、`commentApi.addComment`、`forumApi.reportPost`。
- [ ] **Step 2: 运行 `node --test tests/student-forum-real-data-contract.test.cjs`，确认失败。**
- [ ] **Step 3: 列表只调用 `qaApi.getForumPosts`；发帖调用 `qaApi.askQuestion({ title, questionContent, category, universityId, targetVolunteerId: null })`；详情调用 `getQADetail` 和 `getComments`；评论/回复调用 `addComment({ postId, content, parentId })` 后重新加载评论。
- [ ] **Step 4: 帖子点赞、评论点赞、收藏使用现有 toggle API，成功后刷新详情；长按帖子/评论先弹窗，确认后调用 `forumApi.reportPost({ postId, targetType, commentId, reason, detail })`；删除“回答问题”按钮和所有一对一提交。
- [ ] **Step 5: 运行合同测试和 `npm.cmd run build:mp-weixin`，预期 PASS；提交信息为 `feat: connect student forum interactions`。

## Task 6: 高校、个人中心、通知和回归

**Tests:** `tests/student-profile-and-university-real-data-contract.test.cjs`

- [ ] **Step 1: 写失败测试。** 断言高校组件调用 `universityApi.getUniversityList` 并用 `school.id` 跳转，个人中心调用 `studentApi.getProfileSummary` 和 `notificationApi.getInteractionUnreadCount`。
- [ ] **Step 2: 运行 `node --test tests/student-profile-and-university-real-data-contract.test.cjs`，确认失败。**
- [ ] **Step 3: 高校组件在 `onShow` 请求 `getUniversityList({ keyword, type })`，列表 key 和详情参数均使用数字 id；删除固定高校数组。
- [ ] **Step 4: 个人中心并行请求学生资料、统计和互动未读数，展示真实计数和资料进度；菜单改为“我的帖子”“论坛收藏”“消息通知”，删除“浏览记录”和“我的咨询”。通知页加载 `getInteractionNotifications` 后调用 `markInteractionsRead`。
- [ ] **Step 5: 运行 `node --test tests/request-failure-contract.test.cjs tests/student-forum-wxss-contract.test.cjs tests/student-real-data-api-contract.test.cjs tests/student-forum-real-data-contract.test.cjs tests/student-profile-and-university-real-data-contract.test.cjs`，预期 PASS；运行 `npm.cmd run build:mp-weixin` 和 `mvn.cmd -f backend/pom.xml test`，预期分别 exit code 0 和 BUILD SUCCESS；提交信息为 `feat: replace student profile and university demo data`。

## 验收清单

- [ ] 没有帖子、高校、收藏数、未读数和回复数的静态演示数组或固定数字。
- [ ] 高中生只能创建公开论坛帖子，`targetVolunteerId` 始终为 `null`。
- [ ] 发帖、评论、回复、点赞、收藏和举报成功后以服务端数据刷新。
- [ ] 高校详情始终使用数据库数字 id。
- [ ] 互动通知未读数来自数据库，进入通知页后真实清零。
