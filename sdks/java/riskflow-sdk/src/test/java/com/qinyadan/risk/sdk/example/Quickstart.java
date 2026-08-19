package com.qinyadan.risk.sdk.example;

import com.qinyadan.risk.sdk.RiskFlowClient;
import java.util.Map;

public class Quickstart {
    public static void main(String[] args) {
        try (var client = new RiskFlowClient("http://localhost:8081", "key-id", "client-secret")) {
            System.out.println(
                    client.ingest(
                            RiskFlowClient.Event.of(
                                    "LOGIN", "user-1001", Map.of("success", false))));
        }
    }
}
