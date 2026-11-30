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
| **JavaFX (javafx)**                         |             |
| Application (abstract, JavaFX library)      | boundary    |
| **Client (client.boundary)**                |             |
| ClientApp                                   | boundary    |
| LoginScreen                                 | boundary    |
| EventStatusScreen                           | boundary    |
| ResourceReservationScreen                   | boundary    |
| ReplacementEquipmentScreen                  | boundary    |
| OpenEventScreen                             | boundary    |
| CreateTaskScreen                            | boundary    |
| TaskTreeScreen                              | boundary    |
| MyTaskScreen                                | boundary    |
| ShiftReadinessScreen                        | boundary    |
| EquipmentPoolScreen                         | boundary    |
| PersonnelScreen                             | boundary    |
| UserManagementScreen                        | boundary    |
| DataLoadScreen                              | boundary    |
| EventHistoryScreen                          | boundary    |
| ReportsScreen                               | boundary    |
| **Client (client.control)**                 |             |
| LoginClientController                       | control     |
| EventClientController                       | control     |
| TaskClientController                        | control     |
| ReservationClientController                 | control     |
| FieldClientController                       | control     |
| ResourcePoolClientController                | control     |
| UserManagementClientController              | control     |
| DataLoadClientController                    | control     |
| EventHistoryClientController                | control     |
| ReportClientController                      | control     |
| LoginListener (interface)                   | control     |
| EventStatusListener (interface)             | control     |
| ReservationListener (interface)             | control     |
| TaskFormListener (interface)                | control     |
| TaskTreeListener (interface)                | control     |
| MyTaskListener (interface)                  | control     |
| DataLoadListener (interface)                | control     |
| ReportListener (interface)                  | control     |
| **Common (common.entity)**                  |             |
| UserRole                                    | enumeration |
| EventType                                   | enumeration |
| EventStatus                                 | enumeration |
| TaskState                                   | enumeration |
| ResourceStatus                              | enumeration |
| EquipmentType                               | enumeration |
| CrewRole                                    | enumeration |
| UnavailabilityReason                        | enumeration |
| ReportType                                  | enumeration |
| AuditAction                                 | enumeration |
| User                                        | entity      |
| Event                                       | entity      |
| Task                                        | entity      |
| ResourcePackage                             | entity      |
| ResourceReservation                         | entity      |
| Resource (abstract)                         | entity      |
| Equipment                                   | entity      |
| CrewMember                                  | entity      |
| Station                                     | entity      |
| Report (abstract)                           | entity      |
| SLAReport                                   | entity      |
| SLAReportRow                                | entity      |
| ResourceUtilizationReport                   | entity      |
| UtilizationReportRow                        | entity      |
| AuditLogEntry                               | entity      |
| CostSummary                                 | entity      |
| ReservationResult                           | entity      |
| SettlementApproval                          | entity      |
| **Server (server.boundary)**                |             |
| ServerApp                                   | boundary    |
| ServerMonitorScreen                         | boundary    |
| MonthlyReportScheduler                      | boundary    |
| MockSettlementAdapter                       | boundary    |
| **Server (server.control)**                 |             |
| AuthenticationController                    | control     |
| EventManagementController                   | control     |
| SettlementService (abstract)                | control     |
| TaskManagementController                    | control     |
| ResourceAllocationController                | control     |
| AllocationStrategy (abstract)               | control     |
| ProximityAllocationStrategy                 | control     |
| ResourcePoolController                      | control     |
| NotificationController                      | control     |
| CostCalculationController                   | control     |
| UserManagementController                    | control     |
| DataLoadController                          | control     |
| EventHistoryController                      | control     |
| AuditLogController                          | control     |
| ReportController                            | control     |
| ReportGenerator (abstract)                  | control     |
| SLAReportGenerator                          | control     |
| UtilizationReportGenerator                  | control     |
| ServerMonitorListener (interface)           | control     |
| **Server (server.dao)**                     |             |
| DBConnector                                 | control     |
| UserDAO                                     | control     |
| EventDAO                                    | control     |
| TaskDAO                                     | control     |
| ResourceDAO                                 | control     |
| AuditLogDAO                                 | control     |
| ReportDAO                                   | control     |
| **Infrastructure: OCSF (network, pending)** |             |
| AbstractClient (OCSF library)               | TBD         |
| ObservableClient (OCSF library)             | TBD         |
| AbstractServer (OCSF library)               | TBD         |
| ConnectionToClient (OCSF library)           | TBD         |
| CrisisSyncClient                            | control     |
| CrisisSyncServer                            | control     |
| Message                                     | TBD         |
| MessageType                                 | enumeration |

### 2.3 Communication Rules

- A `<<boundary>>` class communicates only with `<<control>>` classes. It is
  never linked to an `<<entity>>` class or to the data access layer.
- Server controllers are linked to the entities they manage.
- The data access classes (`DBConnector` and the DAOs) are `<<control>>`. They
  belong to the server only and are linked to the entities they map.
- Only the server holds the MySQL credentials and runs SQL. Clients communicate
  with the server only through OCSF messages.
- `ClientApp` and `ServerApp` extend the JavaFX `Application` class. They are
  the entry points of the two programs: each one opens its first screen (`LoginScreen` and `ServerMonitorScreen`).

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