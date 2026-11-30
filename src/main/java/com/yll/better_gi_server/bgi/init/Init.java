package com.yll.better_gi_server.bgi.init;

import com.yll.better_gi_server.bgi.common.AppLogger;
import com.yll.better_gi_server.bgi.common.CommandExecutor;
import com.yll.better_gi_server.bgi.config.AppConfig;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * 启动时初始化：清理昨日日志、静音、拉起 BetterGI 一条龙。
 * 行为与原 Spring Boot 的 CommandLineRunner 版本一致。
 */
public final class Init {

    private static final String TAG = "init";
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final AppConfig config;

    public Init(AppConfig config) {
        this.config = config;
    }

    /** 返回值：true=今日任务首次启动（需继续起服务）；false=今日已执行（调用方应退出）。 */
    public boolean run() throws Exception {
        AppLogger.info(TAG, "【better gi】回调接口是：http://localhost:" + config.getPort()
                + config.getContextPath() + "/shutdown");

        AppLogger.info(TAG, "BetterGI 路径：" + config.getBettergiPath());

        Path logDir = Path.of(config.getPath());
        Files.createDirectories(logDir);

        LocalDate today = LocalDate.now();
        Files.deleteIfExists(logDir.resolve(DATE_FORMATTER.format(today.minusDays(1)) + ".log"));

        Path todayLog = logDir.resolve(DATE_FORMATTER.format(today) + ".log");
        if (Files.notExists(todayLog)) {
            Files.createFile(todayLog);
            CommandExecutor.muteAudio(config.getNircmdPath());
            startBetterGi();
            return true;
        }

        CommandExecutor.restoreAudio(config.getNircmdPath());
        AppLogger.info(TAG, "文件 " + todayLog + " 已存在（今日任务已经执行）");
        AppLogger.info(TAG, config.getCloseSecond() + " 秒后，将自动关闭窗口");
        Thread.sleep(config.getCloseSecond() * 1000);
        return false;
    }

    /** 启动 BetterGI，逐条执行 startScript。 */
    private void startBetterGi() {
        Thread thread = new Thread(() -> {
            for (String script : config.getStartScript()) {
                AppLogger.info(TAG, "启动 BGI 一条龙程序：" + script);
                try {
                    CommandExecutor.execute(script);
                } catch (IOException e) {
                    AppLogger.error(TAG, "启动 BGI 失败：" + script + " —— " + e.getMessage());
                }
            }
        }, "bettergi-starter");
        thread.setDaemon(true);
        thread.start();
    }
}
