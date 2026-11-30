package com.yll.better_gi_server.bgi.common;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * 命令执行工具，零第三方依赖。
 *
 * <p>Windows 下统一走 {@code cmd.exe /c}，正确处理含空格的路径与 start/taskkill/shutdown 等内建命令；
 * 执行前 {@code chcp 65001} 切到 UTF-8；按 UTF-8 读取子进程输出并交给 {@link AppLogger}，
 * 避免 GBK 字节直接写进 UTF-8 控制台导致乱码，同时避免管道缓冲区写满阻塞子进程。
 */
public final class CommandExecutor {

    private static final String TAG = "cmd";

    private CommandExecutor() {
    }

    /** 异步启动命令，不等待结束。 */
    public static void execute(String command) throws IOException {
        if (command == null || command.isBlank()) {
            throw new IllegalArgumentException("命令不能为空");
        }
        ProcessBuilder builder = isWindows()
                ? new ProcessBuilder("cmd.exe", "/c", "chcp 65001 >nul & " + command)
                : new ProcessBuilder("/bin/sh", "-c", command);
        builder.redirectErrorStream(true);
        pumpOutput(builder.start());
    }

    /** 用 UTF-8 读取子进程输出并写入日志（守护线程，不阻塞 JVM 退出）。 */
    private static void pumpOutput(Process process) {
        Thread pump = new Thread(() -> {
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (!line.isBlank()) {
                        AppLogger.info(TAG, line);
                    }
                }
            } catch (IOException e) {
                AppLogger.debug(TAG, "命令输出读取结束：" + e.getMessage());
            }
        }, "cmd-output-pump");
        pump.setDaemon(true);
        pump.start();
    }

    /** 静音（nircmd mutesysvolume 1）。 */
    public static void muteAudio(String nircmdPath) throws IOException {
        execute("\"" + nircmdPath + "\" mutesysvolume 1");
    }

    /** 恢复音量（nircmd mutesysvolume 0）。 */
    public static void restoreAudio(String nircmdPath) throws IOException {
        execute("\"" + nircmdPath + "\" mutesysvolume 0");
    }

    private static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase().contains("win");
    }
}
