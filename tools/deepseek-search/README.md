# DeepSeek Search

为 VS Code 聊天 Agent 提供实时网页搜索，基于 [DeepSeek Search API](https://api-docs.deepseek.com/guides/search)。

插件注册一个语言模型工具 `deepseek_search_web`。在 Agent 模式下，模型遇到需要最新信息的问题（新版本发布、在线文档、时事等）时会自动调用；也可以在聊天中用 `#deepseekSearch` 手动引用。

## 快速开始

1. 安装插件（VS Code 1.95 及以上）。
2. 打开命令面板，运行 **DeepSeek Search: Set API Key**，填入 DeepSeek API Key。
   也可以不设置，改用环境变量 `DEEPSEEK_API_KEY`。
3. 在 Copilot Chat 的 Agent 模式下提问，例如：

   ```text
   #deepseekSearch VS Code 最新版本更新了什么？
   ```

每次调用前会弹出确认框，显示搜索词和结果条数。可以选择「总是允许」，免去以后的确认。

## 搜索语法

查询词最长 128 个字符，支持以下运算符，可以组合使用：

| 运算符 | 示例 | 作用 |
| --- | --- | --- |
| `site:` | `DeepSeek site:github.com OR site:huggingface.co` | 限定站点 |
| `-site:` | `DeepSeek -site:example.com` | 排除站点 |
| `-词` | `DeepSeek -广告` | 排除包含该词的页面 |
| `"..."` | `DeepSeek "exact phrase"` | 精确匹配短语 |
| `-"..."` | `DeepSeek -"release notes"` | 排除短语 |
| `lang:` | `DeepSeek lang:zh,en` | 限定语言 |
| `after:` / `before:` | `DeepSeek after:2025-01-01 before:2026` | 限定发布时间 |

## 工具参数

| 参数 | 必填 | 说明 |
| --- | --- | --- |
| `query` | 是 | 搜索词，1–128 个字符 |
| `count` | 否 | 结果条数，1–50，默认取设置项 `defaultCount` |
| `need_content` | 否 | 是否附带网页正文（按 `maxContentChars` 截断） |
| `ori_question` | 否 | 触发搜索的原始问题，帮助搜索引擎理解意图 |

每条结果包含标题、URL、站点名、发布日期、相关度（0–3，≥1.5 为高质量）、权威度（0–4，≥3 为高权威）和摘要。

## 文件解析问答

第二个工具 `deepseek_ask_document`（聊天中用 `#deepseekDocument` 引用）基于 [DeepSeek 文件解析](https://api-docs.deepseek.com/zh-cn/guides/document_parsing)，让 Agent 能"读"它自己读不了的文件：

1. 把工作区里的文件上传到 DeepSeek Files API，上传时完成解析；
2. 用 `deepseek-flash` 回答关于这些文件的问题，把回答返回给 Agent。

DeepSeek 不提供解析结果的下载，所以工具返回的是**回答**，不是文件全文。

```text
#deepseekDocument docs/report.pdf 第三季度营收同比变化是多少？
```

| 参数 | 必填 | 说明 |
| --- | --- | --- |
| `filePaths` | 是 | 1–20 个文件，绝对路径或相对工作区的路径 |
| `question` | 是 | 关于文件的问题，回答模型看不到聊天记录，需要写完整 |
| `purpose` | 否 | `text_recognition`（只要文字）、`rich_layout_recognition`（连同图表、照片）或 `auto`（使用设置项） |

支持的文件和上传方式：

| 文件 | 上传方式 | 大小上限 | 计费 |
| --- | --- | --- | --- |
| PDF、DOC/DOCX、PPT/PPTX、PNG/JPEG/WebP/GIF/BMP/TIFF | 按 `purpose` 解析 | 100 MiB，1000 页 | 按页一次性计费 |
| 其他（纯文本、XLSX/XLS、EPUB/MOBI 等） | `user_data`，不解析 | 32 MiB | 上传免费 |

提问时按拼入上下文的输入 Token 计费。

- **只能上传工作区内的文件**。路径会解析符号链接，指向工作区外的链接同样会被拒绝。
- **缓存**：按"API Key + 解析方式 + 文件内容 SHA-256"缓存 `file_id`，同一文件再次提问不会重复上传和计费。如果服务端文件已被删除，会自动重新上传一次。
- 上传的文件默认在 DeepSeek 保留 7 天（`documentRetentionHours`）后自动删除。
- 上传和解析各有 120 秒的服务端时限。客户端超时不会重试，因为服务端可能仍在解析并计费。

## 设置项

| 设置 | 默认值 | 说明 |
| --- | --- | --- |
| `deepseekSearch.baseUrl` | `https://api.deepseek.com` | API 地址，只接受 `https://`，只能在用户级设置 |
| `deepseekSearch.defaultCount` | `10` | 模型未指定条数时的默认值 |
| `deepseekSearch.maxContentChars` | `4000` | 每条结果正文的字符上限，`0` 表示不返回正文 |
| `deepseekSearch.localization` | 空 | 用于本地化结果的 IP 地址，只能在用户级设置 |
| `deepseekSearch.timeoutMs` | `30000` | 单次请求超时（毫秒） |
| `deepseekSearch.documentModel` | `deepseek-flash` | 回答文件问题的模型，只能在用户级设置 |
| `deepseekSearch.documentPurpose` | `text_recognition` | 模型未指定时的默认解析方式 |
| `deepseekSearch.documentRetentionHours` | `168` | 文件在 DeepSeek 上的保留时长（1–720 小时），`0` 表示永久保留 |
| `deepseekSearch.documentTimeoutMs` | `300000` | 上传解析和文件问答请求的超时（毫秒） |

## 命令

- **DeepSeek Search: Set API Key**：把 API Key 存入 VS Code 密钥存储（SecretStorage）。
- **DeepSeek Search: Clear API Key**：删除已保存的 Key。删除后如果环境变量 `DEEPSEEK_API_KEY` 存在，仍会使用它。
- **DeepSeek Search: Clear Uploaded File Cache**：清空本地的 `file_id` 缓存，下次提问时重新上传。服务端已上传的文件不会删除。

## 计费与限流

- 搜索按成功请求计费：每 1000 次 0.75 美元，与返回条数无关。返回空结果、请求失败或超时都不计费。
- 每个账号的搜索 QPS 上限为 100。
- 以上以 [DeepSeek 官方文档](https://api-docs.deepseek.com/guides/search) 为准。

## 错误处理

- 遇到 408、429、5xx 错误或网络故障，自动重试 2 次，间隔逐次加长；响应带 `Retry-After` 时按它等待（最多 10 秒）。
- 文件上传只在 429、502、503 时重试；文件问答不在网络故障或超时后重试，避免重复计费。
- 其他错误会转成模型能看懂的提示，例如 401 时提示用户设置 Key，402 时提示余额不足。

## 安全

- API Key 存在 SecretStorage，不写入 settings.json。
- `baseUrl` 和 `localization` 只能在用户级设置，工作区配置无法把你的 Key 发到别的地址。
- 搜索结果会标注为「不可信的第三方网页内容」，网页正文放在 `<page_content>` 标签内，降低网页中夹带的指令误导模型的风险。

## 已知问题

- 实际返回的摘要可能明显长于文档所说的 600–800 字符，5 条结果约 10 KB，会占用较多上下文。

## 打包

```bash
npm run package
code --install-extension deepseek-search-0.1.0.vsix
```
