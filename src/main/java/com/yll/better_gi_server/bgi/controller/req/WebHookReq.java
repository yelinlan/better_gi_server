package com.yll.better_gi_server.bgi.controller.req;

/**
 * webHook 请求参数（Java 17 record，零第三方依赖）。
 *
 * <p>仅声明业务真正使用的字段；请求体中的 screenshot 等额外字段由 {@code Json.parseObject} 忽略。
 *
 * @param event     事件类型
 * @param result    执行结果
 * @param timestamp 时间戳
 * @param message   消息内容
 */
public record WebHookReq(
        String event,
        String result,
        String timestamp,
        String message) {
}
