# CivicPulse — Part 1 backend

Complete Java 21 / Spring Boot 3.5.16 / MongoDB backend. Start with `mvn spring-boot:run` from this directory while MongoDB 7+ is running. The application creates its indexes at startup and requires a reachable database. No login, password, session or CSRF token is required.

```powershell
# Windows development
$env:JAVA_HOME = 'C:\Program Files\Eclipse Adoptium\jdk-21.0.13.9-hotspot'
$env:MONGODB_URI = 'mongodb://127.0.0.1:27017/civicpulse'
$env:UPLOAD_DIR = "$PWD/uploads"
mvn spring-boot:run
```

```bash
# Ubuntu development (from backend/)
export MONGODB_URI=mongodb://127.0.0.1:27017/civicpulse
export UPLOAD_DIR="$PWD/uploads"
mvn spring-boot:run
```

Production directory default: `app.upload.dir=/var/lib/civicpulse/uploads`, overridden by `UPLOAD_DIR`. The backend listens on `127.0.0.1:8080` by default. `SERVER_ADDRESS` overrides this. Multipart files are limited to 5 MiB, multipart requests to 6 MiB. Actual JPEG/PNG images are decoded, capped at 16 megapixels and re-encoded as PNG with generated UUID names. URLs have the form `/uploads/<filename>.png`. Spring serves uploads locally; the supplied Nginx configuration serves the same directory on EC2.

## Actor context

Send `X-User-Id` and `X-User-Role` on every mutation and on `GET /api/users/me`. Roles are exactly `CITIZEN`, `FIXER`, `WARD_ADMIN`. IDs accept 1–80 ASCII letters, digits, dots, underscores or hyphens. On first use, the actor helper creates the user document with zero scores. Later requests with a different role for that ID return 403. Public reads need no headers.

These headers are caller assertions for Postman/curl development or a trusted gateway, not verified identity. An internet-facing deployment must validate identity upstream and replace caller-supplied headers. The header-only contract does not establish actual neighborhood residency. The bundled React frontend uses this header contract through its Choose actor screen. See ../RUN-IN-STS.md for running both applications.

Create a ward before reporting. The creating `WARD_ADMIN` becomes its assigned administrator. A different administrator cannot approve that ward's fixes. The JSON `ward` field always contains the ward document's ID, not its display name. `Ward.adminIds` supports multiple administrators provisioned by the operator.

## Quick curl walkthrough

Commands below use Bash syntax (on Windows, use `curl.exe` with your shell's quoting conventions). All commands target the locally running backend.

```bash
curl -sS -X POST http://localhost:8080/api/wards \
  -H 'Content-Type: application/json' -H 'X-User-Id: admin-1' -H 'X-User-Role: WARD_ADMIN' \
  -d '{"id":"ward-01","name":"Central Ward"}'

curl -sS -X POST http://localhost:8080/api/issues \
  -H 'Content-Type: application/json' -H 'X-User-Id: citizen-1' -H 'X-User-Role: CITIZEN' \
  -d '{"title":"Broken streetlight","description":"The streetlight beside the park is not working.","category":"LIGHTING","ward":"ward-01","longitude":77.59,"latitude":12.97}'

# Replace the value with the id returned by issue creation.
ISSUE_ID='returned-issue-id'
for actor in neighbor-1 neighbor-2 neighbor-3; do
  curl -sS -X POST "http://localhost:8080/api/issues/$ISSUE_ID/verify" \
    -H "X-User-Id: $actor" -H 'X-User-Role: CITIZEN'
done

curl -sS -X POST "http://localhost:8080/api/issues/$ISSUE_ID/contributions" \
  -H 'Content-Type: application/json' -H 'X-User-Id: citizen-1' -H 'X-User-Role: CITIZEN' \
  -d '{"amountPaise":25000,"requestId":"pledge-request-0001"}'

curl -sS -X POST "http://localhost:8080/api/issues/$ISSUE_ID/claim" \
  -H 'X-User-Id: fixer-1' -H 'X-User-Role: FIXER'

curl -sS -X POST http://localhost:8080/api/uploads \
  -H 'X-User-Id: fixer-1' -H 'X-User-Role: FIXER' -F 'file=@after.jpg'

# Replace the value with the url returned by upload.
PHOTO_URL='/uploads/returned-filename.png'
curl -sS -X POST "http://localhost:8080/api/issues/$ISSUE_ID/proof" \
  -H 'Content-Type: application/json' -H 'X-User-Id: fixer-1' -H 'X-User-Role: FIXER' \
  -d "{\"photoUrl\":\"$PHOTO_URL\",\"note\":\"Replaced the broken lamp and checked the wiring.\"}"

curl -sS -X POST "http://localhost:8080/api/issues/$ISSUE_ID/review" \
  -H 'Content-Type: application/json' -H 'X-User-Id: admin-1' -H 'X-User-Role: WARD_ADMIN' \
  -d '{"approved":true,"note":"Inspected on site; the light works."}'

curl -sS http://localhost:8080/api/wards/ward-01/metrics
curl -sS http://localhost:8080/api/users/citizen-1
curl -sS http://localhost:8080/api/users/fixer-1
```

Set `approved` to `false` to reject a pending submission. Rejection is terminal; there is no reopening transition.

## Rules and persistence

`REPORTED → VERIFIED → IN_PROGRESS → PENDING_APPROVAL → RESOLVED | REJECTED`

- Three distinct actors other than the reporter verify an issue; the third verification automatically sets `VERIFIED`. `app.verification-threshold` defaults to 3 and cannot be configured below 3. Each issue retains the threshold it was created with.
- Only a `FIXER` can claim a verified issue; reporters cannot claim their own issues. Only the assigned fixer can submit proof with an uploaded photo they own.
- Only an assigned ward administrator can approve/reject pending proof. An administrator cannot review their own report. No endpoint accepts an arbitrary status update.
- `@Version` rejects competing writes with 409, including double claims and lost updates to embedded arrays. Refresh and retry on conflict.
- The 2dsphere query uses GeoJSON `[longitude, latitude]` and meters. Only open issues in the same ward/category within 50 meters are duplicates. `app.duplicate-radius-meters` can override the radius. Creation checks duplicates before insertion; simultaneous creations across requests can still race because MongoDB has no spatial uniqueness constraint.
- Monetary values are integer INR paise. A pledge is 100–10000000 paise (₹1–₹100,000). An issue can contain at most 1,000 contributions. `requestId` is an idempotency key; reuse with different actor/amount returns 409. New pledges close at `PENDING_APPROVAL`. Money is recorded as pledged support; this backend does not charge or pay out funds.
- Verified reports increment the reporter's `trustScore` by one. Approved fixes increment the fixer's `reliabilityScore` by one. Rejections award no reliability point. Atomic user updates combine `$inc` with a per-issue deduplication ledger. The issue stores durable credit markers; a scheduled retry every 30 seconds repairs interrupted credits. This supports standalone MongoDB without multi-document transactions. Scores can briefly lag an issue transition during database failures. Internal credit ledgers grow with credited issues and should be moved to a transactional event ledger for very large account histories.
- Existing issue documents from the earlier session-auth version do not reference the new header users or provisioned wards. Use a fresh development database or migrate those references before reusing old data.

## API contracts

| Method | Route | Request / response |
| --- | --- | --- |
| GET | `/api/meta` | Status/category/role enums, verification threshold, duplicate radius, currency |
| GET | `/api/health` | Process liveness `{status:"UP"}` |
| GET | `/api/users/me` | Header actor; provisions on first use; `{id,role,trustScore,reliabilityScore}` |
| GET | `/api/users/{id}` | Existing user's public scores |
| POST | `/api/wards` | `{id,name}`; assigns creator as administrator |
| GET | `/api/wards` | First 1,000 ward documents |
| GET | `/api/wards/{id}/metrics` | Counts, bounty total, average turnaround, heatmap |
| GET | `/api/heatmap?ward=ward-01` | Open-issue heatmap; ward optional |
| GET | `/api/issues?ward=ward-01&status=REPORTED&page=0&size=20` | `{items,page,size,hasNext}`; filters optional; size max 100 |
| GET | `/api/issues/{id}` | Issue response |
| GET | `/api/issues/nearby?longitude=77.59&latitude=12.97&ward=ward-01&category=LIGHTING` | Up to 20 nearby open issues; all query fields required |
| POST | `/api/issues` | `{title,description,category,ward,longitude,latitude,beforePhotoUrl?}` |
| POST | `/api/issues/{id}/verify` | No body |
| POST | `/api/issues/{id}/contributions` | `{amountPaise,requestId}` |
| POST | `/api/issues/{id}/claim` | No body |
| POST | `/api/uploads` | Multipart `file`; `{url}` |
| POST | `/api/issues/{id}/proof` | `{photoUrl,note}` |
| POST | `/api/issues/{id}/review` | `{approved,note}`; decision required |

Issue responses have `id`, `version`, `title`, `description`, `category`, `ward`, `location`, `beforePhotoUrl`, `reporterId`, `status`, `verificationThreshold`, `verifications`, `contributions`, `bountyTotalPaise`, `resolutionProofs`, `fixerId`, `review`, `createdAt`, `updatedAt`, `verifiedAt`, `claimedAt`, `resolvedAt`. Location is `{type:"Point",coordinates:[longitude,latitude]}`. Dates are ISO-8601 UTC, optional fields are null. Request/response records are in `Contracts.java`; embedded object fields are defined by their named records.

Categories: `ROADS`, `SANITATION`, `LIGHTING`, `WATER`, `PUBLIC_SPACES`, `OTHER`. Statuses: `REPORTED`, `VERIFIED`, `IN_PROGRESS`, `PENDING_APPROVAL`, `RESOLVED`, `REJECTED`. API errors use `{code,message}`: 400 invalid input, 401 missing actors, 403 role/ownership/ward restrictions, 404 missing resource, 409 invalid transition/duplicate/conflicting write, 413 oversized upload, 415 unsupported media type, 503 database failure, 500 unexpected errors with details only in server logs.

Metrics use `$group`, `$cond`, `$avg`, `$sum`, `$subtract` and `$divide`. `openCount` includes the four nonterminal statuses; `resolvedCount` and `rejectedCount` are separate. `totalMicroBountiesPaise` sums all contributions, including terminal issues. `averageSlaTurnaroundHours` averages creation-to-approval elapsed hours for resolved issues with timestamps; it is null when no eligible resolutions exist. Heatmap cells aggregate open issues at 0.001° coordinate precision, sorted by density, capped at 2,000 cells. Empty wards return zero counts/totals, a null average, and an empty heatmap.

## Source files

All Java paths below are relative to `src/main/java/com/civicpulse/`:

```text
CivicPulseApplication.java
ActorContext.java
ApiException.java
Contracts.java
IssueStatus.java
UserRole.java
Category.java
CivicIssue.java
VerificationRecord.java
BountyContribution.java
ResolutionProof.java
Review.java
User.java
Ward.java
Upload.java
CivicIssueRepository.java
UserRepository.java
WardRepository.java
MongoIndexInitializer.java
IssueWorkflowService.java
UserScoreService.java
WardMetricsService.java
UploadService.java
CivicIssueController.java
WardController.java
MediaUploadController.java
GlobalExceptionHandler.java
WebConfig.java
```

Configuration: `pom.xml`, `src/main/resources/application.yml`. Tests: `src/test/java/com/civicpulse/IssueServiceTest.java` and `BackendIntegrationTest.java`.

## Build and verify

```bash
mvn package
java -jar target/civicpulse-1.0.0.jar
```

Unit tests always run. Integration tests use an isolated MongoDB 7 Testcontainers instance when Docker is available. To use an existing server, set `TEST_MONGODB_URI` to a dedicated disposable database. Integration tests delete all issues, users, wards and upload metadata in that database; never point this variable at application data. If neither Docker nor `TEST_MONGODB_URI` is available, integration tests are skipped explicitly. The tested backend also runs with a standalone MongoDB server.

For EC2, build the JAR and use `../deploy/civicpulse.service`, `../deploy/nginx.conf`, and `../deploy/civicpulse.env.example`. Create `/var/lib/civicpulse/uploads` owned by the service user and readable by Nginx; configure the database URI and trusted header gateway before exposing mutation endpoints. Keep port 8080 and MongoDB private. The Nginx config preserves `/api/` when proxying to port 8080. No AWS deployment has been performed.

