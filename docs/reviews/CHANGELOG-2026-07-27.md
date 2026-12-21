# 代码审查日志 - 2026-07-27

## 一、后端改动（已完成）

### 1. 新增高中生字段
**涉及文件**：
- `entity/HighSchoolStudent.java`
- `dto/HighSchoolStudentRegisterDTO.java`
- `controller/StudentController.java`
- `service/AuthService.java`
- `service/ProfileService.java`

**新增字段**：
- `name` VARCHAR(50) - 真实姓名
- `avatarUrl` VARCHAR(500) - 微信头像URL

**字段顺序**：`id → openid → name → avatarUrl → phone → highSchoolId → createdAt`

### 2. 修复 selectById(openid) Bug
**问题**：StudentMapper 主键是 id(Integer)，用 selectById(openid) 查不到数据
**修复**：改为 LambdaQueryWrapper 按 openid 字段查询
**涉及文件**：
- `controller/StudentController.java` (2处)
- `service/ProfileService.java` (2处)

### 3. 数据库迁移
**SQL文件**：`src/main/resources/db/student_add_name_avatar.sql`
**执行状态**：✅ 已执行

```sql
ALTER TABLE high_school_student ADD COLUMN name VARCHAR(50) DEFAULT NULL COMMENT '真实姓名' AFTER openid;
ALTER TABLE high_school_student ADD COLUMN avatar_url VARCHAR(500) DEFAULT NULL COMMENT '微信头像URL' AFTER name;
```

---

## 二、后端需求对照（已通过 95%）

### 业务阶段实现情况

| 阶段 | 功能 | 状态 |
|------|------|------|
| 阶段1-报名期 | 大学生报名、表单字段、自定义字段 | ✅ |
| 阶段2-确认期 | 审核名单、状态流转 | ✅ |
| 阶段3-组队期 | 自动组队、按高中分组、队长通讯录 | ✅ |
| 阶段4-宣传期 | 高中生注册、匹配逻辑、查看学长学姐 | ✅ |
| 阶段5-答疑期 | 提问、回答、精选问答、通知推送 | ✅ |

### 待实现功能（非核心）
- ⚠️ 数据统计看板 (TODO)
- ⚠️ 管理员用户列表 (TODO)
- ⚠️ 权限分配 (TODO)
- ❌ 导出报名名单
- ❌ 导入确认名单

---

## 三、前端审查发现的问题（待修复）

### 🔴 问题 1：edit-profile.vue - 高中生姓名编辑缺失

**文件**：`src/pages/common/edit-profile.vue` 第30-35行

**问题**：姓名输入框只对 volunteer 和 teacher 显示，没有包含 student

**当前代码**：
```vue
<view class="edit-profile__section" v-if="currentRole === 'volunteer' || currentRole === 'teacher'">
```

**应改为**：
```vue
<view class="edit-profile__section" v-if="currentRole === 'volunteer' || currentRole === 'teacher' || currentRole === 'student'">
```

---

### 🔴 问题 2：edit-profile.vue - 高中生保存逻辑缺失

**文件**：`src/pages/common/edit-profile.vue` 第195-196行

**问题**：保存时对高中生只保存 phone，没有保存 name

**当前代码**：
```javascript
} else if (currentRole.value === 'student') {
  updateData.phone = form.phone.trim()
}
```

**应改为**：
```javascript
} else if (currentRole.value === 'student') {
  updateData.name = form.name.trim()
  updateData.phone = form.phone.trim()
}
```

---

### 🔴 问题 3：高中生注册流程缺失（严重）

**发现**：高中生没有单独的注册流程

**当前流程**（login.vue）：
1. 高中生选择角色 → 直接调用 wxLogin 登录 → 跳转首页
2. 没有调用 studentRegister 来注册

**缺失功能**：
- ❌ 无法选择所在高中（highSchoolId）
- ❌ 无法填写真实姓名（name）
- ❌ 无法上传头像（avatarUrl）

**需要新增**：
- 高中生注册页面（选择高中、填写姓名）
- 登录后判断是否已注册，未注册则跳转注册页

---

### 🟡 问题 4：student.js API 注释过时

**文件**：`src/api/student.js` 第11行

**当前注释**：`@param {Object} data - { phone, highSchoolId }`
**应改为**：`@param {Object} data - { name, avatarUrl, phone, highSchoolId }`

---

## 四、前端正常部分

| 功能 | 状态 | 说明 |
|------|------|------|
| 登录时保存 name | ✅ | login.vue 第306行 |
| 首页显示姓名 | ✅ | student/home.vue 第6行 |
| 个人中心显示 | ✅ | student/profile.vue 第9行 |
| 头像显示 | ✅ | 登录和编辑页面都支持 |

---

## 五、下次开发任务

### 优先级高
1. ✅ 后端已完成 - 高中生 name/avatarUrl 字段
2. 🔴 修复 edit-profile.vue - 高中生姓名编辑
3. 🔴 新增高中生注册页面

### 优先级中
4. 更新 student.js API 注释
5. 实现数据统计看板
6. 实现导出/导入功能

---

## 六、技术栈

- **后端**：Spring Boot 3.2 + MyBatis-Plus + MySQL
- **前端**：Vue 3 + UniApp + Pinia
- **运行端口**：8090
- **数据库**：miniprogram (localhost:3306)

---

*审查人：Claude*  
*审查时间：2026-07-27 20:30*
