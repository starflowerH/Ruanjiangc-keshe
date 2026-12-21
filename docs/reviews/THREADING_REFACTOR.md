# 后端线程并发处理改造文档

> **改造日期**: 2026-07-27  
> **改造范围**: Spring Boot 3.2 + Java 17 后端  
> **改造目标**: 引入线程池并发处理，提升系统吞吐量

---

## 一、改造背景

原后端所有 Service 方法均为同步阻塞执行，无 `@Async`、`CompletableFuture`、自定义线程池。在面向 20 万用户的场景下，以下操作存在明显瓶颈：

- **组队 (`buildTeams`)**：逐个 (高中, 大学) 组合串行处理
- **通知发送**：同步写入数据库，阻塞 HTTP 响应
- **组队状态查询**：按高中逐个串行查询未组队人员
- **微信 API 调用**：`access_token` 每次重新获取，无缓存

## 二、改动文件清单

| 操作 | 文件路径 | 说明 |
|---|---|---|
| **新增** | `config/AsyncConfig.java` | 线程池 + `@EnableAsync` 配置 |
| **修改** | `service/NotificationService.java` | 通知写入异步化（`@Async`） |
| **修改** | `service/VolunteerService.java` | `buildTeams()` 并行处理 + 批量查询优化 |
| **修改** | `service/TeamService.java` | `getTeamStatusByUniversity()` 并行查询 |
| **修改** | `service/AuthService.java` | access_token 线程安全缓存 |

---

## 三、详细改动说明

### 3.1 新增 `config/AsyncConfig.java` — 线程池配置

**改动类型**: 新增文件

```java
@Configuration
@EnableAsync
public class AsyncConfig implements AsyncConfigurer {

    @Bean("taskExecutor")
    public ThreadPoolTaskExecutor taskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(10);        // 核心线程数
        executor.setMaxPoolSize(50);         // 最大线程数
        executor.setQueueCapacity(200);      // 缓冲队列
        executor.setKeepAliveSeconds(60);    // 空闲线程回收
        executor.setThreadNamePrefix("async-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }
}
```

**设计考量**:
- **核心10线程**: 常驻线程，覆盖日常异步通知、并行查询需求
- **最大50线程**: 峰值时（如批量组队）临时扩容
- **队列200**: 缓冲突发流量
- **CallerRunsPolicy**: 队列满时由调用线程执行，**保证任务不丢失**
- **优雅关闭**: 等待进行中的任务完成（最多30秒）

---

### 3.2 修改 `service/NotificationService.java` — 通知异步化

**改动类型**: 方法级 `@Async` 注解

对外公开的 4 个快捷通知方法加上 `@Async`：

```java
@Async
public void createReplyNotification(...)        // 回复通知

@Async
public void createSystemNotification(...)       // 系统通知

@Async
public void createCommentNotification(...)      // 评论通知

@Async
public void createReplyCommentNotification(...) // 评论回复通知
```

**为什么只加这4个方法？**
- 外部调用者（`QAService.answer()`、`ForumCommentService`）调用的是这4个方法
- `@Async` 通过 Spring AOP 代理生效，外部调用 → 代理 → 线程池执行
- 内部 `createNotification()` 保持同步，在异步线程内执行

**效果**: 回答问题、发表评论等操作的 HTTP 响应不再被通知写入阻塞。

---

### 3.3 修改 `service/VolunteerService.java` — 并行组队 + 批量查询

#### 改动 A: `buildTeams()` 并行化

**原逻辑**（串行）:
```java
for (PromoTeam combo : ungrouped) {
    // 逐个处理每个 (高中, 大学) 组合...
    promoTeamMapper.insert(team);
}
```

**新逻辑**（并行）:
```java
List<CompletableFuture<Integer>> futures = ungrouped.stream()
    .map(combo -> CompletableFuture.supplyAsync(
            () -> buildSingleTeam(combo), taskExecutor))
    .toList();

int teamCount = futures.stream()
    .mapToInt(f -> f.get(60, TimeUnit.SECONDS))
    .sum();
```

**关键设计**:
- 每个 (高中, 大学) 组合的组队操作在线程池中**并行执行**
- 提取 `buildSingleTeam()` 为独立方法，带 `@Transactional` 保证每个组合独立事务
- 超时时间 60 秒/任务，异常不影响其他任务
- `DuplicateKeyException` 由唯一约束 `uk_team` 保证幂等，并发场景下安全

#### 改动 B: `getCaptainContacts()` 批量查询优化

**原逻辑**（N+1 查询）:
```java
for (PromoTeam team : allTeams) {
    University uni = universityMapper.selectById(captain.getUniversityId());  // 逐个查
    HighSchool hs = highSchoolMapper.selectById(team.getHighSchoolId());      // 逐个查
}
```

**新逻辑**（批量查询）:
```java
// 一次性查询所有大学名称
List<Integer> universityIds = captains.stream()
    .map(Volunteer::getUniversityId).distinct().toList();
Map<Integer, String> universityNameMap = universityMapper.selectBatchIds(universityIds)
    .stream().collect(Collectors.toMap(University::getId, University::getName));

// 一次性查询所有高中名称
List<Integer> highSchoolIds = allTeams.stream()
    .map(PromoTeam::getHighSchoolId).distinct().toList();
Map<Integer, String> highSchoolNameMap = highSchoolMapper.selectBatchIds(highSchoolIds)
    .stream().collect(Collectors.toMap(HighSchool::getId, HighSchool::getName));
```

**效果**: 100 个队长从 200 次 DB 查询降到 2 次。

#### 改动 C: `getMyTeamMembers()` 同样优化为批量查询

同上模式，大学名称由逐个查询改为一次性批量查询。

---

### 3.4 修改 `service/TeamService.java` — 并行查询组队状态

**改动类型**: `getTeamStatusByUniversity()` 并行化

**原逻辑**（串行）:
```java
for (Integer hsId : hsIdSet) {
    // 逐个高中查询队伍、人数、未组队人员...
}
```

**新逻辑**（并行）:
```java
List<CompletableFuture<Map<String, Object>>> futures = new ArrayList<>();
for (Integer hsId : hsIdSet) {
    futures.add(CompletableFuture.supplyAsync(
            () -> buildHighSchoolGroup(universityId, hsId, teams),
            taskExecutor));
}

// 等待所有并行任务完成
for (CompletableFuture<Map<String, Object>> future : futures) {
    result.add(future.get(30, TimeUnit.SECONDS));
}
```

**关键设计**:
- 提取 `buildHighSchoolGroup()` 为独立方法
- 每个高中的查询（队伍列表、未组队人员）在线程池中并行执行
- 超时 30 秒/高中（包含 DB 查询 + 数据组装）
- 异常不中断其他高中的查询

---

### 3.5 修改 `service/AuthService.java` — access_token 缓存

**改动类型**: 替换 `getAccessToken()` 实现

**原逻辑**（每次请求微信 API）:
```java
private String getAccessToken() {
    // 每次都调微信 /cgi-bin/token 接口
    HttpResponse response = HttpRequest.get(url).execute();
    return result.getStr("access_token");
}
```

**新逻辑**（线程安全缓存）:
```java
// 缓存字段
private volatile String cachedAccessToken;
private volatile long tokenExpireTime = 0;
private final Object tokenLock = new Object();

private String getAccessToken() {
    // 第一次检查（无锁，快速路径）
    if (cachedAccessToken != null && System.currentTimeMillis() < tokenExpireTime) {
        return cachedAccessToken;
    }

    // 缓存失效，加锁重新获取
    synchronized (tokenLock) {
        // 第二次检查（防止重复请求）
        if (cachedAccessToken != null && System.currentTimeMillis() < tokenExpireTime) {
            return cachedAccessToken;
        }
        // 请求微信 API
        // ...
        cachedAccessToken = result.getStr("access_token");
        tokenExpireTime = System.currentTimeMillis() + (7200 - 300) * 1000L; // 提前5分钟刷新
        return cachedAccessToken;
    }
}
```

**设计考量**:
- `volatile` 保证多线程可见性
- `synchronized` 双重检查锁，保证只请求一次微信 API
- 提前 5 分钟刷新，避免临界时段调用失败
- 并发登录时多个线程共享同一缓存，大幅减少微信 API 调用次数

---

## 四、线程安全保证

| 关注点 | 保证方式 |
|---|---|
| **数据库事务** | `buildSingleTeam()` 独立 `@Transactional`，每个并行任务独立事务 |
| **MyBatis-Plus Mapper** | Spring 管理的无状态 Bean，天然线程安全 |
| **access_token 缓存** | `volatile` + `synchronized` 双重检查锁 |
| **`Math.random()`** | JDK 内部使用 `ThreadLocalRandom`，并发安全 |
| **组队幂等** | 数据库 `uk_team` 唯一约束，并发插入同一组合时后者抛 `DuplicateKeyException` 被捕获 |

---

## 五、线程池参数调优建议

| 场景 | 建议调整 |
|---|---|
| 日活较低（< 1000） | `corePoolSize=5`, `maxPoolSize=20` |
| 日活中等（1000~10000） | 保持当前配置 `corePoolSize=10`, `maxPoolSize=50` |
| 日活较高（> 10000） | `corePoolSize=20`, `maxPoolSize=100`, `queueCapacity=500` |

可通过 `application.yml` 外部化配置：
```yaml
async:
  thread-pool:
    core-size: 10
    max-size: 50
    queue-capacity: 200
```

---

## 六、验证方法

1. **编译**: `mvn -f backend/pom.xml compile`
2. **启动**: `mvn -f backend/pom.xml spring-boot:run`
3. **观察日志**: 调用组队 API 后，日志中出现 `async-` 前缀的线程名即确认并发执行
4. **通知验证**: 回答问题后观察 `createReplyNotification` 日志是否在独立线程中打印

---

## 七、注意事项

- `@Async` 方法不能在同一类内部调用（会绕过代理），如需内部异步需注入自身或使用 `AopContext.currentProxy()`
- `buildSingleTeam()` 使用 `@Transactional`，确保 Spring 代理能拦截到（不能是 private 方法）
- 生产环境建议将线程池参数外部化到 `application.yml` 或配置中心
- access_token 缓存不持久化，应用重启后自动重新获取
