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
 * <p>加载优先级：当前工作目录下的 config.properties（便于随 jar 一起放置、免改 jar）
 * > classpath 内置的同名文件 > 代码默认值。
 *
 * <p>Windows 路径在 properties 中需写双反斜杠，例如：
 * {@code log.file.path=C:\\Users\\Administrator\\Desktop\\auto\\}
 */
public final class AppConfig {

    private int port = 8080;
    private String contextPath = "/bgi";
    private String path = "C:\\Users\\Administrator\\Desktop\\auto\\";
    private String nircmdPath = "C:\\Users\\Administrator\\Desktop\\auto\\nircmd.exe";
    private List<String> startScript = List.of(
            "cmd /c start \"BGI-独立运行窗口\" \"C:\\Program Files\\BetterGI\\BetterGI.exe\" startOneDragon");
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
        Path external = Path.of("config.properties");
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
        c.path = strOf(props, "log.file.path", c.path);
        c.nircmdPath = strOf(props, "log.file.nircmdPath", c.nircmdPath);
        c.closeSecond = longOf(props, "log.file.closeSecond", c.closeSecond);
        c.logFile = strOf(props, "logging.file.name", c.logFile);

        List<String> start = listOf(props, "log.file.startScript");
        if (!start.isEmpty()) {
            c.startScript = List.copyOf(start);
        }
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
