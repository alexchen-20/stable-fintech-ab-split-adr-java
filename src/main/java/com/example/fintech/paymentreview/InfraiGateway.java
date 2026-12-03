package com.example.fintech.paymentreview;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.Map;

public class InfraiGateway {
    private final InfraiClient client;

    public final Flags flags;
    public final Auth auth;
    public final Logs logs;

    public InfraiGateway(InfraiClient client) {
        this.client = client;
        this.flags = new Flags();
        this.auth = new Auth();
        this.logs = new Logs();
    }

    public final class Flags {
        public JsonNode get_value(String key) {
            return client.request("GET", "/flags/get_value/" + key, null);
        }
    }

    public final class Auth {
        public final User user = new User();

        public final class User {
            public JsonNode get(String userId) {
                return client.request("GET", "/auth/user/get/" + userId, null);
            }
        }
    }

    public final class Logs {
        public JsonNode ingest(Map<String, Object> body) {
            return client.request("POST", "/logs/ingest", body);
        }
    }
}
