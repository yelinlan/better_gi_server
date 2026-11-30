### 1. 背景
bettergi 一条龙能自动完成原神日常任务，但结束后无法自动关机。bettergi 提供了 webhook 接口（见 https://bettergi.com/dev/webhook.html），本服务接收回调并执行收尾脚本。

本服务当前为**零第三方依赖**版本：基于 JDK 内置 `com.sun.net.httpserver`，无 Spring Boot / Tomcat / Jackson / SLF4J，jar 仅约 27KB（此前 Spring Boot 版为 20MB）。行为与原版本完全一致。

### 2. 使用

#### 2.1 配置 `config.properties`
程序按以下顺序加载配置：运行目录下的 `config.properties` → jar 内置的 `config.properties` → 代码默认值。改配置无需重新打包，直接改运行目录下的文件即可。

```properties
server.port=8080
server.context-path=/bgi

# Windows 路径必须写双反斜杠（Java Properties 把单个 \ 当转义符）
log.file.path=C:\\Users\\Administrator\\Desktop\\auto\\
log.file.nircmdPath=C:\\Users\\Administrator\\Desktop\\auto\\nircmd.exe
log.file.startScript.0=cmd /c start "BGI-独立运行窗口" "C:\\Program Files\\BetterGI\\BetterGI.exe" startOneDragon
log.file.endScript.0=TASKKILL /F /IM BetterGI.exe
log.file.endScript.1=shutdown /s /t 60
log.file.closeSecond=3
log.file.event.0=DRAGON_END

logging.file.name=logs/application.log
```

> 列表配置用 `.0`、`.1` 递增下标。命令由 `ProcessBuilder` 通过 `cmd.exe /c chcp 65001 >nul & ...` 执行，含空格的路径必须用引号包住；`start` 是 cmd 内建命令，必须保留 `cmd /c start`。

#### 2.2 配置 bettergi webhook
在 bettergi 中填入：`http://localhost:8080/bgi/shutdown`

#### 2.3 构建与运行

```bash
mvn clean package
java -jar target/better_gi_server-1.0.0.jar
```

目标字节码为 Java 17（`maven.compiler.release=17`），可在 JDK 17 / 21 / 26 上编译，运行时需 JDK 17+。
Windows 下直接双击运行目录的 `start.bat`：单文件自举式开新窗口，`chcp 65001` + `-Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8` 保证中文不乱码，java 退出后自动关窗；`cd /d "%~dp0"` 确保从 jar 所在目录读取 `config.properties`。

### 3. 取消关机
- 收到结束回调后按任意键，或运行目录下的 `cancel.bat`（执行 `shutdown -a`）。
- 未取消时，系统将在 60 秒后关机。

### 4. 架构与优化说明

**架构（2026-11-30 重写为零依赖）**
- Web 层：`Spring Boot + Tomcat` → JDK 内置 `HttpServer`（`com.sun.net.httpserver`），4 线程固定池。
- JSON：移除 Jackson，改为自写的极简解析器 `Json`（只解析顶层字段，跳过 screenshot 大图与嵌套结构）。
- 日志：移除 SLF4J，改为 `AppLogger`（控制台 + UTF-8 文件双输出）。
- 配置：移除 Spring `@ConfigurationProperties` + SnakeYAML，改为 JDK `Properties`（`AppConfig`）。
- 效果：jar 20MB → 27KB，无第三方依赖，字节码仍为 Java 17。

**行为保持与既有修复**
- 启动静音 + 拉起 BetterGI、`/bgi/shutdown` 回调、按顺序执行全部 `endScript`、定时关机、按任意键取消、`YYYYMMDD.log` 今日标记：全部保留。
- 空 `result` 不 NPE、未知事件不误判、日志不打印 base64 截图、无控制台不误取消关机、失败事件立即收尾：全部保留。
- `Runtime.exec` → `ProcessBuilder`；命令执行前 `chcp 65001`，子进程输出按 UTF-8 解码写日志，解决中文乱码。
- 音量控制用 `nircmd.exe mutesysvolume 1/0`，不依赖 `net stop/start Audiosrv`。

**运行目录文件**
`start.bat`（启动）、`config.properties`（配置）、`better_gi_server-1.0.0.jar`（程序）、`nircmd.exe`（音量）、`cancel.bat`（取消关机）、`恢复音量.bat`、`logs/`（运行日志）、`YYYYMMDD.log`（今日标记，**勿删**，删了会重复执行今日任务）。
