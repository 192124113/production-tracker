package com.indiaps.tracker;

import java.util.*;
import java.util.stream.Collectors;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

/**
 * Table  Entries : PK machineId, SK shiftDateHour ("2026-12-01#08")
 * GSI    entryId-index : PK entryId
 * Never uses Scan.
 */
public class DynamoEntryRepository implements EntryRepository {
    public static final String TABLE = "Entries";
    public static final String ENTRY_ID_INDEX = "entryId-index";
    private final DynamoDbClient ddb;

    public DynamoEntryRepository(DynamoDbClient ddb) { this.ddb = ddb; }

    static String sortKey(String date, int hour) { return date + "#" + String.format("%02d", hour); }
    private static AttributeValue s(String v) { return AttributeValue.builder().s(v).build(); }
    private static AttributeValue n(int v) { return AttributeValue.builder().n(String.valueOf(v)).build(); }

    @Override
    public void create(Entry e) {
        Map<String, AttributeValue> item = new HashMap<>();
        item.put("machineId", s(e.machineId));
        item.put("shiftDateHour", s(sortKey(e.shiftDate, e.hour)));
        item.put("entryId", s(e.entryId));
        item.put("shiftDate", s(e.shiftDate));
        item.put("hour", n(e.hour));
        item.put("producedQty", n(e.producedQty));
        item.put("rejectedQty", n(e.rejectedQty));
        try {
            ddb.putItem(PutItemRequest.builder()
                .tableName(TABLE)
                .item(item)
                // Succeeds only if no item with this exact primary key (machine + date#hour) exists.
                .conditionExpression("attribute_not_exists(machineId)")
                .build());
        } catch (ConditionalCheckFailedException ex) {
            throw new DuplicateEntryException("An entry already exists for " + e.machineId
                + " on " + e.shiftDate + " at hour " + e.hour);
        }
    }

    @Override
    public List<Entry> listByMachineAndDate(String machineId, String date) {
        QueryRequest req = QueryRequest.builder()
            .tableName(TABLE)
            .keyConditionExpression("machineId = :m AND begins_with(shiftDateHour, :d)")
            .expressionAttributeValues(Map.of(":m", s(machineId), ":d", s(date + "#")))
            .build();
        return ddb.queryPaginator(req).items().stream()
            .map(DynamoEntryRepository::fromItem)
            .collect(Collectors.toList());   // already in hour order: the sort key is zero-padded
    }

    @Override
    public Optional<Entry> findById(String entryId) {
        QueryResponse res = ddb.query(QueryRequest.builder()
            .tableName(TABLE)
            .indexName(ENTRY_ID_INDEX)
            .keyConditionExpression("entryId = :id")
            .expressionAttributeValues(Map.of(":id", s(entryId)))
            .limit(1)
            .build());
        return res.items().stream().findFirst().map(DynamoEntryRepository::fromItem);
    }

    @Override
    public void updateQuantities(Entry e) {
        try {
            ddb.updateItem(UpdateItemRequest.builder()
                .tableName(TABLE)
                .key(keyOf(e))
                .updateExpression("SET producedQty = :p, rejectedQty = :r")
                .conditionExpression("attribute_exists(machineId)")
                .expressionAttributeValues(Map.of(":p", n(e.producedQty), ":r", n(e.rejectedQty)))
                .build());
        } catch (ConditionalCheckFailedException ex) {
            throw new NotFoundException("Entry not found: " + e.entryId);
        }
    }

    @Override
    public void delete(Entry e) {
        ddb.deleteItem(DeleteItemRequest.builder().tableName(TABLE).key(keyOf(e)).build());
    }

    private static Map<String, AttributeValue> keyOf(Entry e) {
        return Map.of("machineId", s(e.machineId), "shiftDateHour", s(sortKey(e.shiftDate, e.hour)));
    }

    private static Entry fromItem(Map<String, AttributeValue> i) {
        Entry e = new Entry();
        e.entryId = i.get("entryId").s();
        e.machineId = i.get("machineId").s();
        e.shiftDate = i.get("shiftDate").s();
        e.hour = Integer.valueOf(i.get("hour").n());
        e.producedQty = Integer.valueOf(i.get("producedQty").n());
        e.rejectedQty = Integer.valueOf(i.get("rejectedQty").n());
        return e;
    }
}
