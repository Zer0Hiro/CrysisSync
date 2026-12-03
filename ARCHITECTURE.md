# CrisisSync Architecture

## 1. Team

**Group:** G11

| Member        | Role               | Area of Responsibility      |
|---------------|--------------------|-----------------------------|
| Dima Chybisov | Scrum master       | Backend, Server, Git        |
| Itay Rosen    | QA, Database       | MySQL and DAO               |
| Jacob Fumm    | Frontend developer | JavaFX screens, Submissions |
| Tomer Pine    | Team Lead          | OCSF                        |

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
| Message                                     | entity      |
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
- `AdminController` reads event history read-only through the DAOs
  (`EventDAO`, `TaskDAO`, `ResourceDAO`), so `admin` does not depend on
  `event` (no package cycle).
- The data access classes (`DBConnector` and the DAOs) are `<<control>>`. They
  belong to the server only, are linked to the controllers that use them and
  to `DBConnector`, and the entities they map appear in their method signatures.
- An operation that can fail returns its result to the requesting client only
  (`ReservationResult` or `boolean`); the server broadcasts updates to all
  clients only after a successful change.
- `TaskManagementController` owns the task state. `ResourceAllocationController`
  owns the resources: it reserves and releases them through `ResourceDAO`.
- The abstract `SettlementService` lives in `server.control`;
  `MockSettlementAdapter` in `server.boundary` extends it, so the controller
  does not depend on the boundary.
- Only the server holds the MySQL credentials and runs SQL. Clients communicate
  with the server only through OCSF messages.
- Every client controller extends `ClientController` and sends requests
  through `CrisisSyncClient` (extends `AbstractClient`). `CrisisSyncServer`
  (extends `AbstractServer`) routes each `Message` by its `MessageType` to one
  server controller and replies only to the requesting `ConnectionToClient`.
  Before routing, `CrisisSyncServer.authorize()` checks the session user's
  role for the `MessageType` with `AuthenticationController.isAuthorized`
  (for example, only the dispatcher closes or cancels events);
  `TaskManagementController` also checks that a field commander acts only
  on his own task.
  `NotificationController` broadcasts only after a successful change, through
  the `ClientBroadcaster` interface in `support`, which `CrisisSyncServer`
  implements; so `support` never depends on `CrisisSyncServer` (no cycle).
  The OCSF library classes are drawn grey, with no ECB
  stereotype, because they are not our code. `ObservableClient` is not drawn:
  the screens already observe the controllers through `ClientListener`.
- `ClientApp` and `ServerApp` (JavaFX `Application`) are the entry points of the
  two programs and only open the first screen (`LoginScreen` and
  `ServerMonitorScreen`); they hold no logic and are not drawn in the class diagram.

### 2.4 Request Flow

<!-- Screen -> client control -> OCSF -> server control -> DAO -> MySQL -->

## 3. UML Diagrams

### 3.1 Activity Diagrams

<!-- ![Reserve Resource Package](docs/diagrams/activity_reserve.png) -->
<!-- ![SLA Report](docs/diagrams/activity_sla_report.png) -->

### 3.2 ECB Class Diagram

<!-- ![Class Diagram](docs/diagrams/class_ecb.png) -->

### 3.3 Sequence Diagrams

<!-- ![Reserve Resource Package](docs/diagrams/sequence_reserve.png) -->
<!-- ![SLA Report](docs/diagrams/sequence_sla_report.png) -->

### 3.4 Package Diagram

<!-- ![Package Diagram](docs/diagrams/package.png) -->

## 4. Design Pattern

<!-- Which pattern, where it is implemented, which requirement it serves -->

## 5. Race Condition Prevention

<!-- Optimistic / pessimistic locking, how the server handles conflicts -->