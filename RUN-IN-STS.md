# CivicPulse — start from zero, run the website, inspect the database

The ZIP contains the redesigned React website and the complete Spring Boot backend. STS runs the backend; a terminal runs React. MongoDB runs alongside them. You do not need to install Tomcat. Start with step 1 below, even if you have never used this project before.

**Three things must be running:** MongoDB on 27017, Spring Boot on 8080, and React/Vite on 5173. Open the website at **http://localhost:5173**, not port 8080 and not the frontend's index.html file.

If you already have the older version: stop the previous STS launch and frontend terminal, extract this ZIP into a new folder, and import its backend. You can keep using your existing `civicpulse` database. Preserve the old `backend/uploads` folder and point `UPLOAD_DIR` at it if you want existing uploaded photos to remain visible. Do not delete your MongoDB data when replacing the application source.

## 1. Install the prerequisites

- JDK **21** and Spring Tools for Eclipse / STS with Java 21 support.
- Node.js **22.12+** (a current LTS version is suitable); npm is included.
- MongoDB Community Server **7 or newer**, running on `localhost:27017`, plus **MongoDB Compass** to view your data. Compass alone is only a database client and does not start a database server.
- Maven if you want to build from a terminal; STS includes Maven project integration.

Verify `java -version`, `node -v`, and `npm -v` in a terminal. If PowerShell blocks `npm.ps1`, use `npm.cmd` for the commands below.

## 2. Extract the ZIP

Extract to a normal folder, for example `D:\CivicPulse`. Do not run or import files directly from inside the ZIP.

```text
CivicPulse/
  backend/       Spring Boot Maven project (pom.xml here)
  frontend/      React/Vite project (package.json here)
  deploy/        Optional EC2/Nginx configuration
  compose.yml    Optional local MongoDB container
  RUN-IN-STS.md  This guide
```

## 3. Start MongoDB

If installed as a Windows service, open Windows Services and start the MongoDB service. The default connection is `mongodb://localhost:27017/civicpulse`.

Alternatively, if you have Docker Desktop running, open a terminal in the extracted `CivicPulse` folder and run:

```powershell
docker compose up -d
```

Use either your existing MongoDB server or the container; both cannot bind the same port. The database and collections are created automatically. Create your first ward through the UI in step 6.

## 4. Import and run the backend in STS

1. Open STS. Go to **File → Import → Maven → Existing Maven Projects**.
2. Select the extracted `CivicPulse/backend` folder as the root directory, select `pom.xml`, then click **Finish**. Wait for dependencies to download.
3. Ensure the project uses **JDK 21**. Check **Window → Preferences → Java → Installed JREs**, and the project's **Java Build Path** / JRE System Library. If dependencies show errors, right-click the project → **Maven → Update Project**.
4. Open **Run → Run Configurations**. Create/select a **Spring Boot App** launch for this project and main class `com.civicpulse.CivicPulseApplication`.
5. In **Arguments → Program arguments**, enter:

   ```text
   --spring.profiles.active=local
   ```

   In the launch's **JRE** tab choose JDK 21. Set the working directory to the extracted `backend` folder if it is not already the project directory.
6. Click **Run**. The STS console should report that Tomcat started on port **8080** and `CivicPulseApplication` started.
7. Open http://localhost:8080/api/health — expected response: `{"status":"UP"}`. Open http://localhost:8080/api/wards — initially `[]`.

The `local` profile saves photos to `backend/uploads`. For a nondefault database, add an environment variable in the launch's **Environment** tab:

```text
MONGODB_URI=mongodb://localhost:27017/civicpulse
```

The health endpoint reports process liveness; `/api/wards` checks database access too. The backend root URL is not a webpage: use port 5173 for the UI.

Terminal alternative, from `backend`:

```powershell
mvn spring-boot:run "-Dspring-boot.run.profiles=local"
```

## 5. Run the frontend

Open a terminal in the extracted `CivicPulse/frontend` directory:

```powershell
npm.cmd ci
npm.cmd run dev
```

On macOS/Linux use `npm ci` and `npm run dev`. Open **http://localhost:5173** (or the exact URL Vite prints if that port is occupied). Keep the frontend terminal and STS backend running. Vite forwards `/api` and `/uploads` to port 8080; you do not need to edit frontend URLs or configure CORS for this setup.

## 6. Create the first ward and try the project

This version uses development actors through `X-User-Id` / `X-User-Role`; it has no password login.

1. Click **Choose actor**. Enter ID `admin-1`, select **Ward administrator**, enter ward ID `ward-01`, and check **Create this ward if it does not exist**. Click **Continue as this actor**. This assigns `admin-1` as the administrator of `ward-01`.
2. Click **Switch actor** (or the × button labelled Leave actor). Choose `citizen-1` with role **Citizen** and the same ward `ward-01`. Report an issue. Enter valid latitude/longitude or use your current location.
3. Use **Switch actor** to switch through three different citizen IDs: `neighbor-1`, `neighbor-2`, `neighbor-3`. Open the report and click **I've seen this too** for each. It becomes **VERIFIED** after three verifications. The reporter cannot verify their own issue.
4. Switch to `fixer-1`, role **Fixer**, ward `ward-01`. Open the issue and **Claim this repair**. Upload a JPEG/PNG after-photo and repair notes, then submit for approval.
5. Switch back to `admin-1`, role **Ward administrator**, ward `ward-01`. Open the pending issue and approve or reject it.

An actor ID retains its original role, so use a different ID for each role. Ward IDs are exact and case-sensitive. All photos and reports are public in this development version. Bounties are INR pledges; no payment is collected. Header actors are for local testing/trusted gateways, not public production authentication.

## 7. Check your database in MongoDB Compass

1. Leave MongoDB and the backend running. Open **MongoDB Compass**.
2. Click **Add New Connection**. Paste this connection string:

   ```text
   mongodb://localhost:27017
   ```

3. Click **Connect** or **Save & Connect**. In the left sidebar, select the **civicpulse** database. If you configured a different database in `MONGODB_URI`, select that database instead.
4. Open a collection and choose its **Documents** tab. Click refresh after performing an action on the website.

| Collection | What you will see | Example Compass filter |
| --- | --- | --- |
| `wards` | Ward ID, name and assigned `adminIds` | `{ "_id": "ward-01" }` |
| `users` | Actor ID, role, `trustScore`, `reliabilityScore` | `{ "_id": "citizen-1" }` |
| `issues` | Title, category, ward, status, GeoJSON location, embedded verifications, contributions and resolution proofs | `{ "ward": "ward-01" }` |
| `uploads` | Photo owner and `/uploads/…` URL | `{ "ownerId": "fixer-1" }` |

The database is populated by your actions, not preloaded with fake reports. If `users` or `wards` is missing, choose an actor and create the first ward. If `issues` is empty, submit a report. If `uploads` is empty, upload a photo. Refresh Compass to discover newly created collections.

For a useful first check:

- Report an issue in the website → refresh **issues** → find its title and `status: "REPORTED"`.
- Verify it with three different neighbors → refresh → `status` becomes `VERIFIED`, and `verifications` contains three records. The reporter's `trustScore` in **users** increases by one.
- Claim and submit an after-photo → inspect `fixerId`, `resolutionProofs`, and `PENDING_APPROVAL`.
- Approve it as its ward administrator → `status` becomes `RESOLVED`, `resolvedAt` is populated, and the fixer's `reliabilityScore` increases by one.
- Select that ward on the website's board → the **It all adds up** panel shows its real totals. No eligible resolutions means the average is displayed as a dash.

To inspect the geospatial index, open **issues → Indexes** and locate the index on `location` with type `2dsphere`. Coordinates are stored as `[longitude, latitude]`.

Photos themselves are files in `backend/uploads` under the local profile; MongoDB stores their metadata and URLs. To preserve a project, retain both the MongoDB data and that uploads directory.

## 8. Optional database checks with mongosh

If you installed MongoDB Shell, open a terminal:

```powershell
mongosh "mongodb://localhost:27017/civicpulse"
```

Run these read-only commands inside the shell:

```javascript
show collections
db.wards.find()
db.users.find({}, { role: 1, trustScore: 1, reliabilityScore: 1 })
db.issues.find({ ward: "ward-01" }, { title: 1, status: 1, location: 1 })
db.issues.countDocuments()
db.issues.getIndexes()
db.uploads.find({}, { ownerId: 1, url: 1 })
```

You can also view public backend JSON directly:

- http://localhost:8080/api/wards
- http://localhost:8080/api/issues
- http://localhost:8080/api/wards/ward-01/metrics
- http://localhost:8080/api/users/citizen-1

`Resource not found` at `http://localhost:8080/` is expected: the backend root is not the website. Use `http://localhost:5173` for the redesigned interface.

## 9. Stop and start the project again

Stop the frontend with **Ctrl+C** in its terminal. Stop Spring Boot with the red stop button in STS. Leave MongoDB running, or stop the Docker database with `docker compose stop` if you used Docker. Do not remove its volume when you want to keep data.

Next time: start MongoDB, run the STS backend with the local profile, and run `npm.cmd run dev` inside frontend. You only need `npm.cmd ci` again after replacing/updating the dependency files. The browser remembers your chosen actor; use **Switch actor** to change it.

## Troubleshooting

| Symptom | Fix |
| --- | --- |
| Unsupported Java version / release 21 not supported | Set JDK 21 for the STS project and launch configuration. |
| MongoDB connection refused / timeout | Start MongoDB, check port 27017 and `MONGODB_URI`, then restart the backend. |
| Port 8080 already in use | Stop the previous backend launch or other service on 8080. |
| API proxy error / failed to fetch | Keep the backend running on 8080; open the UI through Vite on 5173. |
| Upload permission error | Activate `local`; optionally set `UPLOAD_DIR` to an absolute writable folder. |
| Unknown ward | Create it first as a ward administrator in Choose actor. |
| Actor role mismatch | Use the actor's original role, or choose a new actor ID. |
| No approval button | Use the same administrator ID that created the issue's ward; status must be PENDING_APPROVAL. |
| Duplicate issue conflict | Verify the existing open issue in the same ward/category within 50 meters. |
| PowerShell blocks npm | Use `npm.cmd ci` and `npm.cmd run dev`. |

## Optional build checks

```powershell
# From backend
mvn package
# From frontend
npm.cmd test
npm.cmd run build
```

MongoDB integration tests use Docker automatically. Without Docker they are skipped unless `TEST_MONGODB_URI` points to a dedicated disposable test database. Do not use the application database for this variable: integration tests clear test collections. The ZIP excludes generated build outputs, local databases, uploads and node_modules; dependency installation therefore needs internet access on first setup.

Backend API details: [backend/README.md](backend/README.md). Official references: [Spring IDE setup](https://docs.spring.io/spring-boot/reference/using/running-your-application.html), [connecting MongoDB Compass](https://www.mongodb.com/docs/compass/connect/).

