package com.indiaps.tracker;

import java.util.List;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

/**
 * Creates the Entries table + GSI if it does not exist (a no-op when you already committed
 * the model from NoSQL Workbench). Run main() to also load sample data.
 */
public class TableSetup {

    public static void ensureTable(DynamoDbClient ddb) {
        try {
            ddb.describeTable(DescribeTableRequest.builder().tableName(DynamoEntryRepository.TABLE).build());
            return;
        } catch (ResourceNotFoundException notFound) { /* create below */ }

        ddb.createTable(CreateTableRequest.builder()
            .tableName(DynamoEntryRepository.TABLE)
            .billingMode(BillingMode.PAY_PER_REQUEST)
            .attributeDefinitions(
                attr("machineId"), attr("shiftDateHour"), attr("entryId"))
            .keySchema(
                KeySchemaElement.builder().attributeName("machineId").keyType(KeyType.HASH).build(),
                KeySchemaElement.builder().attributeName("shiftDateHour").keyType(KeyType.RANGE).build())
            .globalSecondaryIndexes(GlobalSecondaryIndex.builder()
                .indexName(DynamoEntryRepository.ENTRY_ID_INDEX)
                .keySchema(KeySchemaElement.builder().attributeName("entryId").keyType(KeyType.HASH).build())
                .projection(Projection.builder().projectionType(ProjectionType.ALL).build())
                .build())
            .build());
        System.out.println("Created table Entries with index entryId-index");
    }

    private static AttributeDefinition attr(String name) {
        return AttributeDefinition.builder().attributeName(name).attributeType(ScalarAttributeType.S).build();
    }

    public static void main(String[] args) {
        String endpoint = System.getenv().getOrDefault("DYNAMODB_ENDPOINT", "http://localhost:8000");
        DynamoDbClient ddb = DynamoClientFactory.local(endpoint);
        ensureTable(ddb);
        EntryRepository repo = new DynamoEntryRepository(ddb);
        Object[][] rows = {
            {"a1", "IMM-01", "2026-12-01", 8, 480, 10}, {"a2", "IMM-01", "2026-12-01", 9, 500, 12},
            {"a3", "IMM-01", "2026-12-02", 8, 470, 8},  {"b1", "IMM-02", "2026-12-01", 8, 450, 5},
            {"c1", "IMM-03", "2026-12-01", 10, 520, 15}};
        for (Object[] r : rows) {
            Entry e = new Entry();
            e.entryId = (String) r[0]; e.machineId = (String) r[1]; e.shiftDate = (String) r[2];
            e.hour = (Integer) r[3]; e.producedQty = (Integer) r[4]; e.rejectedQty = (Integer) r[5];
            try { repo.create(e); } catch (DuplicateEntryException skip) { /* already seeded */ }
        }
        System.out.println("Sample data ready.");
    }
}
