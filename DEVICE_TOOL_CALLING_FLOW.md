# 设备音量控制完整流程

本文档说明在“AI 对话”页面输入：

```text
设备123456 的音量设置成10%
```

之后，浏览器、Spring MVC、Spring AI、大模型、ToolCallback 和 DeviceService 之间的完整调用过程。

## 1. 最核心的理解

大模型不会直接执行 Java 方法，也不能直接修改设备状态。

大模型负责理解自然语言，并返回一个结构化的工具调用意图，例如：

```json
{
  "name": "setDeviceVolume",
  "arguments": {
    "mac": "123456",
    "volume": 10
  }
}
```

Spring AI 收到这个响应后，找到名为 `setDeviceVolume` 的 `ToolCallback`，再由 Java 代码真正执行设备控制。

工具执行结束后，Spring AI 把结果交回大模型，让大模型生成最终的自然语言回复。

因此，一次页面操作通常包含两次大模型交互：

1. 第一次调用：让大模型理解用户意图并选择工具。
2. 第二次调用：把工具执行结果交给大模型，生成最终回复。

## 2. 完整调用链

```mermaid
sequenceDiagram
    autonumber
    actor User as 用户
    participant Browser as 浏览器 index.html
    participant Controller as ChatController
    participant ChatService as ChatService
    participant LLM as 大模型
    participant SpringAI as Spring AI Tool Calling
    participant Tool as setDeviceVolume ToolCallback
    participant DeviceService as DeviceService

    User->>Browser: 输入“设备123456 的音量设置成10%”
    Browser->>Browser: 正则判断为设备控制命令
    Browser->>Controller: POST /chat/device-control {message}
    Controller->>ChatService: chatWithDeviceControl(message)
    ChatService->>LLM: system prompt + user message + 工具定义
    LLM-->>SpringAI: 调用 setDeviceVolume(mac=123456, volume=10)
    SpringAI->>Tool: 将 JSON 参数转换为 VolumeRequest
    Tool->>DeviceService: setVolume("123456", 10)
    DeviceService->>DeviceService: 内存状态从 50 修改为 10
    DeviceService-->>Tool: true
    Tool-->>SpringAI: VolumeResponse(success=true, ...)
    SpringAI->>LLM: 工具执行结果
    LLM-->>ChatService: 最终中文回复
    ChatService-->>Controller: reply
    Controller-->>Browser: JSON 响应
    Browser-->>User: 页面展示最终回复
```

简化后的调用路径是：

```text
index.html
  -> ChatController.chatDeviceControl()
  -> ChatService.chatWithDeviceControl()
  -> 第一次调用大模型
  -> DeviceFunction.setDeviceVolume ToolCallback
  -> DeviceService.setVolume()
  -> 第二次调用大模型
  -> ChatController 返回 JSON
  -> 页面展示 reply
```

## 3. 第一步：浏览器识别设备控制命令

相关文件：`src/main/resources/static/index.html`

用户点击发送后，页面执行 `sendChat()`：

```javascript
const isDeviceCommand =
    /设备|音量|音箱|静音|调[大小高低]|设置.*音量/i.test(message)
```

输入中同时包含“设备”和“音量”，所以 `isDeviceCommand` 为 `true`。

页面随后选择设备控制接口：

```javascript
url = '/chat/device-control'
```

实际请求大致如下：

```http
POST /chat/device-control
Content-Type: application/json

{"message":"设备123456的音量设置成10%"}
```

这里的正则表达式只判断应该调用哪个后端接口，不负责提取 MAC 和音量。

`123456` 和 `10` 是后面由大模型从自然语言中提取出来的。

浏览器 Console 会输出：

```text
[链路-0 浏览器] 即将发送请求
```

## 4. 第二步：ChatController 接收 HTTP 请求

相关文件：`src/main/java/com/example/springai/controller/ChatController.java`

请求进入：

```java
@GetMapping("/device-control")
public Map<String, String> chatDeviceControl(@RequestParam String message) {
    log.info("[链路-1 Controller] 收到设备控制请求，message={}", message);

    String reply = chatService.chatWithDeviceControl(message);

    log.info("[链路-7 Controller] 准备把最终结果返回给浏览器，reply={}", reply);
    return Map.of(
            "request", message,
            "reply", reply
    );
}
```

Controller 的职责是：

1. 接收 HTTP 参数。
2. 调用业务服务。
3. 把业务结果封装成 JSON。

Controller 本身不解析设备编号，也不修改设备音量。

服务端输出：

```text
[链路-1 Controller] 收到设备控制请求，message=设备123456 的音量设置成10%
```

## 5. 第三步：ChatService 组织 Prompt

相关文件：`src/main/java/com/example/springai/service/ChatService.java`

应用启动时，`ChatService` 构造函数创建不带默认工具的 `ChatClient`。只有设备控制请求会临时注册设备工具：

```java
this.chatClient.prompt()
        .system(systemPrompt)
        .user(message)
        .tools(setDeviceVolume, getDeviceVolume)
        .call();
```

两个工具分别是：

| 工具名 | 作用 |
|---|---|
| `setDeviceVolume` | 设置设备音量 |
| `getDeviceVolume` | 查询设备音量 |

收到设备控制消息后，执行：

```java
String reply = this.chatClient.prompt()
        .system(systemPrompt)
        .user(message)
        .call()
        .content();
```

发送给大模型的信息主要包含：

1. System Prompt：告诉模型它是设备控制助手。
2. User Message：用户输入的自然语言。
3. Tool Definition：工具名称、描述和参数 JSON Schema。

服务端输出：

```text
[链路-2 ChatService] 开始调用大模型...
```

## 6. 第四步：大模型选择工具

大模型阅读用户消息和工具定义后，判断用户不是在询问知识，而是希望执行设备操作。

模型第一次响应的核心内容类似：

```json
{
  "name": "setDeviceVolume",
  "arguments": {
    "mac": "123456",
    "volume": 10
  }
}
```

这表示：

- 选择工具：`setDeviceVolume`
- 提取设备编号：`123456`
- 提取目标音量：`10`

这个响应不是最终显示给用户的文本，而是给 Spring AI 的结构化操作指令。

如果模型没有选择工具，则后续的 `[链路-3]`、`[链路-4]`、`[链路-5]` 日志不会出现，设备状态也不会改变。

## 7. 第五步：Spring AI 执行 ToolCallback

相关文件：`src/main/java/com/example/springai/function/DeviceFunction.java`

工具通过以下代码创建：

```java
FunctionToolCallback.builder(
        "setDeviceVolume",
        (VolumeRequest request) -> {
            // 执行设备操作
        }
)
```

工具同时声明了描述和输入类型：

```java
.description("设置智能设备的音量，需要设备 MAC 地址和 0-100 的目标音量。")
.inputType(VolumeRequest.class)
```

Spring AI 根据 `VolumeRequest` 生成工具参数的 JSON Schema，并将模型返回的 JSON 参数反序列化成 Java record：

```java
public record VolumeRequest(String mac, Integer volume) {}
```

本次请求对应的 Java 对象相当于：

```java
new VolumeRequest("123456", 10)
```

进入 ToolCallback 后输出：

```text
[链路-3 ToolCallback] 大模型选择 setDeviceVolume 工具，mac=123456，volume=10
```

## 8. 第六步：DeviceService 修改设备状态

相关文件：`src/main/java/com/example/springai/service/DeviceService.java`

ToolCallback 调用：

```java
boolean success = deviceService.setVolume(
        request.mac(),
        request.volume()
);
```

`DeviceService` 使用 `ConcurrentHashMap` 模拟设备存储：

```java
private final Map<String, DeviceInfo> devices = new ConcurrentHashMap<>();
```

项目启动时，设备 `123456` 的初始化状态是：

```java
devices.put("123456", new DeviceInfo("123456", "智能音箱 A", 50));
```

调用 `setVolume("123456", 10)` 时会执行：

1. 检查 MAC 和音量是否为空。
2. 检查音量是否在 `0-100` 范围内。
3. 根据 MAC 查找设备。
4. 记录原音量。
5. 将音量修改为新值。

核心代码：

```java
Integer oldVolume = device.getVolume();
device.setVolume(volume);
```

状态变化：

```text
设备 MAC：123456
原音量：50
新音量：10
```

对应日志：

```text
[链路-4 DeviceService] 准备修改内存中的设备状态，mac=123456，目标音量=10
[链路-4 DeviceService] 状态修改成功，mac=123456，原音量=50，新音量=10
```

当前项目没有数据库，设备状态只保存在 Java 内存中。重启应用后，设备音量会恢复成构造函数中的初始值。

如果传入一个不存在的 MAC，当前实现会创建一个“未知设备”，而不是返回设备不存在。

## 9. 第七步：工具结果返回给大模型

设备修改成功后，ToolCallback 构造：

```java
new VolumeResponse(
        true,
        "已成功将设备 123456 的音量设置为 10%",
        "123456",
        10
)
```

响应类型定义为：

```java
public record VolumeResponse(
        boolean success,
        String message,
        String mac,
        Integer volume
) {}
```

服务端输出：

```text
[链路-5 ToolCallback] 工具执行完成，返回给大模型的结果=VolumeResponse[...]
```

Spring AI 会把 `VolumeResponse` 序列化为工具执行结果，并把它添加到对话上下文中。

## 10. 第八步：大模型生成最终回复

Spring AI 将以下上下文再次发给大模型：

1. 原始 System Prompt。
2. 用户原始消息。
3. 大模型第一次生成的工具调用。
4. Java 工具的执行结果。

大模型根据工具结果生成最终自然语言，例如：

```text
已成功将设备123456的音量设置为10%。
```

`ChatClient.call().content()` 最终返回的是这个文本，而不是第一次的工具调用 JSON。

服务端输出：

```text
[链路-6 ChatService] 大模型最终回复=已成功将设备123456的音量设置为10%。
```

## 11. 第九步：结果返回浏览器

`ChatController` 将结果包装成 JSON：

```json
{
  "request": "设备123456 的音量设置成10%",
  "reply": "已成功将设备123456的音量设置为10%。"
}
```

服务端输出：

```text
[链路-7 Controller] 准备把最终结果返回给浏览器...
```

浏览器收到 JSON 后执行：

```javascript
chatResult.value = data.reply
```

浏览器 Console 输出：

```text
[链路-8 浏览器] 收到后端响应
```

页面最终显示 `reply` 字段。

## 12. 完整日志顺序

启动项目：

```powershell
mvn spring-boot:run
```

在“AI 对话”页面发送设备控制命令后，服务端正常情况下应该依次出现：

```text
[链路-1 Controller] 收到设备控制请求
[链路-2 ChatService] 开始调用大模型
[链路-3 ToolCallback] 大模型选择 setDeviceVolume 工具
[链路-4 DeviceService] 准备修改内存中的设备状态
[链路-4 DeviceService] 状态修改成功
[链路-5 ToolCallback] 工具执行完成，返回给大模型
[链路-6 ChatService] 大模型最终回复
[链路-7 Controller] 准备把最终结果返回给浏览器
```

按 `F12` 打开浏览器开发者工具，在 Console 中可以看到：

```text
[链路-0 浏览器] 即将发送请求
[链路-8 浏览器] 收到后端响应
```

## 13. “AI 对话”和“设备控制”标签页的区别

页面上有两种修改音量的方式，但调用链不同。

### 方式一：在“AI 对话”中输入自然语言

```text
设备123456 的音量设置成10%
```

请求接口：

```http
POST /chat/device-control
```

特点：

- 经过大模型。
- 由大模型理解意图。
- 由大模型提取 MAC 和音量。
- 使用 Spring AI Tool Calling。
- 通常产生两次模型调用。

### 方式二：在“设备控制”标签页填写表单

填写：

```text
MAC：123456
音量：10
```

请求接口：

```http
POST /device/volume
```

调用路径：

```text
index.html
  -> DeviceController.setVolume()
  -> DeviceService.setVolume()
  -> 返回 JSON
```

特点：

- 不经过大模型。
- 不使用 Tool Calling。
- 不产生模型费用。
- 参数直接由表单提供。

要学习 Spring AI Tool Calling，应使用第一种方式。

## 14. 常见问题排查

### 只出现链路 1、2、6、7，没有链路 3、4、5

说明大模型返回了普通文本，没有选择工具。可能原因：

- 当前模型或代理接口不支持 Tool Calling。
- 代理接口没有正确转发 Anthropic 工具字段。
- 工具描述不够明确。
- 模型认为用户只是在询问，没有要求执行操作。

### 出现链路 3，但没有链路 4

说明工具参数反序列化或 ToolCallback 执行前发生异常。重点检查：

- 模型生成的参数名称是否为 `mac` 和 `volume`。
- `volume` 是否为数字。
- 服务端异常堆栈。

### 出现链路 4、5，但页面没有最终回复

说明设备操作已经成功，但第二次模型调用或 HTTP 响应阶段失败。重点检查：

- 模型接口的错误响应。
- 网络连接。
- API Key 和额度。
- ChatService 中 `.call()` 抛出的异常。

### 修改成功后重启应用，音量又恢复了

这是正常现象。当前 `DeviceService` 使用内存 Map，不使用数据库。应用重启会重新执行构造函数，恢复初始化数据。

## 15. 相关源码

| 文件 | 职责 |
|---|---|
| `src/main/resources/static/index.html` | 接收页面输入、选择接口、展示结果 |
| `src/main/java/com/example/springai/controller/ChatController.java` | 接收 AI 设备控制请求 |
| `src/main/java/com/example/springai/service/ChatService.java` | 构建 Prompt、调用大模型、注册默认工具 |
| `src/main/java/com/example/springai/function/DeviceFunction.java` | 定义工具、接收模型生成的工具参数 |
| `src/main/java/com/example/springai/service/DeviceService.java` | 真正修改或查询设备状态 |
| `src/main/java/com/example/springai/controller/DeviceController.java` | 提供不经过大模型的直接设备接口 |

