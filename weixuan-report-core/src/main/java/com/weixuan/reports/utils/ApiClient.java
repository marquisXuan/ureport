package com.weixuan.reports.utils;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.codehaus.jackson.map.ObjectMapper;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

/**
 * API 数据源 HTTP 客户端。
 * - URL / 请求头 / 请求体中的 ${参数名} 用报表 URL 查询参数替换
 * - 响应 JSON（数组，或 jsonPath 指定的数组）转换为 List&lt;Map&gt;
 *
 * @author weixuan
 */
public final class ApiClient {
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Pattern PARAM = Pattern.compile("\\$\\{([^}]+)\\}");
    /** 当前服务地址，用于解析 API 数据源中的相对路径 */
    private static volatile String baseUrl;

    private ApiClient() { }

    /** 设置当前服务基础地址，应用启动时由 WebServerInitializedEvent 注入 */
    public static void setBaseUrl(String url) {
        if (url != null && url.endsWith("/")) {
            url = url.substring(0, url.length() - 1);
        }
        baseUrl = url;
    }

    private static String resolveUrl(String url) {
        if (url == null) return null;
        String trimmed = url.trim();
        if (trimmed.startsWith("/") && baseUrl != null) {
            return baseUrl + trimmed;
        }
        return trimmed;
    }

    /** 发起请求并返回可渲染的数据行 */
    @SuppressWarnings("unchecked")
    public static List<?> request(String url, String method, String contentType, String body,
                                  Map<String, String> headers, String jsonPath,
                                  Map<String, Object> parameters) throws Exception {
        if (url == null || url.trim().length() == 0) {
            throw new IllegalArgumentException("API URL 不能为空");
        }
        Map<String, Object> params = parameters == null ? new HashMap<String, Object>() : parameters;
        String realUrl = resolveUrl(replace(url, params));
        String realBody = body == null ? null : replace(body, params);

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(10000);
        factory.setReadTimeout(30000);
        RestTemplate rest = new RestTemplate(factory);

        HttpHeaders httpHeaders = new HttpHeaders();
        if (headers != null) {
            for (Map.Entry<String, String> h : headers.entrySet()) {
                String value = replace(h.getValue(), params);
                httpHeaders.add(h.getKey(), value);
            }
        }
        MediaType ct = parseContentType(contentType);
        if (ct != null) httpHeaders.setContentType(ct);
        httpHeaders.setAccept(java.util.Arrays.asList(MediaType.APPLICATION_JSON, MediaType.ALL));

        String m = (method == null || method.trim().length() == 0) ? "GET" : method.trim().toUpperCase();
        ResponseEntity<String> resp;
        if ("POST".equals(m) && isFormContentType(ct)) {
            // 表单提交：body 按 key=value&key2=value2 解析
            MultiValueMap<String, String> form = new LinkedMultiValueMap<String, String>();
            if (realBody != null) {
                for (String pair : realBody.split("&")) {
                    int i = pair.indexOf('=');
                    if (i > 0) form.add(pair.substring(0, i).trim(), decode(pair.substring(i + 1).trim()));
                }
            }
            httpHeaders.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
            resp = rest.exchange(realUrl, HttpMethod.POST, new HttpEntity<MultiValueMap<String, String>>(form, httpHeaders), String.class);
        } else {
            HttpEntity<String> entity = new HttpEntity<String>(realBody, httpHeaders);
            resp = rest.exchange(realUrl, HttpMethod.valueOf(m), entity, String.class);
        }

        String json = resp.getBody();
        if (json == null || json.trim().length() == 0) return new ArrayList<Map<String, Object>>();
        Object parsed = MAPPER.readValue(json, Object.class);
        Object target = parsed;
        if (jsonPath != null && jsonPath.trim().length() > 0) {
            target = getByPath(parsed, jsonPath.trim());
        }
        return toRows(target);
    }

    /** 替换 ${xxx} 占位符，URL 参数做 URL 编码 */
    public static String replace(String template, Map<String, Object> params) {
        if (template == null) return null;
        StringBuffer sb = new StringBuffer();
        Matcher matcher = PARAM.matcher(template);
        while (matcher.find()) {
            String key = matcher.group(1).trim();
            Object val = params.get(key);
            String text = val == null ? "" : String.valueOf(val);
            try { text = URLEncoder.encode(text, "UTF-8"); } catch (Exception ignore) { }
            matcher.appendReplacement(sb, Matcher.quoteReplacement(text));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    @SuppressWarnings("unchecked")
    private static List<?> toRows(Object obj) {
        List<Map<String, Object>> rows = new ArrayList<Map<String, Object>>();
        if (obj instanceof List) {
            for (Object item : (List<Object>) obj) {
                if (item instanceof Map) rows.add((Map<String, Object>) item);
                else {
                    Map<String, Object> m = new HashMap<String, Object>();
                    m.put("value", item);
                    rows.add(m);
                }
            }
        } else if (obj instanceof Map) {
            rows.add((Map<String, Object>) obj);
        }
        return rows;
    }

    @SuppressWarnings("unchecked")
    private static Object getByPath(Object root, String path) {
        Object cur = root;
        for (String seg : path.split("\\.")) {
            if (cur == null) return null;
            if (cur instanceof Map) {
                cur = ((Map<String, Object>) cur).get(seg);
            } else if (cur instanceof List && seg.matches("\\d+")) {
                List<Object> l = (List<Object>) cur;
                int i = Integer.parseInt(seg);
                cur = i < l.size() ? l.get(i) : null;
            } else {
                return null;
            }
        }
        return cur;
    }

    private static boolean isFormContentType(MediaType ct) {
        return ct != null && MediaType.APPLICATION_FORM_URLENCODED.includes(ct);
    }

    private static MediaType parseContentType(String value) {
        if (value == null || value.trim().length() == 0) return MediaType.APPLICATION_JSON;
        try { return MediaType.parseMediaType(value); }
        catch (Exception e) { return MediaType.APPLICATION_JSON; }
    }

    private static String decode(String s) {
        try { return java.net.URLDecoder.decode(s, "UTF-8"); }
        catch (Exception e) { return s; }
    }
}
