package com.indiaps.tracker;

import java.net.URI;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.DynamoDbClientBuilder;

public final class DynamoClientFactory {
    private DynamoClientFactory() {}

    /** DynamoDB local: fake keys test/test, custom endpoint. */
    public static DynamoDbClient local(String endpoint) {
        return DynamoDbClient.builder()
            .region(Region.US_EAST_1)
            .endpointOverride(URI.create(endpoint))
            .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create("test", "test")))
            .build();
    }

    /**
     * Used by the Lambda no-arg constructor. On AWS, no env var is set, so the SDK uses the
     * Lambda role and region. Set DYNAMODB_ENDPOINT to point at local DynamoDB instead.
     */
    public static DynamoDbClient fromEnvironment() {
        String endpoint = System.getenv("DYNAMODB_ENDPOINT");
        if (endpoint != null && !endpoint.isBlank()) return local(endpoint);
        DynamoDbClientBuilder b = DynamoDbClient.builder();
        return b.build();
    }
}
