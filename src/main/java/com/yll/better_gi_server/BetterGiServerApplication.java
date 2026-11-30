package com.yll.better_gi_server;

import com.sun.net.httpserver.HttpServer;
import com.yll.better_gi_server.bgi.common.AppLogger;
import com.yll.better_gi_server.bgi.config.AppConfig;
import com.yll.better_gi_server.bgi.controller.BgiWebHookController;
import com.yll.better_gi_server.bgi.init.Init;

import java.net.InetSocketAddress;
import java.util.concurrent.Executors;

/**
 * BetterGI 一条龙收尾服务。
 *
 * <p>基于 JDK 内置 HttpServer（com.sun.net.httpserver），零第三方依赖，
 * 目标字节码 Java 17。行为与原 Spring Boot 版本完全一致。
 */
public final class BetterGiServerApplication {

    private static final String TAG = "main";

    public static void main(String[] args) throws Exception {
        AppConfig config = AppConfig.load();
        AppLogger.init(config.getLogFile(), "INFO");

        // 启动初始化：静音 + 拉起 BetterGI；若今日已执行则退出
        boolean keepRunning = new Init(config).run();
        if (!keepRunning) {
            System.exit(0);
            return;
        }

        HttpServer server = HttpServer.create(
                new InetSocketAddress(config.getPort()), 0);
        server.createContext(config.getContextPath() + "/shutdown",
                new BgiWebHookController(config));
        server.setExecutor(Executors.newFixedThreadPool(4));
        server.start();

        AppLogger.info(TAG, "服务已启动：" + config.getContextPath() + "/shutdown");

        // 阻塞主线程，保持服务运行
        Thread.currentThread().join();
    }
}
