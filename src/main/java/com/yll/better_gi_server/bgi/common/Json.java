package com.yll.better_gi_server.bgi.common;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 极简 JSON 对象解析与响应构造，零第三方依赖。
 *
 * <p>只解析顶层的 key/value，value 支持字符串、数字、布尔、null；嵌套对象/数组跳过。
 * 这足够处理 BetterGI webhook 的请求体（其中 screenshot 是很大的 base64 字符串，
 * 这里会解析但不会写进日志）。
 */
public final class Json {

    private Json() {
    }

    /** 解析 JSON 对象为 Map（value 统一为字符串）。非法内容不抛异常，返回已解析部分。 */
    public static Map<String, String> parseObject(String json) {
        Map<String, String> map = new LinkedHashMap<>();
        if (json == null) {
            return map;
        }
        Parser p = new Parser(json);
        p.ws();
        if (p.peek() != '{') {
            return map;
        }
        p.i++;
        while (p.i < p.s.length()) {
            p.ws();
            if (p.peek() == '}') {
                break;
            }
            if (p.peek() == ',') {
                p.i++;
                continue;
            }
            if (p.peek() != '"') {
                p.skipValue();
                continue;
            }
            String key = p.string();
            p.ws();
            if (p.peek() == ':') {
                p.i++;
            }
            map.put(key, p.value());
        }
        return map;
    }

    /** 构造一个简单的 JSON 对象响应，参数成对传入 key, value。 */
    public static String object(String... kv) {
        StringBuilder sb = new StringBuilder("{");
        for (int i = 0; i + 1 < kv.length; i += 2) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append('"').append(escape(kv[i])).append("\":\"").append(escape(kv[i + 1])).append('"');
        }
        return sb.append('}').toString();
    }

    private static String escape(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t");
    }

    private static final class Parser {
        final String s;
        int i;

        Parser(String s) {
            this.s = s;
        }

        char peek() {
            return i < s.length() ? s.charAt(i) : '\0';
        }

        void ws() {
            while (i < s.length() && Character.isWhitespace(s.charAt(i))) {
                i++;
            }
        }

        String string() {
            StringBuilder b = new StringBuilder();
            if (peek() != '"') {
                return "";
            }
            i++;
            while (i < s.length()) {
                char c = s.charAt(i++);
                if (c == '"') {
                    break;
                }
                if (c == '\\' && i < s.length()) {
                    char e = s.charAt(i++);
                    switch (e) {
                        case 'n' -> b.append('\n');
                        case 'r' -> b.append('\r');
                        case 't' -> b.append('\t');
                        case 'b' -> b.append('\b');
                        case 'f' -> b.append('\f');
                        case 'u' -> {
                            if (i + 4 <= s.length()) {
                                try {
                                    b.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                                    i += 4;
                                } catch (NumberFormatException ex) {
                                    b.append('u');
                                }
                            } else {
                                b.append('u');
                            }
                        }
                        default -> b.append(e);
                    }
                } else {
                    b.append(c);
                }
            }
            return b.toString();
        }

        String value() {
            ws();
            char c = peek();
            if (c == '"') {
                return string();
            }
            if (c == '{' || c == '[') {
                skipComposite();
                return "";
            }
            int start = i;
            while (i < s.length() && s.charAt(i) != ',' && s.charAt(i) != '}') {
                i++;
            }
            return s.substring(start, i).trim();
        }

        void skipValue() {
            ws();
            if (peek() == '{' || peek() == '[') {
                skipComposite();
            } else {
                while (i < s.length() && s.charAt(i) != ',' && s.charAt(i) != '}') {
                    i++;
                }
            }
        }

        void skipComposite() {
            char open = peek();
            char close = open == '{' ? '}' : ']';
            int depth = 0;
            boolean inString = false;
            boolean escaped = false;
            while (i < s.length()) {
                char c = s.charAt(i++);
                if (inString) {
                    if (escaped) {
                        escaped = false;
                    } else if (c == '\\') {
                        escaped = true;
                    } else if (c == '"') {
                        inString = false;
                    }
                    continue;
                }
                if (c == '"') {
                    inString = true;
                } else if (c == open) {
                    depth++;
                } else if (c == close) {
                    depth--;
                    if (depth == 0) {
                        break;
                    }
                }
            }
        }
    }
}
