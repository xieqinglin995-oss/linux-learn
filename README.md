# Linux Lab

一个可以在浏览器中练习真实 Linux 命令的个人实训平台。当前版本 **v2**，覆盖 7 个技术方向、共 80 道实验。

## 已实现

- Vue 3 实验界面，左侧边栏按“技术方向 → 难度”两级导航；
- 7 个技术方向、80 道实验（Linux 运维基础 20 道，其余方向各 10 道）；
- xterm.js 浏览器终端；
- Spring Boot REST 与 WebSocket；
- 每次实验创建独立 Docker 容器；
- CPU、内存、进程数和网络限制；
- YAML 课程定义；
- 目录、文件、内容、权限和命令退出码验证；
- 每题提供提示与参考答案（`hint` / `answer`）；
- 实验计时条：显示已用时间与推荐时长，用时超过推荐时间一半后自动解锁答案；
- 重置、结束和超时清理；
- PostgreSQL 会话记录；
- Docker Compose 一键启动。

## 课程目录

| 技术方向 | 实验数 | 说明 |
|---|---|---|
| Linux 运维基础 | 20 | 目录、文件、权限、文本处理与进程管理命令 |
| Docker 容器实战 | 10 | 编写 Dockerfile 与 Compose 文件并通过校验 |
| Kubernetes 编排实战 | 10 | 编写 Pod、Deployment、Service 与配置对象清单 |
| Shell 脚本编程 | 10 | 参数、循环、函数到错误处理 |
| 线上事故排查 | 10 | 用日志分析定位错误、慢请求与异常流量 |
| 数据库实战 | 10 | 编写 SQL，并用命令行做过滤、聚合与关联查询 |
| DNS 实战 | 10 | 编写 hosts、resolv.conf 与区域（zone）记录 |

每道实验标注难度（入门 / 基础 / 进阶 / 挑战）。部分实验的素材已预置在镜像的 `/workspace` 下（如 `/workspace/incident` 日志、`/workspace/data` 数据文件）。

## 提示、答案与实验计时

每道实验的题目卡片提供两栏：

- **查看提示**：思路引导，讲方法、点出易错处，但不直接给出答案，可随时展开；
- **查看答案**：参考做法或命令。默认锁定，当实验用时超过该实验推荐时间（`estimatedMinutes`）的一半后自动解锁。

开始实验后，题目区顶部会显示计时条（已用时间 / 推荐时长），并提示答案何时解锁。点击「重置」会重新计时。答案在浏览器端按用时解锁，适合自学场景，不做防作弊处理。

## 环境要求

- Docker Desktop，使用 Linux containers；
- Docker Compose v2；
- 本机端口 `8080` 未被占用。

## 一键启动

在 `v1` 目录执行：

```powershell
docker compose up --build
```

也可以直接运行：

```powershell
.\start.ps1
```

第一次启动需要下载基础镜像和依赖，完成后访问：

```text
http://127.0.0.1:8080
```

`lab-image` 服务构建后显示 `Exited (0)` 是正常现象，它只负责准备实验镜像。

## 停止

```powershell
docker compose down
```

或运行 `./stop.ps1`。

同时删除数据库数据：

```powershell
docker compose down -v
```

第二条命令会永久删除学习记录，仅在确认不再需要数据时使用。

## 本地开发

### 1. 构建实验镜像

```powershell
docker build -t linux-learn/lab-basic:v1 ./lab-images/linux-basic
```

### 2. 启动后端

后端开发模式默认使用文件型 H2，不需要启动 PostgreSQL：

```powershell
cd backend
mvn spring-boot:run
```

### 3. 启动前端

另开一个终端：

```powershell
cd frontend
npm install
npm run dev
```

访问 `http://127.0.0.1:5173`。Vite 会代理 API 和 WebSocket 到后端 `8080` 端口。

## 回归验收

平台启动后，在 `v1` 目录执行（要求 Node.js 22+ 和 Docker CLI）：

```powershell
node ./scripts/acceptance.mjs
```

覆盖课程与健康检查（断言 7 个技术方向、80 道实验）、各技术方向抽样实验的 WebSocket 真实命令、失败/通过判定、容器隔离、重置与结束回收。

增加 `--lifecycle` 会验证超时清理、停止和重新启动 Compose、数据库记录保留。它会短暂中断平台，并且只修改脚本自己创建的测试会话的过期时间；不要在进行个人实验时执行。

可选浏览器验收需安装 Playwright 及浏览器。设置 `PLAYWRIGHT_MODULE` 为已安装的 Playwright 模块路径；本机已有 Edge 时可设置 `BROWSER_CHANNEL=msedge`，然后执行：

```powershell
node ./scripts/acceptance.mjs --browser --lifecycle
```

浏览器截图输出到 `docs/acceptance-desktop.png`。

## 添加实验

编辑：

```text
backend/src/main/resources/content/courses.yml
```

课程按技术方向（`courses`）组织，每个方向下是实验（`labs`），实验带 `difficulty`（入门 / 基础 / 进阶 / 挑战）。每个实验的 `tasks` 下有 `hint`（提示）与 `answer`（参考答案）字段，前端会在题目卡片中展示，答案按实验用时解锁。当前支持的验证类型：

| 类型 | 参数 | 含义 |
|---|---|---|
| `directory_exists` | `path` | 目录存在 |
| `file_exists` | `path` | 文件存在 |
| `file_contains` | `path`, `expected` | 文件包含文本 |
| `permission_equals` | `path`, `expected` | 权限完全匹配 |
| `command_exit_zero` | `command` | 固定验证命令返回 0 |

修改课程 YAML 后需要重启后端。

## 常见问题

### 提示实验镜像不存在

执行：

```powershell
docker build -t linux-learn/lab-basic:v1 ./lab-images/linux-basic
```

### Docker 不可用

确认 Docker Desktop 已启动，并执行：

```powershell
docker version
```

客户端和服务端都应返回版本信息。

如果 Docker Hub 授权请求超时，而 Windows 已配置可用的本机 HTTP 代理，优先使用 `./start.ps1`；它会临时复用系统中 `127.0.0.1:端口` 或 `localhost:端口` 形式的代理，退出后恢复环境变量，不修改系统网络设置。

如果 `docker version` 只有 Client、没有 Server，说明 Docker Desktop 的 Linux Engine 没有成功启动。先完全退出并重新打开 Docker Desktop；仍然失败时，优先使用 Docker Desktop 安装程序执行更新或修复。`Reset to factory defaults` 会清除本地 Docker 数据，不应在没有备份时使用。

### Compose 环境终端无法连接

查看后端日志：

```powershell
docker compose logs backend
```

Windows 上应确保 Docker Desktop 正在使用 Linux 容器模式。

## 安全说明

本地版本只监听 `127.0.0.1:8080`，不接受其他机器访问。Backend 为创建实验环境而挂载了 Docker Socket，因此不要直接修改端口绑定并暴露到公网。

部署到云服务器前至少需要：

1. 增加单用户登录和登录限流；
2. 启用 HTTPS；
3. 将 Runner 拆成内部服务；
4. 配置服务器防火墙；
5. 审核所有实验镜像和验证命令。

## 文档

- [需求文档](docs/01-需求文档.md)
- [技术架构](docs/02-技术架构.md)
- [V1 本机验收报告](docs/03-V1验收报告.md)
- [V2 界面截图](docs/v2-desktop.png)
