# AI 智能座舱

基于 AI Agent 的智能座舱语音助手与远程车辆交互系统，用于大众创新大赛项目开发与演示。项目以座舱语音交互为核心，由 Java 后端统一管理车辆权限、设备指令和真实执行结果，通过软件虚拟汽车完成首版测试。

## V1.0 目标

V1.0 要打通一条可复现的三端业务闭环：

```text
座舱语音或文字 / 手机远程操作
              ↓
        Java 统一控制服务
              ↓
     AI Agent 或手动控制入口
              ↓
         虚拟汽车实际执行
              ↓
   REST 状态快照 + WebSocket 事件
              ↓
       手机端与座舱端同步显示
```

首个里程碑是：在座舱界面输入“把空调调到24度”，系统完成指令校验、工具调用、虚拟空调执行、状态更新、界面显示、助手回复和 `commandId` 审计。

## 当前进度

已完成后端第一条纵向链路：

- Spring Boot 4.2.0 + Java 21 基础工程。
- MySQL 8.4 和 Flyway 数据库迁移。
- 虚拟汽车 `CAR-001`，初始空调温度为 26°C。
- 车辆状态查询、空调温度控制和指令结果查询接口。
- `commandId`、指令状态、实际执行结果和幂等键持久化。
- 温度参数校验、状态版本递增和统一异常响应。
- 后端自动化测试，以及真实 MySQL 下的 `26°C → 24°C` 验收。
- Vue 3 座舱基础界面、车辆状态展示和空调温度手动控制。
- 座舱文字输入、受控意图解释、白名单温度工具调用和会话消息持久化。
- 两分钟有效的多轮待确认动作、确定性确认/取消和会话隔离。
- DeepSeek 单句多动作计划与 Java Workflow，支持空调温度和座椅通风独立指令。
- DeepSeek 上下文建议优先：天气建议和追问先交给模型，再进入确定性域路由。
- 系统提示词支持配置座舱助手角色与语气，安全约束由后端固定追加。
- 长尾对话兜底和异步影子核对：普通问候、模糊需求进入对话模型；非快路径请求
  在响应后由独立 Critic 写入语义匹配审计，不修改车辆或会话状态。
- CABIN 手动控制与 Agent 工具覆盖车窗、氛围灯和车门锁。
- 第一阶段动态 Agent：Request Router + Spring AI 只读 Tool Calling + Java 写操作审核。
- 第二阶段写工具确认：Spring AI 暂停写 Tool Call，数据库保存动作计划，用户许可后由 Java Workflow 执行。
- WebSocket 多端实时状态同步：事务提交后广播、断线重连、事件去重和版本防回退。
- 手机移动端首版：车辆首页、空调/座椅/车窗/氛围灯/门锁远程控制和移动版 AI 助手。
- 语音交互首版：16k WAV 浏览器录音、ASR/TTS Provider、语音转写复核，以及所有助手回复自动播报。
- 阿里云智能语音交互：AccessKey 获取并缓存 Token、短语音识别和语音合成。
- 实时语音控制：浏览器 PCM 流、阿里云实时 ASR、中间结果、VAD 自动断句和语音打断播报。
- 评测适配层：统一评测入口、真实 token/messages、有序工具调用、故障注入和 CSV/SVG 证据导出。
- 跨域 Mock 能力：天气、音乐、音量和附近餐厅，支持 Java 条件分支和同页结果卡片。
- 多轮与长期记忆：最近 10 轮完整会话、滚动摘要、最近操作、界面指代、长期偏好和手机端记忆管理。
- 扩展车控：风速 0～5 档、按当前歌手切换 Mock 音乐，以及确认后开启空气加湿。
- A3 高频快路径：明确车控使用 `RULE_FAST`，保留审计、状态同步和操作记忆。
- A5 界面指代：支持序号、价格、评分和距离引用。
- L2 评测入口：`make eval-a1`、`make eval-a2`、`make eval-a3`。
- Agent 回合管道：确认、记忆、对话、跨域、高频车控和 Agent 兜底拆为有序处理器，
  LLM 与车辆执行不再被长事务包裹。
- 车控命令规格中心：11 类命令统一管理严格参数校验、字段级错误码、状态迁移、
  Prompt 工具清单、确认工具和回执文案。
- 桌面端和手机端助手共用 `useAssistantSession`，统一发送防重入、语音播报和
  多步车控最终状态同步。
- 后端 91 项自动化测试通过，前端类型检查和生产构建通过。

尚未开始：

- 唤醒词、回声消除和音频降噪。
- 用户登录、车辆绑定和正式权限体系。
- 手机端操作历史和正式 PWA 安装流程。
- A4 从 3 个业务域扩展到 10 个业务域的成本实验。

## 技术栈

| 层次 | 当前或计划技术 |
|---|---|
| 后端 | Java 21、Spring Boot、Spring Web、Spring Data JPA |
| 数据 | MySQL 8.4、Flyway |
| AI | Spring AI、云端大模型、白名单 Tool Calling |
| 前端 | Vue 3、TypeScript、Vite、Pinia、Vue Router、Axios |
| 通信 | REST + WebSocket；MQTT 暂不引入 |
| 语音 | MediaRecorder、云端 ASR、云端 TTS |
| 工程 | Maven、Docker Compose、Git |

## 项目结构

```text
AI-Smart-Cockpit/
├── docs/                 API、架构、赛题、测试与报告文档
├── eval/                 评测用例和 runner
├── frontend/             Vue 3 + TypeScript 座舱与手机前端
├── output/               技术报告 PDF 和校验值
├── scripts/              doctor、启停和提交打包脚本
├── src/main/java/        后端业务代码
├── src/main/resources/
│   ├── db/migration/     Flyway 数据库迁移
│   └── application.properties
├── src/test/             自动化测试
├── compose.yml           MySQL 本地开发环境
├── .env.example          环境变量模板
├── Makefile              一键启动、测试、评测和打包入口
├── design.md             锁定的前端设计系统
├── README.md             项目入口说明
├── versions.md           模块来源、变更和人工审核记录
├── 技术细节.md           架构、链路与关键实现
└── 问题与决策记录.md     问题、方案、解决过程与验证证据
```

后端按职责划分为：

- `vehicle`：车辆控制入口与统一业务服务。
- `device`：车辆状态模型、设备适配器和模拟汽车。
- `command`：指令生命周期、执行结果与审计记录。
- `common`：统一响应和异常处理。
- `system`：健康检查。

## 本地启动

准备 Java 21、Docker Desktop 和 Node.js 22 或更高版本。

| 系统 | 建议环境 |
|---|---|
| macOS | Docker Desktop、Java 21、Node.js 22+、系统自带 Make 和 Bash |
| Linux | Docker Engine + Compose、Java 21、Node.js 22+、Make、Bash |
| Windows | Docker Desktop + WSL2，在 WSL 终端中运行；另需 Java 21、Node.js 22+、Make |

提交包内已经带有一份可直接运行的本地演示 `.env`，其中不包含开发者的真实
模型或阿里云密钥。源码环境缺少 `.env` 时，`make up` 也会自动从
`.env.example` 创建。

先检查运行环境：

```bash
make doctor
```

一键启动全部开发服务：

```bash
make up
```

启动完成后访问：

```text
座舱端：http://127.0.0.1:5173/cockpit
手机端：http://127.0.0.1:5173/mobile
后端健康检查：http://127.0.0.1:8080/api/v1/health
```

停止开发服务：

```bash
make down
```

首次启动需要网络下载 Docker 镜像、Maven 依赖和 npm 依赖。也可以分别启动各服务：

启动 MySQL：

```bash
docker compose up -d mysql
docker compose ps
```

项目开发数据库使用宿主机端口 `3307`，避免与已有 MySQL 的 `3306` 端口冲突。

MySQL 数据保存在 Docker named volume 中。环境变量只在数据卷首次初始化时生效；
如果已经用某个密码创建过数据卷，再修改 `.env` 不会自动改掉数据库密码。遇到
`Access denied for user 'cockpit'` 时，应恢复原密码，或在备份后重建开发数据卷。

启动后端：

```bash
./mvnw spring-boot:run
```

另开一个终端启动前端：

```bash
cd frontend
npm install
npm run dev
```

浏览器访问：

```text
座舱端：http://localhost:5173/cockpit
手机端：http://localhost:5173/mobile
```

开发服务器会把 `/api` 和 `/ws` 请求代理到 `http://localhost:8080`。
前端生产构建使用 `cd frontend && npm run build`。

后端启动后执行评测：

```bash
make eval
```

评测结果写入 `artifacts/eval/`。故障注入评测可运行：

```bash
EVAL_CASES=eval/cases/failures.json make eval
```

30 轮上下文和 token 平台期评测：

```bash
make eval-memory-30
```

能力专项评测：

```bash
make eval-a1
make eval-a2
make eval-a3
```

- `eval-a1`：10 条短期记忆、界面指代和操作回忆。
- `eval-a2`：50 条工具选择与实际调用统计。
- `eval-a3`：高频车控快路径、LLM 0 次、延迟和后续记忆衔接。

制作比赛提交包：

```bash
make package
```

提交包写入 `dist/AI-Smart-Cockpit.zip`。包内包含安全的本地演示 `.env`，
但不会复制开发者的真实密钥、依赖目录、构建产物、测试证据和 Git 数据，
并检查不超过 200MB。

检查服务：

```bash
curl http://localhost:8080/api/v1/health
```

查询虚拟汽车状态：

```bash
curl http://localhost:8080/api/v1/vehicles/CAR-001/status
```

设置空调温度：

```bash
curl -X POST http://localhost:8080/api/v1/vehicles/CAR-001/commands \
  -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: demo-temperature-24' \
  -d '{
    "commandType": "SET_CLIMATE_TEMPERATURE",
    "parameters": {
      "temperature": 24
    }
  }'
```

## 核心接口

| 方法 | 路径 | 用途 |
|---|---|---|
| GET | `/api/v1/health` | 后端健康检查 |
| GET | `/api/v1/vehicles/{id}/status` | 查询车辆实际状态 |
| POST | `/api/v1/vehicles/{id}/commands` | 下发车辆控制指令 |
| GET | `/api/v1/commands/{id}` | 查询指令状态和执行结果 |
| GET | `/api/v1/assistant/audits` | 查看最近 50 条异步语义核对记录 |
| WS | `/ws/v1/vehicles/{id}` | 订阅车辆指令和状态变更事件 |

完整字段见 [API.md](docs/API.md)。

## 环境变量

真实 `.env` 不进入 Git。模型和语音服务密钥只能保存在本地或部署环境：

```text
LLM_PROVIDER
LLM_API_KEY
LLM_BASE_URL
LLM_MODEL
ASSISTANT_PERSONA_PROMPT
ASSISTANT_SHADOW_AUDIT_ENABLED
ASSISTANT_SHADOW_AUDIT_SAMPLE_RATE
ASSISTANT_SHADOW_AUDIT_SKIP_RULE_FAST

ASR_PROVIDER
ASR_API_KEY
TTS_PROVIDER
TTS_API_KEY
```

DeepSeek 默认配置：

```properties
LLM_PROVIDER=deepseek
LLM_BASE_URL=https://api.deepseek.com
LLM_MODEL=deepseek-flash
```

启用真实模型时：

1. 在本地 `.env` 填写 `LLM_API_KEY`。
2. 把 `.env` 中的 `SPRING_AI_CHAT_MODEL=none` 改为 `deepseek`。
3. 重启后端。

未配置密钥时，`SPRING_AI_CHAT_MODEL` 必须保持 `none`，系统继续使用规则解释器。

对话角色和语气通过 `ASSISTANT_PERSONA_PROMPT` 配置。默认角色为“小舱”，
语气沉稳、可靠、亲切，先给结论再给可执行建议：

```text
ASSISTANT_PERSONA_PROMPT=你是“小舱”，一位沉稳、可靠、亲切的智能座舱助手。说话自然简洁，先给结论，再给一到两条可执行建议；语气温和专业，不卖萌，不使用夸张营销表达。
```

该提示词用于 `DEEPSEEK_CONVERSATION` 建议回复。后端会在角色设定后固定追加安全
规则，要求模型不得执行车辆操作或声称已经执行。确定性车控结果、确认提示和错误
提示仍由 Java 模板生成。修改 `.env` 后重启后端即可生效。

异步影子核对配置：

```properties
ASSISTANT_SHADOW_AUDIT_ENABLED=true
ASSISTANT_SHADOW_AUDIT_SAMPLE_RATE=1.0
ASSISTANT_SHADOW_AUDIT_SKIP_RULE_FAST=true
```

影子核对在用户响应返回后独立执行，只记录 `MATCH`、
`POSSIBLE_MISMATCH`、`UNSAFE` 或 `UNCERTAIN` 结论，不调用车辆工具，也不修改
待确认动作。默认跳过 `RULE_FAST`，保证 A3 高频快路径仍满足 LLM 0 次。

阿里云 TTS 音色和语气：

```properties
ALIYUN_TTS_VOICE=siqi
ALIYUN_SAMPLE_RATE=24000
ALIYUN_TTS_VOLUME=55
ALIYUN_TTS_SPEECH_RATE=-80
ALIYUN_TTS_PITCH_RATE=-20
```

`siqi` 是较柔和的标准女声；`ruoxi` 为温和女声，`sicheng` 为男声。
`volume` 范围为 0～100，`speech_rate` 和 `pitch_rate` 范围为 -500～500。
可用音色取决于阿里云账号和 AppKey，修改后需要重启后端。

多轮示例：

```text
用户：我有点热
助手：要帮您把空调设置为23摄氏度吗？
用户：可以
助手：空调已设置为23摄氏度。
```

第一次输入只保存待确认动作，不创建车辆指令；“可以”或“不用”由后端确定性处理。

## IDEA 注意事项

项目 Maven Wrapper 使用 Maven 3.10.2。部分旧版 IntelliJ IDEA 在导入 Maven 3.10 时会报 `ArtifactHandlerManager` 的 Guice 错误。

旧版 IDEA 可把 Maven Home 设置为 Bundled Maven 或本机 Maven 3.9.x；也可以升级到支持 Maven 3.10 的 IDEA 版本。

## 开发顺序

1. 工程基础与数据库。
2. 虚拟汽车及空调控制。
3. 座舱界面与手动控制。
4. 文字 Agent 与白名单工具。
5. 手机、WebSocket 和状态同步。
6. ASR、TTS 完整语音闭环。
7. 权限、异常、测试、部署和竞赛演示。

当前已完成第 1 至第 6 阶段。第 7 阶段已完成自动化测试、评测证据、一键启动
和提交打包；正式账号与车辆权限、手机端操作历史、PWA、真实设备兼容性和
人工听感验收仍需完善。

## 开发约束

- Agent、手机端和座舱端共用同一套 `VehicleControlService`。
- 模型只负责理解和选择白名单工具，不能决定最终权限。
- 只有设备执行端返回结果后，指令才能标记成功。
- 车辆状态以执行端快照为唯一主数据。
- V1.0 不引入多 Agent、MQTT、复杂向量数据库或真实车辆动力学。
- 所有车辆场景使用 Mock 数据，不控制真实汽车。

## 开发文档

- [赛题-要求与开发进度.md](docs/赛题-要求与开发进度.md)：赛题交付要求、评分对照和持续开发进度。
- [API.md](docs/API.md)：接口、请求字段与响应示例。
- [Memory-Service设计方案.md](docs/Memory-Service设计方案.md)：长期记忆、上下文优先级和分阶段升级计划。
- [Agent-架构与工作流.md](docs/Agent-架构与工作流.md)：单 Agent、受控工具和 Java Workflow 边界。
- [架构重构采纳记录.md](docs/架构重构采纳记录.md)：本轮从外部重构方案中实际采纳和被拒绝的设计。
- [全局解耦方案.md](docs/全局解耦方案.md)：从当前模块化单体演进到可替换基础设施的分阶段方案。
- [技术细节.md](技术细节.md)：当前架构、分层职责和完整执行链路。
- [问题与决策记录.md](问题与决策记录.md)：已知问题、技术决策、解决标准和验证证据。
- [versions.md](versions.md)：逐模块来源、人工审核边界、变更原因和放弃方案。
- [测试用例-真实场景.md](docs/测试用例-真实场景.md)：打字、语音、跨域、记忆、异常和性能场景清单。
- [测试执行结果-真实场景.md](docs/测试执行结果-真实场景.md)：205 个场景的逐项执行结论与人工验收清单。
- [L2能力评测.md](docs/L2能力评测.md)：A1/A2/A3/A5 的运行 ID、指标和剩余边界。
- [技术报告 PDF](output/pdf/AI-Smart-Cockpit-技术报告.pdf)：6 页技术报告。
- [演示视频脚本](docs/演示视频脚本.md)：3 分钟录制顺序与旁白。

## 协作约定

未经项目负责人明确允许，不执行远程仓库推送。
