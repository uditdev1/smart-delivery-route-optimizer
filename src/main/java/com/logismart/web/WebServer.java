package com.logismart.web;

import com.logismart.service.DeliveryService;
import com.logismart.service.PlannerConfig;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Executors;

/**
 * Small HTTP server using the JDK's built-in com.sun.net.httpserver (no framework needed).
 * It only moves data between the browser and DeliveryService.
 *
 *   GET /health          liveness check for containers
 *   GET /api/summary     data summary, validation issues and baseline KPIs
 *   GET /api/optimize    runs the planner (query parameters = controls)
 *   GET /                the web page
 */
public final class WebServer {

    private final DeliveryService service;
    private final int port;

    public WebServer(DeliveryService service, int port) {
        this.service = service;
        this.port = port;
    }

    public HttpServer start() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/health", new HttpHandler() {
            @Override
            public void handle(HttpExchange ex) throws IOException {
                Map<String, Object> m = new LinkedHashMap<String, Object>();
                m.put("status", "UP");
                sendJson(ex, 200, m);
            }
        });
        server.createContext("/api/summary", new HttpHandler() {
            @Override
            public void handle(HttpExchange ex) throws IOException {
                sendJson(ex, 200, ApiMapper.summary(service));
            }
        });
        server.createContext("/api/optimize", new HttpHandler() {
            @Override
            public void handle(HttpExchange ex) throws IOException {
                try {
                    PlannerConfig cfg = readConfig(ex.getRequestURI().getRawQuery());
                    sendJson(ex, 200, ApiMapper.optimize(service, cfg));
                } catch (IllegalArgumentException e) {
                    Map<String, Object> err = new LinkedHashMap<String, Object>();
                    err.put("error", e.getMessage());
                    sendJson(ex, 400, err);
                }
            }
        });
        server.createContext("/", new HttpHandler() {
            @Override
            public void handle(HttpExchange ex) throws IOException {
                serveStatic(ex);
            }
        });
        server.setExecutor(Executors.newFixedThreadPool(4));
        server.start();
        System.out.println("Smart Delivery Optimizer running on http://localhost:" + port);
        return server;
    }

    // ------------------------------------------------------------------ input handling

    /** Reads and checks the control values. Bad values give a clear message (HTTP 400). */
    static PlannerConfig readConfig(String query) {
        Map<String, String> q = parseQuery(query);
        PlannerConfig cfg = new PlannerConfig();
        cfg.speedKmph = number(q, "speed", cfg.speedKmph, 5, 80);
        cfg.localHopKm = number(q, "localHop", cfg.localHopKm, 0, 20);
        cfg.maxDays = (int) number(q, "maxDays", cfg.maxDays, 1, 60);
        cfg.usePriority = bool(q, "priority", cfg.usePriority);
        cfg.multiDrop = bool(q, "multiDrop", cfg.multiDrop);
        cfg.allowLargerVehicle = bool(q, "allowLarger", cfg.allowLargerVehicle);
        return cfg;
    }

    private static double number(Map<String, String> q, String name, double def, double min, double max) {
        String raw = q.get(name);
        if (raw == null || raw.isEmpty()) return def;
        double v;
        try {
            v = Double.parseDouble(raw);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("'" + name + "' must be a number, but got '" + raw + "'");
        }
        if (v < min || v > max) {
            throw new IllegalArgumentException("'" + name + "' must be between " + min + " and " + max);
        }
        return v;
    }

    private static boolean bool(Map<String, String> q, String name, boolean def) {
        String raw = q.get(name);
        if (raw == null || raw.isEmpty()) return def;
        if ("true".equalsIgnoreCase(raw)) return true;
        if ("false".equalsIgnoreCase(raw)) return false;
        throw new IllegalArgumentException("'" + name + "' must be true or false");
    }

    private static Map<String, String> parseQuery(String query) {
        Map<String, String> map = new HashMap<String, String>();
        if (query == null) return map;
        for (String pair : query.split("&")) {
            int eq = pair.indexOf('=');
            if (eq > 0) map.put(pair.substring(0, eq), pair.substring(eq + 1));
        }
        return map;
    }

    // ------------------------------------------------------------------ output helpers

    private static void sendJson(HttpExchange ex, int status, Object body) throws IOException {
        byte[] bytes = Json.write(body).getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ex.sendResponseHeaders(status, bytes.length);
        OutputStream os = ex.getResponseBody();
        try {
            os.write(bytes);
        } finally {
            os.close();
        }
    }

    private static void serveStatic(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        if ("/".equals(path)) path = "/index.html";
        String type;
        if (path.equals("/index.html")) type = "text/html; charset=utf-8";
        else if (path.equals("/app.js")) type = "application/javascript; charset=utf-8";
        else if (path.equals("/style.css")) type = "text/css; charset=utf-8";
        else {
            byte[] msg = "Not found".getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(404, msg.length);
            ex.getResponseBody().write(msg);
            ex.close();
            return;
        }
        InputStream in = WebServer.class.getResourceAsStream("/web" + path);
        if (in == null) {
            ex.sendResponseHeaders(404, -1);
            ex.close();
            return;
        }
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        byte[] chunk = new byte[4096];
        int n;
        while ((n = in.read(chunk)) > 0) buf.write(chunk, 0, n);
        in.close();
        byte[] bytes = buf.toByteArray();
        ex.getResponseHeaders().set("Content-Type", type);
        ex.sendResponseHeaders(200, bytes.length);
        OutputStream os = ex.getResponseBody();
        try {
            os.write(bytes);
        } finally {
            os.close();
        }
    }
}
