package com.yll.better_gi_server.bgi.common;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 极简日志：同时输出到控制台与文件，零第三方依赖。
 * 控制台由 start.bat 的 chcp 65001 + JVM -Dfile.encoding=UTF-8 保证 UTF-8；
 * 文件固定 UTF-8 写入。
 */
public final class AppLogger {

    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static Path logFile;
    private static String level = "INFO";

    private AppLogger() {
    }

    public static void init(String file, String minLevel) {
        level = minLevel == null ? "INFO" : minLevel.toUpperCase();
        logFile = Path.of(file);
        try {
            Path parent = logFile.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
        } catch (IOException e) {
            System.err.println("初始化日志文件失败：" + e.getMessage());
        }
    }

    public static void info(String tag, String message) {
        log("INFO", tag, message);
    }

    public static void warn(String tag, String message) {
        log("WARN", tag, message);
    }

    public static void error(String tag, String message) {
        log("ERROR", tag, message);
    }

    public static void debug(String tag, String message) {
        if ("DEBUG".equals(level)) {
            log("DEBUG", tag, message);
        }
    }

    private static void log(String lv, String tag, String message) {
        String line = LocalDateTime.now().format(TS) + " " + lv + " [" + tag + "] " + message;
        System.out.println(line);
        if (logFile == null) {
            return;
        }
        try {
            Files.writeString(logFile, line + System.lineSeparator(), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ignored) {
            // 日志写入失败不应中断业务
        }
    }

    /** 把命令输出的多行文本逐行写入日志。 */
    public static void lines(String tag, String text) {
        if (text == null) {
            return;
        }
        for (String line : text.split("\\R")) {
            if (!line.isBlank()) {
                info(tag, line);
            }
        }
    }
}
