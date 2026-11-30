package com.yll.better_gi_server.bgi.config;

import com.yll.better_gi_server.bgi.controller.enums.EventEnum;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * 应用配置。零第三方依赖，用 JDK 自带的 Properties 加载。
 *
 * <p>开箱即用：所有路径默认相对「jar 所在目录」解析，BetterGI.exe 自动探测。
 * 用户解压 zip 后直接双击 start.bat 即可，无需改任何配置。
 *
 * <p>加载优先级：jar 同目录的 config.properties > classpath 内置的同名文件 > 代码默认值。
 */
public final class AppConfig {

    /** 程序目录：jar 所在目录（开发期跑 classes 时取其父目录）。 */
    private static final Path APP_DIR = detectAppDir();

    private int port = 8080;
    private String contextPath = "/bgi";
    private String path = ".";
    private String nircmdPath = "nircmd.exe";
    private String bettergiPath = "";
    private List<String> startScript = List.of(
            "cmd /c start \"BGI-独立运行窗口\" \"{bettergi}\" startOneDragon");
    private List<String> endScript = List.of(
            "TASKKILL /F /IM BetterGI.exe",
            "shutdown /s /t 60");
    private long closeSecond = 3;
    private List<EventEnum> event = List.of(EventEnum.DRAGON_END);
    private String logFile = "logs/application.log";

    private AppConfig() {
    }

    public static AppConfig load() {
        Properties props = new Properties();
        Path external = APP_DIR.resolve("config.properties");
        if (Files.isRegularFile(external)) {
            try (Reader reader = Files.newBufferedReader(external, StandardCharsets.UTF_8)) {
                props.load(reader);
            } catch (IOException e) {
                System.err.println("读取 config.properties 失败，使用内置配置：" + e.getMessage());
            }
        } else {
            try (InputStream in = AppConfig.class.getResourceAsStream("/config.properties")) {
                if (in != null) {
                    props.load(new InputStreamReader(in, StandardCharsets.UTF_8));
                }
            } catch (IOException e) {
                System.err.println("读取内置配置失败，使用代码默认值：" + e.getMessage());
            }
        }
        return from(props);
    }

    public static AppConfig from(Properties props) {
        AppConfig c = new AppConfig();
        c.port = intOf(props, "server.port", c.port);
        c.contextPath = strOf(props, "server.context-path", c.contextPath);
        c.path = resolve(strOf(props, "log.file.path", c.path));
        c.nircmdPath = resolve(strOf(props, "log.file.nircmdPath", c.nircmdPath));
        c.logFile = resolve(strOf(props, "logging.file.name", c.logFile));
        c.closeSecond = longOf(props, "log.file.closeSecond", c.closeSecond);

        // BetterGI 路径：显式配置优先，否则自动探测
        c.bettergiPath = strOf(props, "bettergi.path", "");
        if (c.bettergiPath.isEmpty()) {
            c.bettergiPath = detectBetterGi();
        }

        List<String> start = listOf(props, "log.file.startScript");
        if (start.isEmpty()) {
            start = c.startScript;
        }
        c.startScript = replacePlaceholders(start, c.bettergiPath);

        List<String> end = listOf(props, "log.file.endScript");
        if (!end.isEmpty()) {
            c.endScript = List.copyOf(end);
        }
        List<EventEnum> events = eventsOf(props);
        if (!events.isEmpty()) {
            c.event = List.copyOf(events);
        }
        return c;
    }

    /** 相对路径基于程序目录解析；绝对路径原样返回。 */
    private static String resolve(String value) {
        if (value == null || value.isBlank()) {
            return APP_DIR.toString();
        }
        Path p;
        try {
            p = Path.of(value);
        } catch (Exception e) {
            return value;
        }
        if (p.isAbsolute()) {
            return value;
        }
        return APP_DIR.resolve(p).normalize().toString();
    }

    private static List<String> replacePlaceholders(List<String> scripts, String bettergi) {
        List<String> result = new ArrayList<>();
        for (String s : scripts) {
            result.add(s.replace("{bettergi}", bettergi));
        }
        return List.copyOf(result);
    }

    /** 依次探测 BetterGI.exe 的常见安装位置；找不到则回退到 PATH 查找。 */
    public static String detectBetterGi() {
        String local = System.getenv("LOCALAPPDATA");
        String[] candidates = {
                "C:\\Program Files\\BetterGI\\BetterGI.exe",
                "C:\\Program Files (x86)\\BetterGI\\BetterGI.exe",
                (local == null ? "" : local + "\\Programs\\BetterGI\\BetterGI.exe")
        };
        for (String c : candidates) {
            if (c == null || c.isEmpty()) {
                continue;
            }
            try {
                if (Files.isRegularFile(Path.of(c))) {
                    return c;
                }
            } catch (Exception ignored) {
                // 非法路径，跳过
            }
        }
        return "BetterGI.exe"; // 最终回退：交给 cmd 从 PATH 查找
    }

    private static Path detectAppDir() {
        try {
            Path code = Path.of(AppConfig.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI());
            return Files.isDirectory(code)
                    ? code.toAbsolutePath()
                    : code.getParent().toAbsolutePath();
        } catch (Exception e) {
            return Path.of("").toAbsolutePath();
        }
    }

    private static String strOf(Properties p, String key, String def) {
        String v = p.getProperty(key);
        return v == null || v.isBlank() ? def : v.trim();
    }

    private static int intOf(Properties p, String key, int def) {
        try {
            return Integer.parseInt(strOf(p, key, String.valueOf(def)));
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static long longOf(Properties p, String key, long def) {
        try {
            return Long.parseLong(strOf(p, key, String.valueOf(def)));
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static List<String> listOf(Properties p, String prefix) {
        List<String> result = new ArrayList<>();
        for (int i = 0; ; i++) {
            String v = p.getProperty(prefix + "." + i);
            if (v == null) {
                break;
            }
            result.add(v);
        }
        return result;
    }

    private static List<EventEnum> eventsOf(Properties p) {
        List<EventEnum> result = new ArrayList<>();
        for (String name : listOf(p, "log.file.event")) {
            try {
                result.add(EventEnum.valueOf(name.trim()));
            } catch (IllegalArgumentException e) {
                System.err.println("忽略未知事件配置：" + name);
            }
        }
        return result;
    }

    public int getPort() {
        return port;
    }

    public String getContextPath() {
        return contextPath;
    }

    public String getPath() {
        return path;
    }

    public String getNircmdPath() {
        return nircmdPath;
    }

    public String getBettergiPath() {
        return bettergiPath;
    }

    public List<String> getStartScript() {
        return startScript;
    }

    public List<String> getEndScript() {
        return endScript;
    }

    public long getCloseSecond() {
        return closeSecond;
    }

    public List<EventEnum> getEvent() {
        return event;
    }

    public String getLogFile() {
        return logFile;
    }
}
