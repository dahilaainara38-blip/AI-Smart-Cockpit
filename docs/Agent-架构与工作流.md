# Agent 架构与工作流设计

## 1. 文档状态

| 项目 | 内容 |
|---|---|
| 状态 | 规则快路径、动态只读工具、写工具确认和 S1 跨域 Workflow 均已实现 |
| 当前模式 | 规则快路径 + 单 Agent + Mock 域服务 + Java Workflow |
| 后续方向 | 正式权限体系、更多业务域和可选多 Agent 评估 |

## 2. 核心决策

项目采用单 Agent，不使用多 Agent。

```text
模型负责理解、选择动作和组织回复
Java Workflow 负责权限、顺序、上限和异常处理
VehicleControlService 负责车辆状态与设备执行
```

Agent 可以提出行动计划，但不能决定用户身份、车辆权限和最终执行结果。

## 3. 请求路由

```text
用户输入
  ↓
Request Router
  ├── 触屏按钮 → Direct Vehicle Control，不调用模型
  ├── 明确高频车控 → RULE_FAST
  ├── 上下文建议/追问 → DeepSeek Conversation
  └── 自然语言 → Single Agent
                       ↓
                AgentDecision / TaskPlan
                       ↓
                    Java Workflow
                       ↓
                  Vehicle Tools
                       ↓
              VehicleControlService
```

## 4. 三类任务

| 请求 | 执行模式 |
|---|---|
| 把空调调到24度 | `RULE_FAST` 单工具结构化动作 |
| 我有点热 | 模型提出动作，等待用户确认 |
| 根据这个天气，你有什么建议 | DeepSeek 对话回答，不执行车辆动作 |
| 调到24度并打开座椅通风 | 有序动作计划 + Java Workflow |
| 看看天气，下雨就开除湿 | Mock 域查询 + Java 条件分支 + 车辆动作 |

## 5. 工具规则

首批工具：

```text
set_climate_power
set_climate_temperature
set_seat_ventilation
set_window_position
set_ambient_light
set_door_lock
set_climate_mode
set_climate_fan_level
set_air_care_mode
set_volume
set_media_playback
```

只读 Mock 域包括：

```text
get_weather
search_music
find_restaurants
```

天气、音乐和餐厅使用确定性 Mock 数据。只读域调用会进入评测工具顺序，但不会
创建车辆命令；音量、媒体播放和空调模式会进入统一车辆审计链路。

工具的职责只有参数转换和调用 `VehicleControlService`。工具不能直接修改数据库，
不能生成 SQL，不能接受模型传入的用户身份或车辆权限。

每个工具必须：

- 在白名单中注册。
- 校验必填参数和值范围。
- 使用服务端确认的 `vehicleId`。
- 形成独立 `commandId`。
- 返回设备实际执行结果。

## 6. 工作流约束

- 单轮最多执行 5 个动作。
- 动作按模型给出的顺序串行执行。
- 正式执行前先校验所有动作参数。
- 每个动作生成独立 `commandId`。
- 单个动作失败不回滚已经成功的动作。
- 最终回复明确区分全部成功、部分成功和失败。
- 模型不能自行声称设备执行成功。
- 不明确或敏感操作先询问用户。
- 超过步数、超时或参数非法时停止执行。

S1 条件流程：

```text
用户输入
  → CrossDomainOrchestrator
  → MockWeatherService
  → Java 判断 rainExpected
  → 选择条件分支
  → AssistantService 校验动作
  → VehicleToolRegistry 串行执行
  → AssistantTurnResponse.cards
  → WebSocket 状态同步
```

模型不决定天气条件是否成立。天气结果和条件比较全部在 Java 内完成，模型也不能
直接声称设备操作成功。

## 7. 工具确认

当前 V1 使用数据库中的 `AWAITING_CONFIRMATION` 作为权威确认状态：

- 两分钟过期。
- “可以/不用”确定性识别。
- 数据库行锁防止重复确认。

Spring AI 写工具确认已经接入；框架负责暂停工具循环，MySQL 保存待确认动作和
审计证据，不依赖框架内存中的临时状态。

## 8. Spring AI Tool Calling 边界

Spring AI 2.1 的 `ToolCallingAdvisor` 会递归执行模型请求的工具，直到没有新的
工具调用；`requiresConfirmation` 可以在任何工具执行前暂停整个回复。

参考：

- [Tool Calling](https://docs.spring.io/spring-ai/reference/api/tools.html)
- [ToolCallingAdvisor](https://docs.spring.io/spring-ai/reference/2.1-SNAPSHOT/tools/tool-calling-advisor.html)
- [Tool Call Confirmation](https://docs.spring.io/spring-ai/reference/api/tools/tool-call-confirmation.html)

当前实现同时保留两条模型链路：

- 普通明确指令走结构化动作或 `RULE_FAST`。
- 需要动态检查时，模型可以调用只读工具；写工具会暂停并等待用户确认。

这样既能动态读取真实车辆状态，也保留数据库中的单一权威确认状态。

当前已实现：

- 最多 5 个有序动作。
- 11 个白名单车辆工具，覆盖空调、风速、空气护理、座椅、车窗、灯光、门锁、
  音量和媒体。
- 所有动作执行前统一参数校验。
- 每个动作独立 `commandId`。
- 前端显示 `WORKFLOW / N COMMANDS`。
- 车门解锁强制进入 `PROPOSAL` 并等待用户确认。
- 旧单工具解释路径保持兼容。

Agent V2 第一阶段：

- `AgentRequestRouter` 将广泛检查类请求分给动态 Agent。
- 明确控制请求继续使用结构化 Workflow。
- Spring AI 只读工具读取真实车辆、空调、座椅、车窗和氛围灯状态。
- `ToolContext` 由服务端注入 `vehicleId`，模型无法传入用户或车辆身份。
- 单轮总工具调用上限为 3，单工具调用上限为 1。
- 动态 Agent 只能提出写操作计划，写操作仍由 Java Workflow 执行。
- 响应来源可区分 `DEEPSEEK_TOOL_CALL`、`DEEPSEEK_DYNAMIC` 和 `DEEPSEEK`。
- “建议、怎么办、根据刚才/这个……”等上下文追问优先进入
  `DEEPSEEK_CONVERSATION`，避免被普通天气查询规则提前截断。
- `ASSISTANT_PERSONA_PROMPT` 控制模型的角色和语气；安全边界提示由后端在角色
  提示词之后追加，不能被角色配置关闭。

Agent V2 第二阶段：

- 写工具通过 `@Tool` 注册，并设置 `requiresConfirmation=true`。
- 模型完成只读检查后可以直接请求写工具。
- Spring AI 在任一写操作执行前暂停整个回复。
- 暂停的 Tool Calls 转换为结构化动作计划。
- 动作计划写入 MySQL 的 `assistant_session_context`。
- 用户回复“可以”后由 Java Workflow 执行；回复“不用”直接取消。
- 不持久化框架内部的 ChatResponse，也不依赖内存暂停状态。
- 低风险明确指令继续走结构化 Workflow，不额外确认。
- 隐含调整和敏感操作必须确认。

如启用，需要显式收紧限制：

```properties
spring.ai.tools.limits.max-total-tool-calls=5
spring.ai.tools.limits.max-calls-per-tool-default=2
spring.ai.tools.limits.on-limit-exceeded=RETURN_ERROR_RESPONSE
```

## 9. 上下文

Agent 每轮最多查看：

- 当前用户明确指令。
- 当前车辆实时状态。
- 当前会话待确认动作。
- 最近 10 轮完整会话消息。
- 更早对话的有界滚动摘要。
- 最近车辆操作和当前界面候选项。
- 与当前任务相关的已确认偏好。

长期记忆不能覆盖本轮明确指令。

## 10. 可观测性

每个任务至少记录：

```text
taskId
actionIndex
toolName
parameters
commandId
status
failureReason
duration
```

前端按照动作顺序显示工具执行进度。

## 11. 当前阶段验收

- 一条自然语言指令可以触发多个白名单工具。
- 每个动作有独立 `commandId`。
- 参数在执行前统一校验。
- 任一动作失败不会伪造全部成功。
- UI 显示执行过的工具和最终真实车辆状态。
- 单轮动作数量不能超过上限。
- 用户身份和车辆权限不来自模型输出。

## 12. 长尾对话与异步影子核对

当明确车控、跨域工作流和动态检查都无法处理，且结构化意图返回
`UNSUPPORTED` 时，请求进入 `DEEPSEEK_CONVERSATION`，不再直接返回通用能力提示。
对话模型只回答、澄清或建议，不能执行车辆工具。

用户响应返回后，系统可以在独立线程中对本轮结果做影子核对：

```text
用户消息
  + 选中的解释器与意图
  + 动作和 commandId
  + 助手回复
  + 最近对话
        ↓ 异步
DeepSeek Shadow Critic
        ↓
MATCH / POSSIBLE_MISMATCH / UNSAFE / UNCERTAIN
        ↓
独立审计表
```

约束：

- Critic 不调用车辆写工具。
- Critic 不修改 `assistant_session_context`。
- Critic 不会自动撤销或重做操作。
- 高风险操作仍依赖执行前同步确认。
- `RULE_FAST` 默认跳过，保证 A3 的 LLM 调用次数为 0。

风险分级：

| 级别 | 典型动作 | 处理 |
|---|---|---|
| `LOW` | 普通对话、只读查询 | 可异步核对 |
| `MEDIUM` | 温度、灯光、座椅通风等车控 | 执行后核对，保留审计 |
| `HIGH` | 车门锁、车窗等动作 | 执行前确认优先，异步结果只做审计 |

可逆操作提示和用户主动撤销属于下一交互层。异步结果不得静默生成反向命令。

## 13. 有序回合管道与事务边界

当前 Assistant 使用两条互补的控制方式：

1. **有序处理器决定“这一轮由谁理解”**：确认、记忆、对话、跨域、高频车控和
   Agent 兜底分别实现 `TurnHandler`，按 `@Order(10..60)` 依次短路。
2. **统一执行器决定“动作怎样提交”**：所有处理器只返回 `TurnPlan`，由
   `AssistantService` 完成动作校验、车辆执行、响应组装和结果持久化。

```text
AssistantTurnPersistenceService.prepareTurn
  ↓ 短事务
TurnHandler Chain
  ↓ 无外层事务
TurnPlan
  ↓
resolve / validate / execute
  ↓ REQUIRES_NEW per command
AssistantTurnPersistenceService.commitTurn
  ↓ 短事务
异步影子审计
```

这避免 LLM、跨域查询或 `REQUIRES_NEW` 车控持有外层数据库连接。会话锁只保证
单实例内同一 session 的顺序；多实例部署仍需要数据库锁、队列分区或其他分布式
串行化机制，不能把当前内存锁当成全局一致性保证。

车控动作的统一上下文来自 `VehicleCommandCatalog`。模型 Prompt、动态确认工具和
Java 执行器读取同一份规格，避免工具白名单、参数校验、设备状态迁移和回复文案
出现四套不一致定义。

全局模块边界与后续演进见
[全局解耦方案.md](全局解耦方案.md)。
