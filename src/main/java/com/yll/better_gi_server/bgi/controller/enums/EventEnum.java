package com.yll.better_gi_server.bgi.controller.enums;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 事件枚举。
 */
public enum EventEnum {
    NOTIFY_TEST("notify.test", "测试通知"),
    DOMAIN_REWARD("domain.reward", "自动秘境奖励"),
    DOMAIN_START("domain.start", "自动秘境启动"),
    DOMAIN_END("domain.end", "自动秘境结束"),
    DOMAIN_RETRY("domain.retry", "自动秘境重试"),
    TASK_CANCEL("task.cancel", "任务启动"),
    TASK_ERROR("task.error", "任务错误"),
    GROUP_START("group.start", "配置组启动"),
    GROUP_END("group.end", "配置组结束"),
    DRAGON_START("dragon.start", "一条龙启动"),
    DRAGON_END("dragon.end", "一条龙结束"),
    TCG_START("tcg.start", "七圣召唤启动"),
    TCG_END("tcg.end", "七圣召唤结束"),
    ALBUM_START("album.start", "自动音游专辑启动"),
    ALBUM_END("album.end", "自动音游专辑结束"),
    ALBUM_ERROR("album.error", "自动音游专辑错误"),
    DAILY_REWARD("daily.reward", "检查到每日奖励未领取，请手动查看！");

    private static final Map<String, EventEnum> CODE_MAP = Arrays.stream(values())
            .collect(Collectors.toUnmodifiableMap(EventEnum::getCode, Function.identity()));

    private final String code;
    private final String description;

    EventEnum(String code, String description) {
        this.code = code;
        this.description = description;
    }

    public String getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }

    /**
     * O(1) 查找事件，替代原来的线性遍历。
     */
    public static EventEnum getByCode(String code) {
        return code == null ? null : CODE_MAP.get(code);
    }

    /**
     * 返回 code 在事件列表中的位置，不存在返回 -1。
     */
    public static int indexOf(String code, List<EventEnum> events) {
        if (code == null || events == null) {
            return -1;
        }
        for (int i = 0; i < events.size(); i++) {
            if (code.equals(events.get(i).getCode())) {
                return i;
            }
        }
        return -1;
    }
}
