# Spring AI 2.0.0 Demo

使用 Spring AI 2.0.0 通过 Anthropic 兼容协议接入小米 MiMo 模型的示例。

## 技术栈

| 组件 | 版本 |
|------|------|
| Spring Boot | 4.1.0 |
| Spring AI | 2.0.0 |
| Java | 17+ |
| Maven | 3.9+ |

## 项目结构

```
spring-ai-demo/
├── pom.xml
├── src/main/java/com/example/springai/
│   ├── SpringAiDemoApplication.java    # 启动类
│   ├── config/
│   │   └── AiConfig.java              # AI 配置
│   ├── controller/
│   │   ├── ChatController.java        # REST API (对话)
│   │   └── DeviceController.java      # REST API (设备)
│   ├── function/
│   │   └── DeviceFunction.java        # Function Calling 函数定义
│   └── service/
│       ├── ChatService.java           # AI 服务
│       └── DeviceService.java         # 设备服务
└── src/main/resources/
    ├── application.yml                # 配置文件
    └── static/index.html              # 前端页面
```

## 快速开始

### 1. 设置环境变量

**Windows PowerShell:**
```powershell
$env:ANTHROPIC_API_KEY="your-api-key-here"
```

**Windows CMD:**
```cmd
set ANTHROPIC_API_KEY=your-api-key-here
```

**Linux/Mac:**
```bash
export ANTHROPIC_API_KEY="your-api-key-here"
```

不要把真实密钥写入 `application.yml` 或提交到 Git。

### 2. 启动应用

```powershell
.\mvnw.cmd spring-boot:run
```

默认启用 `dev` Profile，监听 `8081` 端口。

本项目的 Windows Maven Wrapper 和 Maven 依赖仓库默认使用 `H:\maven-repository`，避免占用 C 盘空间。

页面通过 `localhost` 打开时，会自动探测本机局域网 IPv4 作为二维码分享地址。多网卡环境可通过
`APP_SHARE_BASE_URL` 明确指定，例如 `http://192.168.46.116:8081`。

### 3. 测试接口

**简单对话:**
```bash
curl "http://localhost:8081/chat?message=你好"
```

**流式输出:**
```bash
curl "http://localhost:8081/chat/stream?message=讲个笑话"
```

**带角色设定:**
```bash
curl "http://localhost:8081/chat/role?role=你是一个诗人&message=写一首关于春天的诗"
```

**POST 请求:**
```bash
curl -X POST http://localhost:8081/chat \
  -H "Content-Type: application/json" \
  -d '{"message": "你好", "role": "你是一个有用的助手"}'
```

## API 文档

### 对话接口

| 接口 | 方法 | 参数 | 说明 |
|------|------|------|------|
| `/chat` | GET | `message` | 简单对话 |
| `/chat/stream` | GET | `message` | 流式输出 (SSE) |
| `/chat/role` | GET | `role`, `message` | 带角色设定 |
| `/chat` | POST | JSON body | 完整对话 |
| `/chat/device-control` | POST | JSON: `{message}` | 设备控制对话 (Function Calling) |
| `/chat/health` | GET | - | 健康检查 |

### 设备接口

| 接口 | 方法 | 参数 | 说明 |
|------|------|------|------|
| `/device/volume` | POST | JSON: `{mac, volume}` | 设置设备音量 |
| `/device/volume` | GET | `?mac=xxx` | 查询设备音量 |
| `/device/list` | GET | - | 获取所有设备 |

### 🤖 Function Calling (自然语言控制设备)

通过对话方式控制设备，AI 会自动识别意图并调用相应函数:

```bash
# 设置音量
curl -X POST http://localhost:8081/chat/device-control \
  -H "Content-Type: application/json" \
  -d '{"message":"帮我把设备123456的音量设置成30"}'

# 查询音量
curl -X POST http://localhost:8081/chat/device-control \
  -H "Content-Type: application/json" \
  -d '{"message":"查询设备123456的音量是多少"}'
```

支持的自然语言表达:
- "帮我把设备123456的音量设置成30%"
- "把音箱音量调到50"
- "查询设备123456的音量"
- "帮我静音设备123456"
- "音量调到最大"

## 配置说明

在 `application.yml` 中可调整以下参数:

```yaml
spring:
  ai:
    anthropic:
      base-url: https://token-plan-cn.xiaomimimo.com/anthropic
      api-key: ${ANTHROPIC_API_KEY}
      chat:
        options:
          model: ${ANTHROPIC_MODEL:mimo-v2.5}
          temperature: 0.7                  # 创意度 (0-1)
          max-tokens: 1024                  # 最大输出长度
```

## 常见问题

### 1. 连接超时
检查网络是否能访问 `token-plan-cn.xiaomimimo.com`

### 2. 401 Unauthorized

生产环境 API 需要发送 `X-API-Key`，其值与服务端 `APP_API_KEY` 一致。

### 3. 模型不存在
确认 `model` 参数是否为小米 AI 服务支持的模型

## 生产环境

生产 Profile 会开启 API Key 认证、收紧 CORS、降低日志级别，并默认限制每个客户端每分钟 60 次请求。

```powershell
$env:SPRING_PROFILES_ACTIVE="prod"
$env:ANTHROPIC_API_KEY="model-api-key"
$env:APP_API_KEY="your-long-random-api-key"
$env:APP_ALLOWED_ORIGINS="https://your-frontend.example.com"
.\mvnw.cmd spring-boot:run
```

调用受保护接口：

```bash
curl -H "X-API-Key: your-long-random-api-key" \
  "http://localhost:8081/chat?message=你好"
```

## 扩展功能

Spring AI 2.0.0 还支持:
- **RAG** - 检索增强生成
- **Function Calling** - 函数调用 ✅ (本项目已实现)
- **Embeddings** - 文本向量化
- **Image Generation** - 图像生成
- **Multi-modal** - 多模态（图像分析）

如需扩展，可参考 [Spring AI 官方文档](https://docs.spring.io/spring-ai/reference/)

## License

MIT
