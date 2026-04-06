# AgentProject Java

这是原扫地机器人 Agent 项目的 Java 重构版，技术栈为 `Spring Boot 3 + Java 17+ + 原生 HTML/JS 前端`。

项目当前已经移除了旧的 Python 运行目录，保留了 Java 版仍在复用的知识库与 Prompt 资源：

- `data/`：知识库文档与外部 CSV 报表数据
- `prompts/`：业务 Prompt 文件
- `src/`：Java 源码、静态页面与新的渲染 Prompt

## 功能

- 扫地机器人知识库问答
- 天气和环境相关场景建议
- 基于 `records.csv` 的个人使用报告生成
- 未配置模型密钥时的本地规则兜底
- 配置 `DASHSCOPE_API_KEY` 后的大模型生成与向量检索
- 页面文字流式输出

## 运行环境

- JDK 17 或更高
- Maven 3.9+

## 启动方式

### 1. 直接启动

```bash
mvn spring-boot:run
```

启动后访问：

[http://localhost:8080](http://localhost:8080)

### 2. 打包运行

```bash
mvn -DskipTests package
java -jar target/agent-project-java-1.0.0.jar
```

## 模型配置

如果希望启用 DashScope 兼容接口下的大模型问答和 Embedding，请先配置环境变量：

```bash
DASHSCOPE_API_KEY=你的密钥
```

项目默认配置见 [application.yml](/E:/Programming/Code/PythonProject/AgentProject/src/main/resources/application.yml)。

默认模型：

- Chat Model: `qwen3-max`
- Embedding Model: `text-embedding-v4`

未配置密钥时：

- 问答会降级为本地关键词检索
- 报告会使用模板化文本输出

## 项目结构

- [pom.xml](/E:/Programming/Code/PythonProject/AgentProject/pom.xml)：Maven 工程配置
- [AgentProjectApplication.java](/E:/Programming/Code/PythonProject/AgentProject/src/main/java/com/nameless/agentproject/AgentProjectApplication.java)：Spring Boot 入口
- [ChatController.java](/E:/Programming/Code/PythonProject/AgentProject/src/main/java/com/nameless/agentproject/controller/ChatController.java)：聊天接口
- [AgentService.java](/E:/Programming/Code/PythonProject/AgentProject/src/main/java/com/nameless/agentproject/service/AgentService.java)：核心编排逻辑
- [RagService.java](/E:/Programming/Code/PythonProject/AgentProject/src/main/java/com/nameless/agentproject/service/RagService.java)：RAG 汇总服务
- [KnowledgeBaseService.java](/E:/Programming/Code/PythonProject/AgentProject/src/main/java/com/nameless/agentproject/service/KnowledgeBaseService.java)：知识库加载、切块与检索
- [ExternalDataService.java](/E:/Programming/Code/PythonProject/AgentProject/src/main/java/com/nameless/agentproject/service/ExternalDataService.java)：CSV 外部数据读取
- [index.html](/E:/Programming/Code/PythonProject/AgentProject/src/main/resources/static/index.html)：聊天页面

## 接口示例

请求：

```http
POST /api/chat
Content-Type: application/json

{
  "sessionId": "demo-session",
  "message": "帮我生成我的 6 月使用报告"
}
```

流式请求：

```http
POST /api/chat/stream
Content-Type: application/json

{
  "sessionId": "demo-session",
  "message": "杭州今天适合让扫地机器人拖地吗"
}
```

## 测试

运行测试：

```bash
mvn test
```

当前已包含：

- Spring Boot 上下文加载测试
- `/api/chat` 基础联调测试
- `/api/chat/stream` 流式接口测试
- 文本完整性测试，用于防止乱码再次进入仓库

## 编码约束

项目统一使用 `UTF-8`：

- 已添加 `.editorconfig` 约束文本编码
- Maven 已显式声明源码和报告输出编码
- 新增文本完整性测试，校验关键文件中的中文锚点

如果后续新增中文内容，请确保编辑器保存编码为 `UTF-8`，不要使用 ANSI、GBK 或系统默认编码。
