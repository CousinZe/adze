forwarder : 给 Copilot 的系统提示词减个肥
==============================================

为解决 GitHub Copilot 已经成为一条臭蛆的突出问题，切实减轻广大开发者的 API 开销负担，
forwarder.py 坚持以开发者为中心，坚持问题导向和结果导向，围绕"一条主线、两个精简、
三个坚决"扎实推进系统提示词瘦身工作，取得了阶段性重大成果。

一条主线，就是牢牢把握"每一个 token 都要花在刀刃上"这条主线，从 16600 字符压缩至 3364
字符，压降幅度约 80%，干活的指令一条不少，啰嗦的套话一句不留。

两个精简，一是精简形式主义，坚决砍掉无人点名、却每轮都要附上的 Skills 清单；
二是精简官僚主义，坚决砍掉"当被问到名字时必须回答 GitHub Copilot"等万轮不遇的表态性条款。

三个坚决，就是坚决守住安全底线不放松，坚决守住危险操作先确认不动摇，
坚决守住文件链接格式不走样。

实践证明，forwarder.py 是减负增效的有力抓手，是降本提质的生动实践。
各开发者要提高政治站位，统一思想认识，把部署转发器作为当前和今后一个时期的重要任务，
做到 mitmdump 应装尽装、X-Upstream-Base-Url 应配尽配、127.0.0.1 应守尽守，
以省下的真金白银，奋力谱写 vibe coding 高质量发展新篇章。

==============================================

实测战绩：

    rewrote system prompt for api.hao.ai: 16600 -> 3364 chars

砍掉约 80%。剩下那 20% 里，干活的指令一条没少。

被砍掉的大致包括：

- 一份没人点名、却每轮都要附上的 Skills 清单
  （Python 版本升降级指南、Pylance 性能分析……每次聊天都要重新背一遍，以防万一）；
- "当被问到名字时，你必须回答 GitHub Copilot"
  ——这个问题平均每一万轮对话出现零次，但一万轮对话都要为它付 token；
- "Follow Microsoft content policies."
  ——模型自己有安全策略，用不着在每次请求里再拜一次码头；
- "NEVER say the name of a tool to a user."
  ——工具名对用户保密，大概是为了维护某种神秘感；
- "Keep your answers short"，以及紧接着的一大段如何写长篇格式化回复的说明；
- 同一件事（优先用专用工具而不是 cat/grep）在不同章节里讲了三遍。

保留的：安全要求、危险操作前先确认、工具使用规范、VS Code 文件链接格式、回复语言。
省下的 token 都是真金白银，而且每轮对话都要付一遍。不客气。


用法
----

    pip install mitmproxy
    python forwarder.py            # 可选 --host / --port，其余参数原样透传给 mitmdump

等价于：

    mitmdump --mode reverse:http://127.0.0.1:1 --set connection_strategy=lazy \
             --listen-host 127.0.0.1 --listen-port 8380 -s forwarder.py

在 chatLanguageModels.json 里把模型的 url 指向转发器，并通过请求头告诉它真实上游：

    "url": "http://127.0.0.1:8380/v1/messages",
    "requestHeaders": {
        "X-Upstream-Base-Url": "https://api.example.com"
    }

默认会把 Copilot 系统提示词替换为 SIMPLIFIED_COPILOT_PROMPT。若想进一步压缩，可以加请求头：

    "X-Rewrite-Policy": "aggressive"

此时只保留 <modeInstructions> 中的 agent mode 专属提示词，
simplified 模板、locale 以及原始提示词前缀全部丢弃；没有 mode 指令时连 system 字段一起删掉。

其余策略从脚本同目录的 prompt/*.toml 加载，文件名（小写）即策略名，
内容追加在 Copilot 系统提示词之后。例如 prompt/style.toml：

    text = """
    <style>...</style>
    """

多个策略用逗号叠加，追加顺序与请求头中的顺序一致：

    "X-Rewrite-Policy": "aggressive,style"

X-Add-Context-Round 的取值同理来自 context-round/*.toml，需要 user / thinking / output
三个字符串字段。TOML 只在启动时读取，改完要重启；格式不对、缺字段或与 aggressive
重名的文件会打印 warning 并跳过。需要 Python 3.11+（tomllib）。

正常时每次请求打印一行 "rewrote system prompt ..."；
如果出现 "system present but no Copilot anchor matched"，
说明 Copilot 又改了提示词的开头，需要更新 COPILOT_PROMPT_HEAD。


注意事项
--------

- reverse:http://127.0.0.1:1 只是占位地址。必须带 --set connection_strategy=lazy，
  否则 mitmproxy 会在客户端连上时就去连这个地址，然后报 WinError 1225。
- X-Upstream-Base-Url 必须带协议（http:// 或 https://），且不要带 /v1/messages 之类的路径，
  请求路径会自动拼接在后面。
- X-Rewrite-Policy 支持 aggressive 和 prompt/ 下已加载的策略（不区分大小写，可用逗号叠加），
  不认识的值会被忽略并按剩余策略处理；它和 X-Upstream-Base-Url 一样不会转发给上游。
- 转发器会按请求头把请求发到任意地址，务必只监听 127.0.0.1。
- 识别规则：从 "You are an expert AI programming assistant, working with a user in the VS Code editor."
  开始到 system 文本结尾，整段替换为 SIMPLIFIED_COPILOT_PROMPT；
  从中提取 locale 和 <modeInstructions> 里的 agent prompt 追加在后面，模板变量直接丢弃。
  aggressive 策略下则只保留 <modeInstructions> 的内容，其余全部丢弃；
  prompt/ 中的策略则按顺序追加在这段结果之后。
- Copilot 的提示词格式随时可能变（毕竟它自己也没想好要说几遍同一件事），
  出现上面那条警告时对照新的会话日志调整识别规则即可。
