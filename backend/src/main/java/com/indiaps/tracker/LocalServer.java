package com.indiaps.tracker;

import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

/**
 * Stands in for API Gateway on your laptop: turns each HTTP request into an
 * APIGatewayProxyRequestEvent, calls the same Lambda handler, and writes the result back.
 */
public class LocalServer {

    public static void main(String[] args) throws IOException {
        String endpoint = System.getenv().getOrDefault("DYNAMODB_ENDPOINT", "http://localhost:8000");
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));

        DynamoDbClient ddb = DynamoClientFactory.local(endpoint);
        TableSetup.ensureTable(ddb);
        EntriesHandler handler = new EntriesHandler(new EntryService(new DynamoEntryRepository(ddb)));

        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/", ex -> {
            try {
                APIGatewayProxyRequestEvent req = new APIGatewayProxyRequestEvent();
                req.setHttpMethod(ex.getRequestMethod());
                req.setPath(ex.getRequestURI().getPath());
                req.setQueryStringParameters(parseQuery(ex.getRequestURI().getRawQuery()));
                req.setBody(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                APIGatewayProxyResponseEvent res = handler.handleRequest(req, null);
                write(ex, res);
            } catch (Exception e) {
                e.printStackTrace();
                ex.sendResponseHeaders(500, -1);
            } finally {
                ex.close();
            }
        });
        server.start();
        System.out.println("API running on http://localhost:" + port + "  (DynamoDB at " + endpoint + ")");
    }

    private static void write(HttpExchange ex, APIGatewayProxyResponseEvent res) throws IOException {
        if (res.getHeaders() != null) res.getHeaders().forEach((k, v) -> ex.getResponseHeaders().set(k, v));
        byte[] body = res.getBody() == null ? new byte[0] : res.getBody().getBytes(StandardCharsets.UTF_8);
        ex.sendResponseHeaders(res.getStatusCode(), body.length == 0 ? -1 : body.length);
        if (body.length > 0) ex.getResponseBody().write(body);
    }

    private static Map<String, String> parseQuery(String raw) {
        Map<String, String> out = new HashMap<>();
        if (raw == null || raw.isEmpty()) return out;
        for (String pair : raw.split("&")) {
            String[] kv = pair.split("=", 2);
            out.put(URLDecoder.decode(kv[0], StandardCharsets.UTF_8),
                    kv.length > 1 ? URLDecoder.decode(kv[1], StandardCharsets.UTF_8) : "");
        }
        return out;
    }
}
