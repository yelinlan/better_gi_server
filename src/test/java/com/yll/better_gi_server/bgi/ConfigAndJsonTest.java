package com.yll.better_gi_server.bgi;

import com.yll.better_gi_server.bgi.common.Json;
import com.yll.better_gi_server.bgi.config.AppConfig;
import com.yll.better_gi_server.bgi.controller.enums.EventEnum;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 验证零依赖架构下的配置加载与 JSON 解析。
 */
class ConfigAndJsonTest {

    @Test
    void shouldBindConfigurationProperties() {
        Properties props = new Properties();
        props.setProperty("server.port", "9090");
        props.setProperty("server.context-path", "/hook");
        props.setProperty("log.file.path", "D:\\tmp\\");
        props.setProperty("log.file.nircmdPath", "D:\\tools\\nircmd.exe");
        props.setProperty("log.file.startScript.0", "cmd /c echo start");
        props.setProperty("log.file.endScript.0", "echo end1");
        props.setProperty("log.file.endScript.1", "echo end2");
        props.setProperty("log.file.closeSecond", "5");
        props.setProperty("log.file.event.0", "DRAGON_END");
        props.setProperty("log.file.event.1", "DOMAIN_END");

        AppConfig config = AppConfig.from(props);

        assertEquals(9090, config.getPort());
        assertEquals("/hook", config.getContextPath());
        assertEquals("D:\\tmp\\", config.getPath());
        assertEquals("D:\\tools\\nircmd.exe", config.getNircmdPath());
        assertEquals(List.of("cmd /c echo start"), config.getStartScript());
        assertEquals(List.of("echo end1", "echo end2"), config.getEndScript());
        assertEquals(5L, config.getCloseSecond());
        assertEquals(List.of(EventEnum.DRAGON_END, EventEnum.DOMAIN_END), config.getEvent());
    }

    @Test
    void shouldKeepDefaultsWhenPropertiesMissing() {
        AppConfig config = AppConfig.from(new Properties());
        assertTrue(config.getCloseSecond() > 0);
        assertEquals("C:\\Users\\Administrator\\Desktop\\auto\\nircmd.exe", config.getNircmdPath());
        assertEquals(List.of(EventEnum.DRAGON_END), config.getEvent());
        assertTrue(config.getStartScript().get(0).contains("BetterGI.exe"));
    }

    @Test
    void shouldParseWebhookJsonIgnoringExtraFields() {
        // 模拟真实回调：带 screenshot(base64) 等额外字段，应被忽略
        String json = """
                {"event":"dragon.end","result":"0","timestamp":"2026-11-30","message":"done","screenshot":"base64...","unknown":"x"}
                """;
        Map<String, String> fields = Json.parseObject(json);
        assertEquals("dragon.end", fields.get("event"));
        assertEquals("0", fields.get("result"));
        assertEquals("done", fields.get("message"));
        assertEquals("2026-11-30", fields.get("timestamp"));
    }

    @Test
    void shouldHandleEscapesAndNumbersInJson() {
        String json = "{\"event\":\"task.error\",\"message\":\"a \\\"quote\\\" and \\n newline\",\"result\":1}";
        Map<String, String> fields = Json.parseObject(json);
        assertEquals("task.error", fields.get("event"));
        assertEquals("a \"quote\" and \n newline", fields.get("message"));
        assertEquals("1", fields.get("result"));
    }

    @Test
    void shouldBuildResponseJson() {
        assertEquals("{\"status\":\"ok\"}", Json.object("status", "ok"));
        assertEquals("{\"status\":\"failed\",\"action\":\"shutdown-scheduled\"}",
                Json.object("status", "failed", "action", "shutdown-scheduled"));
    }
}
