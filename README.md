# Machine Production Tracker

Records hourly production counts for three machines (IMM-01, IMM-02, IMM-03).
Angular 11 screen -> local HTTP server -> Java Lambda handler -> DynamoDB (local).

## How to run

### Software needed
- Java 17 (11 also works if you change the two version lines in `backend/pom.xml`) and Maven 3.8+
- Node.js 14 (Angular 11 is old; on Node 17+ run `export NODE_OPTIONS=--openssl-legacy-provider` (bash) or `$env:NODE_OPTIONS="--openssl-legacy-provider"` first)
- NoSQL Workbench for DynamoDB (it ships DynamoDB local)

### Steps
1. **Start DynamoDB local.** NoSQL Workbench -> Operation builder -> Add connection -> DynamoDB local -> turn it on (port 8000).
2. **Create the table.** Either open `db/entriesmodel.json` in NoSQL Workbench (Data modeler -> Import data model), then Visualizer -> Commit to Amazon DynamoDB (local connection). Or skip this: the backend creates the table and index on startup if they are missing. To also load 5 sample rows run `mvn compile exec:java -Dexec.mainClass=com.indiaps.tracker.TableSetup` in `backend/`.
3. **Run the API** (port 8080):
   ```
   cd backend
   mvn compile exec:java
   ```
4. **Run the tests:** `cd backend && mvn test`
5. **Run the frontend** (port 4200):
   ```
   cd frontend
   npm install
   npm start
   ```
   Open http://localhost:4200

Environment variables (optional): `DYNAMODB_ENDPOINT` (default `http://localhost:8000`), `PORT` (default `8080`).

Quick API check:
```
curl -X POST localhost:8080/entries -d '{"machineId":"IMM-01","shiftDate":"2026-12-01","hour":10,"producedQty":500,"rejectedQty":12}'
curl "localhost:8080/entries?machineId=IMM-01&date=2026-12-01"
```

## Table and index design

**Table `Entries`**: partition key `machineId` (S), sort key `shiftDateHour` (S), for example `2026-12-01#08`.
**Index `entryId-index`** (GSI): partition key `entryId` (S), projection ALL.

| Need | Table or index | Key condition |
|---|---|---|
| 1. List entries for a machine on a date | Table `Entries` (Query) | `machineId = :m AND begins_with(shiftDateHour, "2026-12-01#")` |
| 2. Find one entry by entryId | GSI `entryId-index` (Query) | `entryId = :id` |
| 3. Stop a duplicate machine + date + hour | Table primary key | `PutItem` with `attribute_not_exists(machineId)` |

Why these keys:
- **machineId as partition key**: every screen request is for one machine, so one partition answers it.
- **Sort key `date#hour`**: machine + date + hour becomes the unique primary key, so DynamoDB itself rejects duplicates (rule 3). The same sort key also lets `begins_with` list one date (need 1). The hour is zero padded (`08`) so results come back in hour order.
- **GSI on entryId**: PUT and DELETE only receive an entryId. A GSI cannot enforce uniqueness, so it is used only for lookup. The item found there gives the real primary key for the update or delete.
- No `Scan` anywhere.

Design decision: PUT changes only `producedQty` and `rejectedQty`. Machine, date and hour are part of the primary key, so changing them would be a delete plus a create.

## How it works

1. In the Angular screen the user picks a machine and a date. `EntryService` (HttpClient) calls the API, and the component renders the table.
2. `LocalServer` (Java `HttpServer`) receives the request, builds an `APIGatewayProxyRequestEvent` and calls `EntriesHandler.handleRequest`. On AWS, API Gateway does this step; the handler is unchanged.
3. `EntriesHandler` only routes by method and path, converts the JSON body, and maps exceptions to status codes: `ValidationException` 400, `DuplicateEntryException` 409, `NotFoundException` 404.
4. `EntryService` holds the rules: rejected <= produced, machine must be one of three, hour 0 to 23. It depends on the `EntryRepository` interface, so JUnit tests use an in-memory fake.
5. `DynamoEntryRepository` talks to DynamoDB with AWS SDK v2 (Query, conditional PutItem, UpdateItem, DeleteItem). A `ConditionalCheckFailedException` becomes the 409.
6. The backend error message is shown in a banner on the screen.

CORS: every response carries `Access-Control-Allow-*` headers and `OPTIONS` returns 204, so the browser preflight from port 4200 to 8080 passes.

Deploy to AWS later: `mvn package` builds a fat jar. Create a Lambda with handler `com.indiaps.tracker.EntriesHandler::handleRequest`, put API Gateway in front, create the same table, and set `apiUrl` in `frontend/src/environments/environment.prod.ts`.

## How you used AI

**Tool:** Claude (chat assistant), used to walk through running, testing and packaging the project.

**Prompts (roughly):**
1. "Run me through everything from step one, each step and each process", to start DynamoDB local, run the API, test it with curl and start the Angular app.
2. "I can't add entryId to the GSI partition key", while recreating the Entries table and entryId-index in NoSQL Workbench.
3. "Where do I find the export option?", to save the model JSON into db/.

**One place I changed the AI's answer:** I was told to add the entryId attribute in Workbench's attribute definitions and then pick it as the GSI partition key. The form kept refusing and reset my table, so I did not keep fighting it. Instead I imported a ready-made model JSON containing the same Entries table, the entryId-index GSI and sample items, and kept that file as db/entriesmodel.json. I also found that Workbench's Commit fails with ResourceInUseException because the API's TableSetup had already created the table, so I kept the table created by TableSetup and documented the message.

**One AI suggestion that turned out wrong:** I was told an empty Produced quantity field might not be validated. I tested it, and it was only Angular showing the message after the field is touched, so no code change was needed.

## Not finished

- Rule 3 is enforced by a DynamoDB condition expression. The unit tests use a fake repository that mimics it, so they do not prove DynamoDB's behaviour. I checked it manually against DynamoDB local. There is no automated integration test.
- Rule 1 is checked on the backend only, so the backend's message appears on screen.
- Editing machine, date or hour is not supported (see design decision).
