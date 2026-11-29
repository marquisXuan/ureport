package com.weixuan.reports.web;

import java.net.URLDecoder;
import java.util.Enumeration;
import java.util.Map;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;

import com.weixuan.reports.service.dto.ReportQuery;

/**
 * 请求参数绑定工具（Web 层唯一接触 Servlet API 的地方）
 * 把 HttpServletRequest 转成 Service 层使用的 DTO / Map，Service 层零 Servlet 依赖。
 *
 * @author weixuan
 */
public final class RequestSupport {
    private RequestSupport() { }

    /**
     * 操作人标识：集成到宿主系统时由宿主传 X-User / X-Operator / X-Username 请求头。
     * 不自建用户体系；未传时回退 system。
     */
    public static String operator(HttpServletRequest req) {
        if (req == null) return "system";
        String[] names = { "X-User", "X-Operator", "X-Username", "X-Remote-User" };
        for (String n : names) {
            String v = req.getHeader(n);
            if (v != null && v.trim().length() > 0) return v.trim();
        }
        Object attr = req.getAttribute("weixuan.operator");
        return attr == null ? "system" : String.valueOf(attr);
    }

    /** 缓存作用域：用 session id。无 session 时用固定值，保证无状态接口也可用 */
    public static String scope(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        return session != null ? session.getId() : "__stateless__";
    }

    /** 从请求构造框架参数 DTO */
    public static ReportQuery query(HttpServletRequest req) {
        ReportQuery q = new ReportQuery();
        q.setFile(req.getParameter("_u"));
        q.setPageIndex(req.getParameter("_i"));
        q.setFileName(req.getParameter("_n"));
        q.setToolbar(req.getParameter("_t"));
        q.setPaper(req.getParameter("_paper"));
        q.setKey(req.getParameter("_key"));
        q.setChartId(req.getParameter("_chartId"));
        q.setBase64Data(req.getParameter("_base64Data"));
        q.setWidth(req.getParameter("_width"));
        q.setHeight(req.getParameter("_height"));
        q.setTitle(req.getParameter("_title"));
        return q;
    }

    /**
     * 构造传给报表引擎的业务参数 Map
     * 对齐 BaseServletAction.buildParameters：跳过 _ 开头，值做两次 UTF-8 解码
     */
    public static Map<String, Object> parameters(HttpServletRequest req, ReportQuery q) {
        Map<String, Object> params = q.getParameters();
        Enumeration<String> names = req.getParameterNames();
        while (names.hasMoreElements()) {
            String name = names.nextElement();
            if (name.startsWith("_")) continue;
            String value = req.getParameter(name);
            params.put(name, decodeTwice(value));
        }
        return params;
    }

    private static String decodeTwice(String text) {
        if (text == null) return null;
        try {
            return URLDecoder.decode(URLDecoder.decode(text, "UTF-8"), "UTF-8");
        } catch (Exception e) {
            return text;
        }
    }
}
