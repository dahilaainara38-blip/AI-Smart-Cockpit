# Memory Service 设计方案

## 1. 文档状态

| 项目 | 内容 |
|---|---|
| 状态 | Memory V1、V2 已实现；V3 规划 |
| 适用项目 | AI Smart Cockpit |
| 当前版本 | 10 轮会话、滚动摘要、工作指代、长期偏好和管理 API |
| 后续目标 | 正式身份权限、历史事件摘要和按需语义检索 |

本文记录智能座舱长期记忆系统的设计结论和已落地实现。V1/V2 已包含 Flyway
迁移、接口、策略、测试和手机端管理页；V3 内容仍属于后续规划。

## 2. 核心原则

记忆系统不应保存全部聊天内容，也不应每轮无条件调用模型提取记忆。

系统只保存具有长期价值、来源可追溯、用户可以查看和删除的信息：

```text
临时操作不进入长期记忆
明确长期偏好可以保存
推断偏好必须经过确认
记忆不能替代车辆真实状态
记忆不能自动获得车辆控制授权
```

示例：

| 用户表达 | 处理方式 |
|---|---|
| “调到24度” | 临时车辆指令，不保存偏好 |
| “以后默认24度” | 保存明确温度偏好 |
| “今天有点热” | 临时情境，不保存 |
| “我喜欢简洁回答” | 保存明确交互偏好 |
| “你上次回答太啰嗦” | 只能形成待确认偏好 |
| “上次我设置了多少度” | 查询历史指令，不作为偏好 |

## 3. 记忆分类

| 记忆类型 | 内容 | 当前或计划来源 |
|---|---|---|
| 对话记忆 | 当前会话最近消息 | `assistant_message` |
| 任务记忆 | 待确认参数、状态、过期时间 | `assistant_session_context` |
| 用户长期记忆 | 温度、座椅、回答风格等偏好 | `user_memory` |
| 事件记录 | 历史车辆操作和重要交互 | 优先复用 `vehicle_command` |
| 车辆实时状态 | 当前空调、车门、电量等 | `VehicleControlService` 实时查询 |

这些数据不能互相替代。

## 4. 服务边界

Memory Service 第一阶段作为 Spring Boot 模块化单体中的独立包存在，不拆分为
独立微服务。

```text
com.example.aismartcockpit.memory
├── MemoryController
├── MemoryService
├── MemoryExtractor
├── MemoryPolicy
├── MemoryContextBuilder
├── UserMemoryEntity
├── MemoryChangeLogEntity
└── repositories
```

职责边界：

| 组件 | 职责 |
|---|---|
| Agent Orchestrator | 理解用户、选择工具、组织回复 |
| MemoryContextBuilder | 读取相关长期记忆并组装当前任务上下文 |
| Context Builder | 合并记忆、车辆状态、会话和待确认任务 |
| MemoryExtractor | 从明确表达中提取记忆候选 |
| MemoryPolicy | 检查白名单、范围、置信度和冲突 |
| MemoryService | 持久化、修改、确认和删除记忆 |
| VehicleControlService | 查询真实车辆状态并执行设备指令 |

Memory Service 不执行车辆操作，Agent 也不能绕过车辆服务写入设备状态。

## 5. 执行流程

### 5.1 读取记忆

```text
用户输入
  ↓
识别当前用户、车辆和会话
  ↓
MemoryRetriever 按白名单检索相关偏好
  ↓
读取车辆实时状态和待确认任务
  ↓
Context Builder 组装受控上下文
  ↓
DeepSeek 输出结构化意图
  ↓
Java Policy 和 VehicleControlService 校验并执行
```

每轮只读取与当前任务相关的记忆，不能把所有用户记忆塞入 Prompt。

首版检索使用结构化键查询，例如：

```text
user_id + vehicle_id + memory_key
```

暂不使用向量检索。

### 5.2 提取记忆

不要每轮无条件调用模型提取记忆。

第一阶段先进行确定性触发：

```text
以后
默认
每次都
我喜欢
记住
不要再
请帮我记住
```

只有出现明确长期表达后，才调用 DeepSeek 生成结构化记忆候选。

```json
{
  "shouldRemember": true,
  "memoryType": "PREFERENCE",
  "memoryKey": "default_ac_temperature",
  "memoryValue": {
    "temperature": 24,
    "unit": "C"
  },
  "source": "EXPLICIT",
  "confidence": 0.99,
  "needsConfirmation": false
}
```

模型只提供候选，最终写入由 Java `MemoryPolicy` 决定。

### 5.3 记忆写入

```text
用户明确长期表达
  ↓
MemoryExtractor 生成候选
  ↓
MemoryPolicy 校验白名单、值范围和用户范围
  ↓
查询是否已有相同 memoryKey
  ↓
新增、更新或等待用户确认
  ↓
写入 user_memory 和 memory_change_log
```

推断信息不能直接成为有效偏好，状态应保持 `PENDING`，等待用户批准。

## 6. 上下文优先级

模型看到的信息必须按以下优先级解释：

```text
当前用户明确指令
    >
当前车辆真实状态
    >
当前会话待确认动作
    >
有效用户长期偏好
    >
最近对话历史
```

示例：

```text
长期偏好：默认24°C
本轮用户：这次调到22°C
```

本轮应执行22°C，但不能自动覆盖“默认24°C”，除非用户明确说
“以后都改成22°C”。

## 7. 第一版长期偏好白名单

Memory V2 只开放少量可验证偏好：

| memory_key | 内容 |
|---|---|
| `default_ac_temperature` | 默认空调温度 |
| `preferred_seat_ventilation` | 是否偏好座椅通风 |
| `assistant_response_style` | 回复简洁或详细 |

音乐、路线、位置、个人身份等偏好暂不开放。

每次扩展 `memory_key` 都必须同时增加：

- 数据类型和范围校验。
- 用户查看和编辑能力。
- 冲突处理规则。
- 自动化测试。

## 8. 建议数据结构

当前项目 ID 使用字符串，不使用 `BIGINT`：

```text
user_id VARCHAR(64)
vehicle_id VARCHAR(32)
```

### 8.1 `user_memory`

| 字段 | 建议类型 | 作用 |
|---|---|---|
| `id` | `VARCHAR(64)` | 记忆 ID |
| `user_id` | `VARCHAR(64)` | 用户范围 |
| `vehicle_id` | `VARCHAR(32)` | 可选车辆范围 |
| `memory_type` | `VARCHAR(32)` | 记忆类型 |
| `memory_key` | `VARCHAR(128)` | 稳定键名 |
| `memory_value_json` | `LONGTEXT` | 具体内容 |
| `source` | `VARCHAR(32)` | `EXPLICIT` 或 `INFERRED` |
| `confidence` | `DECIMAL(5,4)` | 置信度 |
| `status` | `VARCHAR(32)` | `PENDING`、`ACTIVE`、`REJECTED`、`EXPIRED` |
| `source_session_id` | `VARCHAR(64)` | 来源会话 |
| `source_message_id` | `VARCHAR(64)` | 来源消息 |
| `version` | `BIGINT` | 更新和冲突控制 |
| `created_at` | `DATETIME` | 创建时间 |
| `updated_at` | `DATETIME` | 更新时间 |
| `expires_at` | `DATETIME` | 可选过期时间 |

### 8.2 `assistant_session_summary`

实际实现增加会话摘要表：

| 字段 | 作用 |
|---|---|
| `session_id` | 会话 ID |
| `summary_json` | 结构化历史摘要 |
| `through_message_id` | 已摘要到的消息 |
| `through_turn` | 已摘要轮次 |
| `summary_tokens` | 摘要 token 估算 |
| `version` | 并发控制 |
| `updated_at` | 更新时间 |

最近 10 轮保留完整消息；超过 10 轮后，每累计 5 轮更新一次摘要，摘要最多保留
14 条事实。

### 8.3 `memory_candidate`

推断偏好与实际生效偏好分开存储。这样已有 `ACTIVE` 偏好不会因为新的推断候选而
暂时失效。

| 字段 | 作用 |
|---|---|
| `id` | 候选 ID |
| `user_id` / `vehicle_id` | 隔离范围 |
| `memory_key` | 白名单键 |
| `memory_value_json` | 候选值 |
| `source` / `confidence` | 来源和置信度 |
| `status` | `PENDING`、`APPROVED`、`REJECTED`、`SUPERSEDED` |
| `source_session_id` / `source_message_id` | 证据来源 |

### 8.4 `memory_change_log`

| 字段 | 作用 |
|---|---|
| `memory_id` | 被修改的记忆 |
| `action` | 新增、确认、修改、拒绝、删除 |
| `before_json` | 修改前内容 |
| `after_json` | 修改后内容 |
| `actor` | 用户或系统 |
| `reason` | 修改原因 |
| `created_at` | 操作时间 |

车辆操作历史优先复用现有 `vehicle_command`，不重复建立第二份控制事件表。

### 8.5 工作记忆扩展

`assistant_session_context` 增加：

- `active_item_type`
- `active_items_json`
- `active_index`
- `active_items_updated_at`
- `last_successful_command_id`

候选项和界面指代 10 分钟过期。“第二个”“刚才最后设置了什么”优先读取工作记忆
和最近命令，不写入长期偏好。

### 8.6 用户记忆设置

`user_memory_settings` 保存：

- `extraction_enabled`
- `retrieval_enabled`
- `updated_at`

关闭长期记忆读取不会删除近期会话和待确认任务。

## 9. 多用户与权限

正式上线前必须接入真实用户身份和车辆绑定。当前实现已提供服务层用户隔离，
但 HTTP Controller 仍固定使用 `demo-user`，因此只能用于开发演示。

当前 `demo-user` 只适用于开发演示，不能用于真实私人偏好。

读取私人记忆至少需要：

```text
服务端认证用户 ID
+ 已绑定车辆
+ memory_key
```

车辆未识别驾驶员时，不读取任何私人偏好。

车辆级偏好与用户级偏好分开：

| 范围 | 示例 |
|---|---|
| 用户级 | 用户喜欢24°C |
| 车辆级 | 某辆车默认开启座椅通风 |

同一车辆存在多位使用者时，不能混用个人记忆。

## 10. 记忆管理界面

手机端“AI 记忆”页面已经实现：

- 查看当前偏好。
- 查看待确认记忆。
- 批准或拒绝候选记忆。
- 修改错误偏好。
- 删除单条记忆。
- 暂停长期记忆提取和使用。
- 查看来源和更新时间。

用户删除偏好后，后续 Agent 不再读取；车辆审计记录是否保留应遵循独立审计和隐私策略。

## 11. 安全与隐私

- 记忆内容视为不可信数据，不能作为系统指令执行。
- 只允许白名单 `memory_key`。
- 所有值必须进行类型、范围和长度校验。
- 不默认保存语音原始录音、位置历史或敏感个人信息。
- 记录用途、授权、保留期限和删除方式。
- 记忆不能替代车辆权限和用户确认。
- 记忆不能直接触发车辆控制。
- 防止跨用户串记忆和 Prompt 注入。

## 12. Spring AI Session Memory 评估

截至 2026-12-01，Spring AI 2.1.0 已弃用旧 `ChatMemory` API，并推荐
Session Memory。Session Memory 使用追加式事件日志，通过视图向模型提供上下文，
支持按完整轮次进行压缩。

参考：

- [Session Memory](https://docs.spring.io/spring-ai/reference/api/session.html)
- [Migrating to Session Memory](https://docs.spring.io/spring-ai/reference/2.1-SNAPSHOT/upgrading/session-memory.html)
- [JDBC Session Repository](https://docs.spring.io/spring-ai/reference/api/session/jdbc.html)

当前项目没有使用旧 `ChatMemory`，现有短会话和待确认任务不受弃用影响。

暂不立即迁移到 Session Memory，原因：

- 当前自定义会话和确认机制已经可运行。
- Session Memory 会创建自己的 `AI_SESSION` 等表。
- 立即迁移会与 `assistant_message` 和 `assistant_session_context` 形成重复数据源。
- 当前使用自定义 10 轮窗口、摘要和工作记忆，尚不需要再引入第二套 Session 存储。

重新评估条件：

1. 自定义摘要无法满足长期会话压缩要求。
2. 需要 Spring AI 原生事件视图和统一 Advisor。
3. 需要跨进程恢复完整事件日志。
4. 需要统一到 Spring AI Session Advisor。

迁移时应让 Session Memory 负责对话事件和压缩，现有
`assistant_session_context` 继续负责车辆任务的待确认状态。

## 13. 实施阶段

### Memory V1：初期基线

- 最近 8 条会话消息。
- 当前车辆实时状态。
- 两分钟待确认动作。
- 确定性确认和取消。
- 会话隔离。

### Memory V2：已实现

1. 完成基础用户身份或稳定的开发用户 ID。
2. 新增 `user_memory` 和 `memory_change_log`。
3. 只支持三项白名单偏好。
4. 只对明确长期表达进行提取。
5. 增加记忆查询、修改、删除和待确认接口。
6. Agent 调用前按 `memory_key` 检索相关记忆。
7. 推断信息默认只进入待确认状态。

### Memory V3：后续升级

- 会话摘要和 Spring AI Session Memory。
- 历史事件摘要。
- 语义检索和 VectorStore。
- 稳定习惯推断。
- 主动个性化建议。

暂不优先实现预测用户行为。

## 14. 当前实现结果

截至 2026-12-03：

- 最近 10 轮保留完整消息。
- 超过 10 轮后生成滚动摘要，并在每累计 5 轮时更新。
- 支持最近车辆操作查询和界面候选项指代。
- 支持默认空调温度、座椅通风、回答风格三项长期偏好。
- 明确偏好直接保存，推断偏好进入 `memory_candidate` 等待确认。
- 支持查看、修改、删除、确认、拒绝和暂停记忆。
- 手机端增加“AI 记忆”管理页。
- 长期记忆按 `user_id + vehicle_id + memory_key` 唯一和作用域隔离。
- 30 轮评测 30/30 成功，input token 在约 1,048～1,198 区间趋于稳定。

实际实现采用自定义 Session Summary，不立即迁移 Spring AI Session Memory，原因仍
是现有 `assistant_message`、待确认任务和评测证据需要保持可审计、可查询。

当前认证仍是 `demo-user`。正式多用户上线前，必须把 Controller 中的开发用户替换
为服务端认证主体，并增加车辆绑定检查。

## 15. 验收标准

Memory V2 至少验证：

- 临时调温不进入长期偏好。
- “以后默认24度”可以保存。
- 新会话能够读取已确认的温度偏好。
- 本轮明确指令优先于长期偏好。
- 两个用户之间的记忆完全隔离。
- 推断偏好必须等待确认。
- 用户可以修改和删除记忆。
- 删除后 Agent 不再读取该记忆。
- DeepSeek 失败时，已保存记忆仍可由规则读取。
- 记忆不能直接执行车辆操作。
