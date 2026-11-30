package com.yll.better_gi_server.bgi.controller;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.yll.better_gi_server.bgi.common.AppLogger;
import com.yll.better_gi_server.bgi.common.CommandExecutor;
import com.yll.better_gi_server.bgi.common.Json;
import com.yll.better_gi_server.bgi.config.AppConfig;
import com.yll.better_gi_server.bgi.controller.enums.EventEnum;
import com.yll.better_gi_server.bgi.controller.req.WebHookReq;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * webHook 接口：POST {contextPath}/shutdown。行为与原 Spring Boot 版本完全一致。
 */
public class BgiWebHookController implements HttpHandler {

    private static final String TAG = "webhook";
    private static final long BGI_CLOSE_WAIT_MS = 3000L;
    private static final int MAX_LOG_MESSAGE_LENGTH = 300;

    private final AppConfig config;

    public BgiWebHookController(AppConfig config) {
        this.config = config;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                respond(exchange, 405, Json.object("status", "method-not-allowed"));
                return;
            }
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            String response = shutdown(body);
            respond(exchange, 200, response);
        } catch (Exception e) {
            AppLogger.error(TAG, "处理 webhook 异常：" + e.getMessage());
            try {
                respond(exchange, 500, Json.object("status", "error"));
            } catch (IOException ignored) {
                // 连接已断开时忽略
            }
        } finally {
            exchange.close();
        }
    }

    private String shutdown(String body) throws IOException, InterruptedException {
        Map<String, String> fields = Json.parseObject(body);
        WebHookReq req = new WebHookReq(
                fields.get("event"),
                fields.get("result"),
                fields.get("timestamp"),
                fields.get("message"));

        String event = req.event();
        EventEnum eventEnum = EventEnum.getByCode(event);

        // 不再把整包 JSON（含 base64 截图）写进日志，避免日志文件膨胀
        AppLogger.info(TAG, "收到 webhook：event=" + event
                + ", result=" + req.result()
                + ", timestamp=" + req.timestamp()
                + ", message=" + abbreviate(req.message()));

        if (eventEnum == null) {
            AppLogger.warn(TAG, "收到未知事件：" + event);
        }

        boolean failed = !"0".equals(req.result()) || (event != null && event.contains("error"));
        if (failed) {
            AppLogger.error(TAG, "【" + (eventEnum != null ? eventEnum.getDescription() : event)
                    + "】收到失败事件，执行收尾脚本");
            finish();
            return Json.object("status", "failed", "action", "shutdown-scheduled");
        }

        if (eventEnum != null) {
            int index = EventEnum.indexOf(event, config.getEvent());
            if (index == config.getEvent().size() - 1) {
                AppLogger.info(TAG, config.getEvent().get(index).getDescription() + " 执行完毕，执行收尾脚本");
                finish();
                return Json.object("status", "completed", "action", "shutdown-scheduled");
            }
            if (index >= 0) {
                AppLogger.info(TAG, "【" + config.getEvent().get(index).getDescription() + "】执行完毕");
            }
        }
        return Json.object("status", "ok");
    }

    /** 执行全部收尾脚本，恢复音量，并监听取消关机。 */
    private void finish() throws IOException, InterruptedException {
        for (String script : config.getEndScript()) {
            AppLogger.info(TAG, "执行收尾脚本：" + script);
            CommandExecutor.execute(script);
        }
        Thread.sleep(BGI_CLOSE_WAIT_MS);
        CommandExecutor.restoreAudio(config.getNircmdPath());
        startCancelListener();
    }

    /**
     * 监听控制台输入以取消关机，守护线程不阻塞 JVM 退出。
     * 无控制台（EOF）时不做任何操作，避免误取消关机。
     */
    private void startCancelListener() {
        Thread thread = new Thread(() -> {
            try {
                AppLogger.info(TAG, "按任意键取消关机（也可运行 cancel.bat）");
                if (System.in.read() != -1) {
                    CommandExecutor.execute("shutdown /a");
                    AppLogger.info(TAG, "已取消关机，" + config.getCloseSecond() + " 秒后退出应用");
                    Thread.sleep(config.getCloseSecond() * 1000);
                    System.exit(0);
                }
            } catch (IOException e) {
                AppLogger.debug(TAG, "取消关机监听结束：" + e.getMessage());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, "shutdown-cancel-listener");
        thread.setDaemon(true);
        thread.start();
    }

    private static void respond(HttpExchange exchange, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }

    private static String abbreviate(String text) {
        if (text == null) {
            return "";
        }
        return text.length() <= MAX_LOG_MESSAGE_LENGTH
                ? text
                : text.substring(0, MAX_LOG_MESSAGE_LENGTH) + "...（共 " + text.length() + " 字符）";
    }
}
