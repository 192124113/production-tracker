package com.indiaps.tracker;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.util.HashMap;
import java.util.Map;

/**
 * Lambda entry point. Only routing and HTTP concerns live here:
 * method + path -> service call -> status code + JSON body.
 * On AWS set the handler to com.indiaps.tracker.EntriesHandler::handleRequest
 */
public class EntriesHandler implements RequestHandler<APIGatewayProxyRequestEvent, APIGatewayProxyResponseEvent> {
    private static final Gson GSON = new Gson();
    private final EntryService service;

    /** Used by AWS Lambda. */
    public EntriesHandler() {
        this(new EntryService(new DynamoEntryRepository(DynamoClientFactory.fromEnvironment())));
    }

    /** Used by LocalServer and tests. */
    public EntriesHandler(EntryService service) { this.service = service; }

    @Override
    public APIGatewayProxyResponseEvent handleRequest(APIGatewayProxyRequestEvent req, Context ctx) {
        try {
            return route(req);
        } catch (ValidationException e) {
            return json(400, error(e.getMessage()));
        } catch (DuplicateEntryException e) {
            return json(409, error(e.getMessage()));
        } catch (NotFoundException e) {
            return json(404, error(e.getMessage()));
        } catch (JsonParseException e) {
            return json(400, error("Request body is not valid JSON with numeric hour, producedQty and rejectedQty"));
        } catch (Exception e) {
            e.printStackTrace();
            return json(500, error("Internal server error"));
        }
    }

    private APIGatewayProxyResponseEvent route(APIGatewayProxyRequestEvent req) {
        String method = req.getHttpMethod() == null ? "" : req.getHttpMethod().toUpperCase();
        String path = req.getPath() == null ? "" : req.getPath().replaceAll("/+$", "");

        if (method.equals("OPTIONS")) return response(204, null);   // CORS preflight

        if (path.equals("/entries")) {
            if (method.equals("POST")) return json(201, service.create(parse(req.getBody())));
            if (method.equals("GET")) {
                Map<String, String> q = req.getQueryStringParameters() == null
                    ? Map.of() : req.getQueryStringParameters();
                return json(200, service.list(q.get("machineId"), q.get("date")));
            }
        } else if (path.startsWith("/entries/")) {
            String id = path.substring("/entries/".length());
            if (method.equals("PUT")) return json(200, service.update(id, parse(req.getBody())));
            if (method.equals("DELETE")) { service.delete(id); return response(204, null); }
        } else {
            return json(404, error("Route not found: " + method + " " + path));
        }
        return json(405, error("Method not allowed: " + method + " " + path));
    }

    private static Entry parse(String body) {
        Entry e = GSON.fromJson(body, Entry.class);
        if (e == null) throw new ValidationException("Request body is required");
        return e;
    }

    private static Map<String, String> error(String message) { return Map.of("message", message); }

    private static APIGatewayProxyResponseEvent json(int status, Object body) {
        return response(status, GSON.toJson(body));
    }

    private static APIGatewayProxyResponseEvent response(int status, String body) {
        Map<String, String> headers = new HashMap<>();
        headers.put("Content-Type", "application/json");
        headers.put("Access-Control-Allow-Origin", "*");
        headers.put("Access-Control-Allow-Methods", "GET,POST,PUT,DELETE,OPTIONS");
        headers.put("Access-Control-Allow-Headers", "Content-Type");
        return new APIGatewayProxyResponseEvent().withStatusCode(status).withHeaders(headers).withBody(body);
    }
}
