package com.indiaps.tracker;

import static org.junit.jupiter.api.Assertions.*;

import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Checks the HTTP status codes asked for in the assignment. */
class EntriesHandlerTest {
    private EntriesHandler handler;

    @BeforeEach
    void setUp() { handler = new EntriesHandler(new EntryService(new InMemoryEntryRepository())); }

    private APIGatewayProxyResponseEvent call(String method, String path, String body, Map<String, String> q) {
        APIGatewayProxyRequestEvent r = new APIGatewayProxyRequestEvent()
            .withHttpMethod(method).withPath(path).withBody(body).withQueryStringParameters(q);
        return handler.handleRequest(r, null);
    }

    private static String body(String machine, int hour, int produced, int rejected) {
        return "{\"machineId\":\"" + machine + "\",\"shiftDate\":\"2026-12-01\",\"hour\":" + hour
            + ",\"producedQty\":" + produced + ",\"rejectedQty\":" + rejected + "}";
    }

    @Test void createReturns201() {
        assertEquals(201, call("POST", "/entries", body("IMM-01", 10, 500, 12), null).getStatusCode());
    }
    @Test void rule1Returns400WithMessage() {
        APIGatewayProxyResponseEvent res = call("POST", "/entries", body("IMM-01", 10, 5, 12), null);
        assertEquals(400, res.getStatusCode());
        assertTrue(res.getBody().contains("rejectedQty cannot be more than producedQty"));
    }
    @Test void rule2Returns400() {
        assertEquals(400, call("POST", "/entries", body("IMM-09", 10, 500, 12), null).getStatusCode());
    }
    @Test void rule3Returns409() {
        call("POST", "/entries", body("IMM-01", 10, 500, 12), null);
        assertEquals(409, call("POST", "/entries", body("IMM-01", 10, 400, 1), null).getStatusCode());
    }
    @Test void badJsonReturns400() {
        assertEquals(400, call("POST", "/entries", "{not json", null).getStatusCode());
    }
    @Test void listReturns200() {
        call("POST", "/entries", body("IMM-01", 10, 500, 12), null);
        APIGatewayProxyResponseEvent res = call("GET", "/entries", null,
            Map.of("machineId", "IMM-01", "date", "2026-12-01"));
        assertEquals(200, res.getStatusCode());
        assertTrue(res.getBody().contains("\"hour\":10"));
    }
    @Test void unknownEntryReturns404() {
        assertEquals(404, call("DELETE", "/entries/nope", null, null).getStatusCode());
    }
    @Test void preflightReturns204WithCorsHeaders() {
        APIGatewayProxyResponseEvent res = call("OPTIONS", "/entries", null, null);
        assertEquals(204, res.getStatusCode());
        assertEquals("*", res.getHeaders().get("Access-Control-Allow-Origin"));
    }
}
