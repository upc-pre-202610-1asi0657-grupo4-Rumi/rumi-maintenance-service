# rumi-maintenance-service

Building Maintenance service of **Rumi**, the structural monitoring platform by Kuntur Labs.

| | |
|---|---|
| Bounded context | Building Maintenance |
| Port | `8088` |
| Gateway routes | `/api/v1/inspections/**`, `/api/v1/damage-reports/**`, `/api/v1/uploads/**` (the gateway keeps inspections, the board and the review for administrators; this service applies the building rules) |
| Base package | `com.rumi.maintenance` |
| Database | `maintenancedb` (PostgreSQL) |

## Purpose

Keeps the maintenance plan of each building:

- **Inspections (US17).** The administrator schedules an inspection with a responsible engineer and a date
  (today or later). It is registered in the calendar of the building as `PENDING`.
- **Findings (US18).** When the engineer starts the visit the inspection is `IN_PROGRESS`, and each finding
  is recorded with notes, severity (`LOW`, `MEDIUM`, `HIGH`), photo and date. An inspection is `COMPLETED`
  once it has at least one finding.
- **Damage reports (US21).** A resident reports a visible damage with a photo and the zone where it is.
  The report starts as `REPORTED`, without severity.
- **Damage board (US22).** The administrator sees the reports grouped by zone and, inside each zone, by
  severity, with the most severe zones first. The administrator assigns the severity, keeps the report
  `UNDER_REVIEW` or marks it `RESOLVED`, and can schedule an inspection for it.

Photos are stored as URLs. Since F2 the client asks this service for a presigned URL, uploads the image straight
to the private file storage (Amazon S3, or MinIO in the local stack) and sends the returned `photoUrl` with the
report or the finding (see [Photo uploads](#photo-uploads)). External http or https addresses are still accepted.

## Endpoints

| Verb | Path | Description | Request | Response | User story |
|---|---|---|---|---|---|
| POST | `/api/v1/inspections` | Schedule an inspection; `damageReportId` is optional | `ScheduleInspectionRequest` | `201` `InspectionResponse` | US17 |
| GET | `/api/v1/inspections?buildingId={id}&status={status}` | Calendar of a building ordered by date; `status` is optional | none | `200` `InspectionResponse[]` | US17, US18 |
| PATCH | `/api/v1/inspections/{inspectionId}/start` | The engineer starts the visit (`PENDING` to `IN_PROGRESS`) | none | `200` `InspectionResponse` | US18 |
| POST | `/api/v1/inspections/{inspectionId}/findings` | Record a finding with notes, severity and photo | `InspectionFindingRequest` | `201` `InspectionResponse` | US18 |
| PATCH | `/api/v1/inspections/{inspectionId}/complete` | Complete an inspection that has findings | none | `200` `InspectionResponse` | US18 |
| POST | `/api/v1/damage-reports` | Report a damage with photo and zone | `DamageReportRequest` | `201` `DamageReportResponse` | US21 |
| GET | `/api/v1/damage-reports/board?buildingId={id}&includeResolved={bool}` | Damage board grouped by zone and severity | none | `200` `DamageBoardResponse` | US22 |
| PATCH | `/api/v1/damage-reports/{reportId}/review` | Assign the severity and keep the report under review or resolve it | `DamageReviewRequest` | `200` `DamageReportResponse` | US22 |
| POST | `/api/v1/uploads/presigned` | Presigned URL to upload the photo of a damage report or a finding | `PhotoUploadRequest` | `201` `PhotoUploadResponse` | F2 (US18, US21) |

Implemented functional endpoints: 9.

Errors follow RFC 7807 (`application/problem+json`): `400` invalid input (for example a past date or a
photo URL that is not http or https), `403` the role or building of the user does not allow the action,
`404` unknown inspection or damage report, `409` the inspection or report is not in a state that allows
the change.

The skeleton endpoint `GET /api/v1/inspections/health` is still available and is not counted.

### Access rules

The gateway validates the JWT and forwards `X-User-Id`, `X-Role` and `X-Building-Id` (comma-separated). This
service checks them on every route (defence in depth), with the rules of T11, the same in every service:

| Case | Answer |
|---|---|
| No `X-User-Id`, or a malformed identity (the request did not come through the gateway) | `401` |
| The building of the body or the query (`buildingId`) is not in `X-Building-Id` | `403`, checked before reading the database: it does not tell whether the building exists |
| An inspection or a damage report (by its id) of a building that is not in the token | `404`, as if it did not exist |
| A role other than `ADMINISTRATOR` or `RESIDENT` | `403` |

- Only the administrator **of the building** manages its inspections, its damage board and the review of its
  reports. A `RESIDENT` of the building gets `403`.
- A `RESIDENT` (or the administrator) reports damage only in the buildings of their token. The reporter is taken
  from `X-User-Id`, never from the body.
- Scheduling an inspection for a damage report of another building answers `404` (it used to answer `400` naming
  the building of the report).

### Photo uploads

The service never receives the bytes of a photo; it only signs URLs. The flow of the frontend:

1. `POST /api/v1/uploads/presigned` with `{ "buildingId", "purpose", "contentType", "sizeBytes" }`. `purpose` is
   `DAMAGE_REPORT` (any member of the building) or `INSPECTION_FINDING` (only its administrator). Only `image/jpeg`,
   `image/png` and `image/webp` up to 5 MB are accepted.
2. The answer has `uploadUrl` (valid for 5 minutes), `headers`, `photoUrl`, `readUrl`, `objectKey` and `expiresAt`.
   The client sends the file with a single `PUT uploadUrl` with the given `Content-Type`. The URL is signed with the
   type and the exact size announced, so the storage refuses another type or size.
3. The client sends `photoUrl` with `POST /api/v1/damage-reports` or `POST /api/v1/inspections/{id}/findings`.

| Rule | Detail |
|---|---|
| Object key | `buildings/{buildingId}/damage-reports/{uuid}.{jpg,png,webp}` or `buildings/{buildingId}/inspection-findings/...` |
| Private bucket | `photoUrl` is the stable address of the object and cannot be opened directly. The responses of reports, the board and inspections return it as a read URL signed for 15 minutes |
| Building of the photo | A photo of the storage sent with a report or a finding of another building answers `400`; a photo of another building is never signed |
| Authorization | Same T11 rules: `401` without identity, `403` for a building outside the token or a resident uploading a finding photo |

### Example

```json
{
  "buildingId": "7a9b3c1d-2e4f-4b6a-8c0d-1e2f3a4b5c6d",
  "totalReports": 2,
  "zones": [
    {
      "zone": "FLOOR-2-EAST",
      "totalReports": 2,
      "highestSeverity": "HIGH",
      "groups": [
        { "severity": "HIGH", "reports": [ { "id": "9d3f5b7a-2c4e-4a6b-8d0f-3e5a7b9d1f35", "status": "UNDER_REVIEW", "...": "..." } ] },
        { "severity": "UNASSESSED", "reports": [ { "id": "8c2e4a6f-1b3d-4f5a-9c7e-2d4f6a8c0e13", "status": "REPORTED", "...": "..." } ] }
      ]
    }
  ]
}
```

## API documentation

- Swagger UI: <http://localhost:8088/swagger-ui.html>
- OpenAPI spec: <http://localhost:8088/v3/api-docs>
- Exported spec: [`docs/openapi.json`](docs/openapi.json)
- Postman collection: [`docs/postman/rumi-maintenance-service.postman_collection.json`](docs/postman/rumi-maintenance-service.postman_collection.json)

## Run

Requirements: JDK 21 (the Maven wrapper is included; use `mvnw.cmd` on Windows).

With the `dev` profile the service needs no database: it uses an in-memory H2 database and loads sample
inspections and damage reports of the sample building `7a9b3c1d-2e4f-4b6a-8c0d-1e2f3a4b5c6d`.

```sh
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

Without a profile it connects to PostgreSQL. Create the database and its tables with
[`docs/schema.sql`](docs/schema.sql) first; Hibernate only validates them.

| Variable | Default |
|---|---|
| `SERVER_PORT` | `8088` |
| `MAINTENANCE_DB_URL` | `jdbc:postgresql://localhost:5432/maintenancedb` |
| `MAINTENANCE_DB_USERNAME` | `postgres` |
| `MAINTENANCE_DB_PASSWORD` | `postgres` |
| `STORAGE_PROVIDER` | `fake` (URLs that point nowhere) or `s3` |
| `STORAGE_S3_BUCKET` | `rumi-maintenance-photos` |
| `AWS_REGION` | `us-east-1` |
| `STORAGE_S3_PUBLIC_ENDPOINT` | empty for Amazon S3; for MinIO, the endpoint the browser reaches (`http://localhost:9000`) |
| `STORAGE_MAX_PHOTO_SIZE` | `5MB` |

With `s3`, the credentials come from the default AWS chain: `AWS_ACCESS_KEY_ID` and `AWS_SECRET_ACCESS_KEY`
(the MinIO user in the local stack of `rumi-backend`), a profile, or the role of the EC2 instance. Never put them in
this repository. The bucket must be private and allow `PUT` and `GET` from the frontend origin (CORS).

## Test

```sh
./mvnw test
```

The unit tests use H2. The Cucumber scenarios in
[`src/test/resources/com/rumi/maintenance/maintenance.feature`](src/test/resources/com/rumi/maintenance/maintenance.feature)
are tagged with their user story (`@US17`, `@US18`, `@US21`, `@US22`) and run against PostgreSQL 16 in a
container (Testcontainers), so Docker must be running.

## Structure

```
com.rumi.maintenance
├── domain
│   ├── model          Inspection, InspectionFinding, DamageReport, PhotoEvidence, statuses and severity
│   └── repository     InspectionRepository, DamageReportRepository
├── application        InspectionApplicationService, DamageReportApplicationService, DamageBoard, commands,
│                      PhotoUploadApplicationService and the PhotoStorage port
└── infrastructure
    ├── persistence    JPA entities and repositories (maintenancedb)
    ├── storage        PhotoStorage adapters: FakePhotoStorage (default) and S3PhotoStorage (AWS SDK v2 presigner)
    ├── web            InspectionController, DamageReportController, PhotoUploadController, GatewayUser, errors
    ├── seed           sample data of the dev profile
    └── config         clock (time zone America/Lima for calendar dates)
```
