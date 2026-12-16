# CrisisSync Architecture

## 1. Team

**Group:** G11

| Member        | Role                        | Area of Responsibility           |
|---------------|-----------------------------|----------------------------------|
| Dima Chybisov | Scrum master                | Backend, Server, Git             |
| Itay Rosen    | QA, Frontend developer      | Tests, PR review, JavaFX screens |
| Jacob Fumm    | Frontend developer          | JavaFX screens, Submissions      |
| Or Atias      | Database, Backend developer | MySQL and DAO, server logic      |
| Tomer Pine    | Team Lead                   | OCSF                             |

## 2. ECB Architecture

### 2.1 Overview

The design follows the Entity-Control-Boundary (ECB) pattern:

- **Boundary** classes are the interface with the actors (for example: screens).
- **Control** classes manage the flow of each use case. Client-side controllers
  only send requests and handle responses; server-side controllers hold the
  business logic (allocation, task state transitions, reports).
- **Entity** classes hold the domain data (events, tasks, resources, reports)
  and are shared by client and server, since they are sent over the network.

### 2.2 Class Mapping

| Class                                       | Stereotype  |
|---------------------------------------------|-------------|
| **Client entry point (client)**             |             |
| ClientApp                                   | none (entry point, outside ECB) |
| **Client (client.boundary)**                |             |
| LoginScreen                                 | boundary    |
| EventStatusScreen                           | boundary    |
| EventEditorScreen                           | boundary    |
| ReservationScreen                           | boundary    |
| FieldScreen                                 | boundary    |
| ResourcePoolScreen                          | boundary    |
| AdminScreen                                 | boundary    |
| ReportsScreen                               | boundary    |
| **Client (client.control)**                 |             |
| ClientListener (interface)                  | control     |
| ClientController (abstract)                 | control     |
| CrisisSyncClient                            | control     |
| LoginClientController                       | control     |
| EventClientController                       | control     |
| ReservationClientController                 | control     |
| FieldClientController                       | control     |
| ResourcePoolClientController                | control     |
| AdminClientController                       | control     |
| ReportClientController                      | control     |
| **Common (common.entity.user)**             |             |
| UserRole                                    | enumeration |
| User                                        | entity      |
| AuditLogEntry                               | entity      |
| **Common (common.entity.event)**            |             |
| EventType                                   | enumeration |
| EventStatus                                 | enumeration |
| TaskState                                   | enumeration |
| Event                                       | entity      |
| Task                                        | entity      |
| **Common (common.entity.resource)**         |             |
| ResourceStatus                              | enumeration |
| EquipmentType                               | enumeration |
| CrewRole                                    | enumeration |
| UnavailabilityReason                        | enumeration |
| ResourcePackage                             | entity      |
| ResourceReservation                         | entity      |
| Resource (abstract)                         | entity      |
| Equipment                                   | entity      |
| CrewMember                                  | entity      |
| Station                                     | entity      |
| ReservationResult                           | entity      |
| **Common (common.entity.report)**           |             |
| ReportType                                  | enumeration |
| Report                                      | entity      |
| **Common (common.protocol)**                |             |
| MessageType                                 | enumeration |
| **Server entry point (server)**             |             |
| ServerApp                                   | none (entry point, outside ECB) |
| **Server (server.boundary)**                |             |
| ServerMonitorScreen                         | boundary    |
| MonthlyReportScheduler                      | boundary    |
| MockSettlementAdapter                       | boundary    |
| **Server (server.control)**                 |             |
| CrisisSyncServer                            | control     |
| **Server (server.control.admin)**           |             |
| AuthenticationController                    | control     |
| AdminController                             | control     |
| **Server (server.control.event)**           |             |
| EventManagementController                   | control     |
| TaskManagementController                    | control     |
| SettlementService (abstract)                | control     |
| **Server (server.control.resource)**        |             |
| ResourceAllocationController                | control     |
| AllocationStrategy (abstract)               | control     |
| ProximityAllocationStrategy                 | control     |
| ResourcePoolController                      | control     |
| **Server (server.control.report)**          |             |
| ReportController                            | control     |
| ReportGenerator (abstract)                  | control     |
| SLAReportGenerator                          | control     |
| UtilizationReportGenerator                  | control     |
| **Server (server.control.support)**         |             |
| NotificationController                      | control     |
| AuditLogController                          | control     |
| ServerMonitorListener (interface)           | control     |
| LogType                                     | enumeration |
| ServerMonitorListener.ClientStatus (nested) | enumeration |
| ClientBroadcaster (interface)               | control     |
| **Server (server.dao)**                     |             |
| DBConnector                                 | control     |
| UserDAO                                     | control     |
| EventDAO                                    | control     |
| TaskDAO                                     | control     |
| ResourceDAO                                 | control     |
| ReportDAO                                   | control     |
| **External library (ocsf)**                 |             |
| AbstractClient (abstract)                   | library     |
| AbstractServer (abstract)                   | library     |
| ConnectionToClient                          | library     |
| **External library (ocsfplus)**             |             |
| EnhancedServer (abstract)                   | library     |
| EnhancedClient                              | library     |
| ClientSessionManager                        | library     |
| RequestHandler (interface)                  | library     |
| MessageEnvelope                             | library     |
| ResponseStatus (enumeration)                | library     |
| **External library (jdbc)**                 |             |
| Connection (interface)                      | library     |
| **External library (javafx)**               |             |
| Application (abstract)                      | library     |

### 2.3 Communication Rules

- A `<<boundary>>` class communicates only with `<<control>>` classes. It is
  never linked to an `<<entity>>` class or to the data access layer.
- A `<<control>>` class never depends on a `<<boundary>>` class. The client
  screens implement `ClientListener` and `ServerMonitorScreen` implements
  `ServerMonitorListener`; both interfaces are defined in the control
  packages (Observer), so the layering of the package diagram stays acyclic.
- The packages follow the package diagram: `common.entity` is split into
  `user`, `event`, `resource` and `report`, and `server.control` into
  `admin`, `event`, `resource`, `report` and `support`.
- Server controllers are linked to the entities they manage.
- `AdminController` reads event history read-only through the DAOs (`EventDAO`, `TaskDAO`, `ResourceDAO`), so `admin`
  does not depend on
  `event` (no package cycle).
- The data access classes (`DBConnector` and the DAOs) are `<<control>>`. They
  belong to the server only, are linked to the controllers that use them and
  to `DBConnector`, and the entities they map appear in their method signatures.
- An operation that can fail returns its result to the requesting client only (`ReservationResult` or `boolean`); the
  server broadcasts updates to all
  clients only after a successful change.
- `TaskManagementController` owns the task state. `ResourceAllocationController`
  owns the resources: it reserves and releases them through `ResourceDAO`.
- The abstract `SettlementService` lives in `server.control`;
  `MockSettlementAdapter` in `server.boundary` extends it, so the controller
  does not depend on the boundary.
- Only the server holds the MySQL credentials and runs SQL. Clients communicate
  with the server only through OCSF+ `MessageEnvelope` messages.
- Every client controller extends `ClientController` and sends requests
  through `CrisisSyncClient` (extends `EnhancedClient`). `CrisisSyncServer`
  (extends `EnhancedServer`) routes each `MessageEnvelope` by its `MessageType` to one
  server controller and replies only to the requesting `ConnectionToClient`.
  Before routing, `CrisisSyncServer.authorize()` checks the session user's
  role for the `MessageType` with `AuthenticationController.isAuthorized`
  (for example, only the dispatcher closes or cancels events);
  `TaskManagementController` also checks that a field commander acts only
  on his own task.
  `NotificationController` broadcasts only after a successful change, through
  the `ClientBroadcaster` interface in `support`, which `CrisisSyncServer`
  implements; so `support` never depends on `CrisisSyncServer` (no cycle).
  Admin-only alerts (`REPORT_FAILED`) use `ClientBroadcaster.sendToRole`, which
  sends only to connections whose session user is a System Administrator (REQ-30, TEST-06).
  OCSF+ (package `ocsfplus`, in the `ocsf` module) is the course layer on top
  of OCSF: `EnhancedServer` extends `AbstractServer`, `EnhancedClient` extends
  `AbstractClient`, and both exchange `MessageEnvelope` objects.
  The OCSF and OCSF+ library classes are drawn grey, with no ECB
  stereotype, because they are not our code. The screens observe the controllers
  through our own `ClientListener` interface.
- All client-server traffic is encrypted with TLS 1.3 (REQ-20):
  `CrisisSyncClient` and `CrisisSyncServer` open their OCSF sockets as TLS
  sockets (`javax.net.ssl`). A note on `CrisisSyncServer` shows this.
- `ClientApp` and `ServerApp` extend the JavaFX `Application` class and are the
  entry points of the two programs: `ClientApp` opens `LoginScreen`, and
  `ServerApp` starts `CrisisSyncServer` and opens `ServerMonitorScreen`. They
  hold no business logic. They sit in the `client` / `server` root packages,
  outside the ECB layers, and have no ECB stereotype, so the boundary
  packages depend only on control. Only `Application` is drawn from JavaFX (grey, no
  stereotype, like OCSF); widgets and loaders depend on the implementation.
  Every screen is an FXML layout with a controller class (see section 2.5).
- `ServerApp` is the composition root of the server: it reads `db.properties`
  (MySQL URL, user, password and port; copy `server/db.properties.example`,
  the real file is not committed), then creates `DBConnector`, the DAOs, the
  controllers and `CrisisSyncServer`, and passes each one its collaborators
  through the constructor. Control classes never create their own
  collaborators, so tests replace them with fakes (`server/src/test`).

### 2.4 Request Flow

Every request follows the same path. Example: the dispatcher reserves a
resource package manually.

1. `ReservationScreen` calls `ReservationClientController.requestManualReservation`.
2. The controller wraps the request in a `MessageEnvelope` (`MANUAL_RESERVATION`) and
   sends it with `EnhancedClient.sendRequest` over OCSF+.
3. `EnhancedServer.handleMessageFromClient` (final) passes it to
   `CrisisSyncServer.handle`, the registered `RequestHandler`; `authorize()` checks
   the session user's role, and `route()` passes it to
   `TaskManagementController.requestReservation`. The server builds the reply with
   a `MessageEnvelope` factory (`ok`, `conflict`, ...) and `ClientSessionManager.sendToClient`
   sends it to the requesting client. (The prototype has no login yet, so its
   `handle()` routes without `authorize()`.)
4. `TaskManagementController` delegates to `ResourceAllocationController`,
   which reserves the package through `ResourceDAO` in one transaction (see section 5).
5. The `ReservationResult` goes back only to the requesting
   `ConnectionToClient`. `CrisisSyncClient` hands it to
   `ReservationClientController`, which updates the screen through
   `ClientListener`.
6. On success, `NotificationController` broadcasts `TASK_UPDATED` and
   `RESOURCE_UPDATED` to all clients through `ClientBroadcaster`, which
   `CrisisSyncServer` implements with the OCSF+ `ClientSessionManager.broadcast`
   (in place of OCSF `sendToAllClients`) (REQ-17).

### 2.5 Screens (FXML)

Every JavaFX screen, on the client and on the server, is made of two files
with the same name:

| File                                             | Holds                                                                               | Edited with   |
|--------------------------------------------------|-------------------------------------------------------------------------------------|---------------|
| `src/main/resources/<package>/<Name>Screen.fxml` | The layout: controls, sizes, style classes                                          | Scene Builder |
| `src/main/java/<package>/<Name>Screen.java`      | The FXML controller: `@FXML` fields, `initialize()`, event handlers, cell factories | IntelliJ      |

Example: `server/src/main/resources/server/boundary/ServerMonitorScreen.fxml`
and `server/src/main/java/server/boundary/ServerMonitorScreen.java`.

- The FXML names its controller with `fx:controller`, and the controller is
  the `<<boundary>>` class of the class diagram (for example
  `ServerMonitorScreen`). A JavaFX "controller" is UI code, so it stays in
  `client.boundary` / `server.boundary`; it is not a `<<control>>` class.
- The app loads a screen with `FXMLLoader` and gets the controller with
  `loader.getController()`; the controller implements the listener interface (`ClientListener` /
  `ServerMonitorListener`) that the control side calls.
- No layout code in Java: controls, sizes and spacing go in the FXML. Java
  only fills the controls with data and handles events.
- Styling is AtlantaFX: `ClientApp` / `ServerApp` set the theme (PrimerLight),
  and the FXML uses AtlantaFX style classes (`title-4`, `striped`,
  `elevated-1`, ...) and controls (`Card`, `Spacer`).
- Scene Builder setup: import the AtlantaFX jar (Library > JAR/FXML Manager)
  so `Card` and `Spacer` appear. The theme is set in code, so Scene
  Builder's preview looks plainer than the running app.

## 3. UML Diagrams

### 3.1 Activity Diagrams

#### Activity Diagram 1: Reserve Resource Package

[![Reserve Resource Package](https://github.com/Zer0Hiro/CrysisSync/raw/master/docs/activity/activity_resource_booking.png)](https://github.com/Zer0Hiro/CrysisSync/blob/master/docs/activity/activity_resource_booking.png)

*Source: [`activity_resource_booking.puml`](https://github.com/Zer0Hiro/CrysisSync/blob/master/docs/activity/activity_resource_booking.puml); model: `G11_Assignment2.vpp`.*

#### Activity Diagram 2: SLA Report

[![SLA Report](https://github.com/Zer0Hiro/CrysisSync/raw/master/docs/activity/activity_sla_report.png)](https://github.com/Zer0Hiro/CrysisSync/blob/master/docs/activity/activity_sla_report.png)

*Source: [`activity_sla_report.puml`](https://github.com/Zer0Hiro/CrysisSync/blob/master/docs/activity/activity_sla_report.puml); model: `G11_Assignment2.vpp`.*

### 3.2 ECB Class Diagram

[![ECB Class Diagram](https://github.com/Zer0Hiro/CrysisSync/raw/master/docs/class/class_ecb.png)](https://github.com/Zer0Hiro/CrysisSync/blob/master/docs/class/class_ecb.png)

*The diagram is large: click it to open it at full size.
Source: [`class_ecb.puml`](https://github.com/Zer0Hiro/CrysisSync/blob/master/docs/class/class_ecb.puml); model: `G11_Assignment2.vpp`.*

### 3.3 Sequence Diagrams

#### Sequence Diagram 1: Reserve Resource Package

[![Reserve Resource Package](https://github.com/Zer0Hiro/CrysisSync/raw/master/docs/sequence/sequence_reserve.png)](https://github.com/Zer0Hiro/CrysisSync/blob/master/docs/sequence/sequence_reserve.png)

*Four flows in one `alt`: (a) reservation and live broadcast to every client,
(b) the race condition, drawn in `par`: both dispatchers read the same version,
one dispatcher's `UPDATE ... WHERE version = ?` commits, the other's changes 0 rows,
gets `rollback()` and a conflict, (c) task cancellation,
(d) completion and release. The diagram is large: click it to open it at full size.
Source: [`sequence_reserve.puml`](https://github.com/Zer0Hiro/CrysisSync/blob/master/docs/sequence/sequence_reserve.puml); model: `G11_Assignment2.vpp`.*

#### Sequence Diagram 2: Produce & View SLA Reports

[![SLA Report Sequence Diagram](https://github.com/Zer0Hiro/CrysisSync/raw/master/docs/sequence/sequence_sla_report.png)](https://github.com/Zer0Hiro/CrysisSync/blob/master/docs/sequence/sequence_sla_report.png)

*Three flows in one `alt`: automatic month-end generation (with the DB / server
failure, alert and retry loop), on-demand generation for a chosen past month, and
viewing stored reports for different months. Click to open at full size.
Source: [`sequence_sla_report.puml`](https://github.com/Zer0Hiro/CrysisSync/blob/master/docs/sequence/sequence_sla_report.puml); model: `G11_Assignment2.vpp`.*

### 3.4 Package Diagram

[![Package Diagram](https://github.com/Zer0Hiro/CrysisSync/raw/master/docs/package/package.png)](https://github.com/Zer0Hiro/CrysisSync/blob/master/docs/package/package.png)

*`ocsfplus` (OCSF+) depends only on `ocsf`; `client.control` and `server.control` use `ocsfplus`.
`server.control` also uses `ocsf` directly for `ConnectionToClient` in handler signatures.
`ClientApp` / `ServerApp` sit in the `client` / `server` root packages, outside the ECB
layers. `ServerApp` creates the server, controllers and DAO at start-up, which is why only
the `server` root depends on `server.dao` and `jdbc`; `server.boundary` uses only control.
Source: [`package.puml`](https://github.com/Zer0Hiro/CrysisSync/blob/master/docs/package/package.puml); model: `G11_Assignment2.vpp`.*

## 4. Design Pattern

**Main pattern: Strategy for automatic resource allocation.**

- **Where:** `ResourceAllocationController` (context) holds an
  `AllocationStrategy` (abstract strategy). `ProximityAllocationStrategy` is
  the concrete strategy. It picks the nearest available equipment and crew (`selectEquipment`, `selectCrew`).
- **Requirement:** REQ-05. The system selects each resource by the allocation
  criterion the dispatcher chooses. The project story says new criteria will
  be added later. A new criterion is one new `AllocationStrategy` subclass,
  and `ResourceAllocationController` does not change.
- A visible note on `AllocationStrategy` in the class diagram shows this.

Other patterns in the model, each with its own note in the diagram:

| Pattern  | Classes                                                                                   | Why                                                                                                                                          |
|----------|-------------------------------------------------------------------------------------------|----------------------------------------------------------------------------------------------------------------------------------------------|
| Strategy | `ReportController`, `ReportGenerator`, `SLAReportGenerator`, `UtilizationReportGenerator` | A new report type is one subclass plus one `ReportType` value.                                                                               |
| Adapter  | `SettlementService`, `MockSettlementAdapter`                                              | Simulates the national clearing and settlement system, including a rejected payment.                                                         |
| Observer | `ClientListener` and the client screens                                                   | Live updates to the status screens (REQ-17) with no control-to-boundary dependency.                                                          |
| Observer | `ServerMonitorListener`, `ServerMonitorScreen`                                            | The server screen shows connected clients without the server depending on it.                                                                |
| Observer | `ClientBroadcaster`, `CrisisSyncServer`                                                   | `NotificationController` pushes to the subscribed clients (all clients, or one role with `sendToRole`) without depending on the OCSF server. |

## 5. Race Condition Prevention

**Risk:** two dispatchers, or two automatic allocations, try to reserve the
same available resource at the same time. REQ-18 allows 0 double reservations
in 1,000 concurrent attempts.

**Approach: optimistic locking with a version column.** Every resource row has a
`version` that goes up by 1 on every change. All reservations go through
`ResourceAllocationController` and then `ResourceDAO.reservePackage`, which
runs in one JDBC transaction:

1. Turn off auto-commit.
2. Read the status and `version` of every resource of the package. Nothing is
   locked, so no request ever waits for another.
3. If every resource is `AVAILABLE`, reserve each one with
   `UPDATE ... SET status = 'Reserved', version = version + 1 WHERE id = ? AND version = ?`
   (the version just read), insert the `ResourceReservation` rows, set the task
   Active and commit (REQ-01).
4. If a resource is not available, or one `UPDATE` changes 0 rows because
   another transaction changed that row after it was read, roll back, so none of
   the package's resources stay reserved (REQ-02). The task stays Ready (REQ-03),
   and the dispatcher gets a `ReservationResult` with `conflictingResourceId`.

MySQL runs two `UPDATE`s of the same row one after the other, so of two
dispatchers that read the same version only the first one's `UPDATE` matches;
the second one fails cleanly and never overwrites the first.

**Automatic allocation:** if a resource chosen by `AllocationStrategy` was
taken by a concurrent allocation, `ResourceAllocationController.retryWithAlternative`
asks the strategy for the next-best resource (REQ-06), at most
`MAX_ALTERNATIVE_ATTEMPTS` (2) times.

**Broadcast after commit:** `NotificationController` pushes the change to all
clients only after the transaction commits, so no screen shows a reservation
that was rolled back.

**In the prototype (Task2 B.4).** The prototype has no tasks or packages yet, so
the race happens on one Equipment row: several clients set item 101 to
`Reserved` at the same moment from the update form. `ResourceDAO.updateStatus`
applies the same approach to that one row:

1. Every update carries the row `version` the client last saw.
2. `SELECT status, version FROM Equipment WHERE equipment_id = ?` reads the row
   (no lock). If its version is already different, another client changed the
   item first: return `CONFLICT`.
3. Only an `Available` item can be reserved: reserving one that is already
   `Reserved` or `OutOfService` is refused (`REFUSED`, a red error, not a conflict).
4. `UPDATE Equipment SET status = ?, current_station_id = ?, last_status_update = NOW(),
   version = version + 1 WHERE equipment_id = ? AND version = ?`. One changed row
   means this client won. Zero rows means another client's `UPDATE` ran first and
   changed the version: return `CONFLICT`. Nothing is overwritten either way, and a
   client that double-clicks gets no false conflict (the Update button is disabled
   until the reply).

Each client keeps, per item, the row with the highest version, so a late push
or a late load reply never replaces a newer row on the screen.

`ResourcePoolController` logs `WON` ("won, its version matched") for the client
whose update was saved and `BLOCKED` for each client that got a conflict, and
broadcasts the item only after the update is saved.
`CrisisSyncServer` answers the refused clients with `CONFLICT`. With three
clients, one is updated and the other two get a conflict, and all three screens
show the row as MySQL holds it.

`ResourceDAOLockingTest` checks this against MySQL: three simultaneous
reservations of 101 give exactly one `UPDATED` and two `CONFLICT`, and an update
based on an old version is a `CONFLICT` that changes nothing.