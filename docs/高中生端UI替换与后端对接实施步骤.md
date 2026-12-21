# 高中生端 UI 替换与后端对接实施步骤

本文档用于把高中生端替换为新的 HTML/UI，并在不破坏大学生端、志愿者端、教师端和管理员端的前提下完成后端对接。

## 一、替换范围

高中生端现有页面入口：

- `src/pages/student/home.vue`：高中生首页
- `src/pages/student/university-list.vue`：高校信息
- `src/pages/student/ask-question.vue`：向志愿者提问
- `src/pages/student/my-questions.vue`：我的提问
- `src/pages/student/qa-forum.vue`：问答广场
- `src/pages/student/qa-detail.vue`：问答详情
- `src/pages/student/profile.vue`：我的
- `src/pages/student/notifications.vue`：消息通知

登录、角色选择、公共详情和大学生端页面不要在本次替换中删除：

- `src/pages/index/index.vue`
- `src/pages/common/login.vue`
- `src/pages/common/qa-detail.vue`
- `src/pages/volunteer/`
- `src/pages/admin/`
- `src/pages/teacher/`

新 UI 建议单独建立 `src/components/StudentCommunityPrototype.vue`，再由高中生页面引用。这样可以完整替换高中生页面，又不会把 HTML 样式混入其他角色。

## 二、开始前备份与分支

1. 查看当前状态，确认没有未提交的个人修改：

   ```powershell
   git status
   git switch main
   git pull --ff-only origin main
   git switch -c student-ui-replacement
   ```

2. 先复制新的 HTML 到 `prototype/student.html`，保留原文件作对照。
3. 不要直接覆盖 `src/pages/student/home.vue` 后再凭视觉猜功能；先把 HTML 中的每个交互整理成清单。
4. 每完成一个模块就提交一次，建议提交顺序为：UI、接口封装、页面接线、后端、数据库、测试。

## 三、先拆解新 HTML

把 HTML 组件拆成以下几类，并为每一项标注数据来源、点击行为和身份要求：

| UI 区域 | 高中生端作用 | 数据来源 |
|---|---|---|
| 顶部安全区 | 预留灵动岛/状态栏空间，显示头像、昵称和消息铃铛 | `GET /api/student/my-info`、通知接口 |
| 首页动态 | 展示关注内容、最新问答或本校内容 | 问答/论坛列表接口 |
| 高校信息 | 搜索高校、查看高校详情和宣传资料 | `UniversityController`、高校 API |
| 提问入口 | 选择志愿者并提交问题 | `POST /api/qa/ask` |
| 问答详情 | 查看完整问题、回答、评论并继续互动 | `GET /api/qa/{id}`、评论接口 |
| 我的提问 | 查看本人提出的问题及回答状态 | `GET /api/qa/my-questions` |
| 个人中心 | 编辑资料、消息通知、退出登录 | 学生资料和通知接口 |
| 底部导航 | 首页、高校、答疑、我的四个稳定入口 | `pages.json` 与自定义 tabbar |

每个按钮必须明确使用 `navigateTo`、`switchTab` 或 `reLaunch`。带底部导航的页面只能使用 `switchTab`；详情页使用 `navigateTo`，否则会出现 `switchTab:fail can not switch to no-tabBar page`。

## 四、前端 UI 替换

1. 新建 `src/components/StudentCommunityPrototype.vue`，先只实现静态结构和响应式尺寸。
2. 顶部使用 `env(safe-area-inset-top)` 或项目已有安全区变量；不要把内容贴到灵动岛区域。
3. 所有列表使用真实数组状态，删除 HTML 中的演示帖子、固定数字和固定未读数。
4. 帖子列表只显示标题和正文摘要，超过上限截断并显示“...”；详情页显示完整内容。
5. 评论区按“头像和姓名、身份标签、评论内容、时间、回复、点赞”排列；回复内容收起，点击后展开。
6. 发帖、提问、评论、回复、举报等操作都显示当前身份标签：大学生、志愿者或高中生。本次高中生端默认使用“高中生”。
7. 举报按钮采用长按触发，长按后弹出举报窗口，避免明面按钮误触。
8. 底部 tabbar 每个图标必须不同，不能复用“我的”图标作为队伍或答疑图标。
9. 修改 `src/pages.json` 中高中生页面的导航样式和页面标题；不要删除大学生端所需页面注册。
10. 新页面只在 `src/pages/student/*.vue` 中引用原型组件，例如：

    ```vue
    <template><StudentCommunityPrototype page="home" /></template>
    <script setup>
    import StudentCommunityPrototype from '@/components/StudentCommunityPrototype.vue'
    </script>
    ```

## 五、前端接口接线

先复用已有封装，不要在页面里直接写请求地址：

- `src/api/student.js`：学生注册、读取本人信息
- `src/api/qa.js`：提问、问题列表、问题详情、回答、论坛、收藏点赞
- `src/api/comment.js`：评论树、回复、评论点赞、举报评论
- `src/api/forum.js`：帖子发布、帖子举报、论坛范围和分类
- `src/api/notification.js`：互动通知、真实未读数、标记已读
- `src/api/university.js`：高校列表和高校详情
- `src/api/profile.js`：个人资料编辑

页面接线规则：

1. `onShow` 时读取真实数据；从详情返回列表后重新加载或更新对应项。
2. 请求失败显示空状态或错误提示，不把失败伪装成固定演示数据。
3. 提交成功后清空表单、关闭弹窗并刷新列表。
4. 所有请求都经过 `src/api/index.js`，由统一请求层携带登录 token。
5. 401 时回到登录页；403 时显示“当前身份无权操作”，不能静默失败。
6. 未读数从接口读取，进入消息页后调用标记已读接口，再刷新角标。

## 六、后端接口审查与修改

后端对应目录为 `backend/src/main/java/com/demo/miniprogram/`。先按以下顺序审查：

1. `controller/StudentController.java`：学生注册、学生信息和学生权限。
2. `controller/QAController.java`：提问、问题详情、回答和问答列表。
3. `controller/ForumCommentController.java`：评论、回复、评论点赞和评论举报。
4. `controller/NotificationController.java`：互动通知、未读数量和已读状态。
5. `controller/UniversityController.java`、`UniversityContentController.java`：高校信息和宣传内容。
6. `service/`、`mapper/`、`entity/`、`dto/`、`vo/`：确认字段、权限和返回结构一致。

每个前端操作都按以下后端链路补齐：

`Controller 路由 -> DTO 参数校验 -> Service 业务规则 -> Mapper 数据库操作 -> VO 返回前端`。

后端必须补齐的规则：

- 高中生只能以高中生身份提交问题、评论和回复；身份从登录用户上下文读取，不能信任前端传入的 role。
- 提问时校验志愿者/回答对象存在且可被高中生访问。
- 论坛范围和分类必须在服务端过滤，前端筛选不能只做本地假过滤。
- 评论回复必须保存 `parent_id` 或等价关系，详情接口返回可展开的评论树。
- 帖子、评论、回答的点赞和收藏必须使用真实关联表，接口返回当前用户状态与总数。
- 举报必须区分帖子、评论、回答目标，并保存举报原因、说明、提交人和处理状态。
- 消息通知只产生“别人回复我的帖子或评论”等真实互动，未读数由数据库统计。
- 所有详情、评论、举报和通知接口都做登录校验、资源可见性校验和身份校验。

## 七、数据库迁移

先检查 `backend/src/main/resources/schema.sql` 和 `backend/src/main/resources/db/` 中是否已有表，再新增迁移，不能重复建表。

高中生端常用数据包括：

- 学生基础资料和高中关联
- 高校、专业和高校宣传内容
- 问答问题、回答、论坛帖子
- 评论和评论回复关系
- 帖子/评论点赞与收藏关系
- 举报、违规记录与申诉
- 互动通知和已读状态

迁移要求：

1. 新增字段允许旧数据为空，并提供默认值或回填脚本。
2. 外键、唯一索引和 `user_id`、`post_id`、`parent_id` 索引必须明确。
3. 迁移脚本放在 `backend/src/main/resources/db/`，文件名带业务名称。
4. 在测试数据库先执行迁移，再执行服务启动和接口测试。
5. 生产环境迁移前备份数据库，并记录执行时间、版本和回滚 SQL。

## 八、联调顺序

1. 先用真实数据库验证登录和 `GET /api/student/my-info`。
2. 再验证高校列表与详情。
3. 再验证高中生提问、我的提问和问题详情。
4. 再验证评论、回复、点赞和长按举报。
5. 再验证消息通知和真实未读数。
6. 最后验证收藏、个人资料、退出登录和页面返回栈。

每个接口记录：请求参数、登录身份、HTTP 状态码、响应字段、数据库变化和页面结果。发现字段不一致时，优先统一 VO 与前端 API 适配，不要在页面中散落兼容逻辑。

## 九、测试与验收

前端构建：

```powershell
npm.cmd run build:mp-weixin
```

接口和契约测试：

```powershell
node tests\student-ui-contract.test.cjs
node tests\student-api-contract.test.cjs
```

若测试文件尚不存在，先按现有 `tests/volunteer-ui-contract.test.cjs` 的方式补充高中生端契约测试。至少覆盖：

- 页面全部注册且底部导航可切换
- 详情页不能使用 `switchTab`
- 页面没有固定帖子、固定未读数和固定点赞数
- 高中生身份标签正确显示
- 长按举报弹窗可出现并能提交
- 评论回复对象和评论树关系正确
- 退出登录后回到角色选择/登录入口
- 顶部安全区和底部导航不遮挡内容

微信开发者工具验收顺序：清缓存 -> 导入 `dist/build/mp-weixin` -> 登录 -> 高中生注册/登录 -> 逐页点击 -> 查看 Network 和 Console -> 真机检查安全区、长列表、键盘输入和返回按钮。

## 十、提交、发布与回滚

1. 查看变更并排除临时文件：

   ```powershell
   git status
   git diff --check
   ```

2. 分阶段提交：

   ```powershell
   git add src/pages/student src/components/StudentCommunityPrototype.vue src/api
   git commit -m "feat: 替换高中生端 UI"
   git add backend/src/main/java backend/src/main/resources/db tests
   git commit -m "feat: 对接高中生端接口与数据"
   ```

3. 推送测试分支，测试通过后合并到 `main`：

   ```powershell
   git push origin student-ui-replacement
   git switch main
   git pull --ff-only origin main
   git merge --no-ff student-ui-replacement
   git push origin main
   ```

4. 发布顺序：先备份数据库 -> 执行迁移 -> 部署后端 -> 健康检查 -> 构建小程序 -> 上传开发者工具体验版。
5. 回滚顺序：停止新版本流量 -> 恢复后端版本 -> 回滚数据库迁移（仅执行已验证的回滚 SQL）-> 恢复上一版小程序构建。

## 十一、完成标准

- 新 HTML 的每个页面区域都能在高中生端真实显示。
- 所有列表、数字、评论、通知和身份标签来自接口或数据库。
- 高中生、志愿者、队长、管理员之间的权限没有串用。
- 大学生端、志愿者端、教师端、管理员端原有页面不受影响。
- 微信开发者工具无 `switchTab`、`$gwx`、组件缺失和渲染层错误。
- `npm run build:mp-weixin` 通过，接口契约测试通过，数据库迁移可重复验证。
