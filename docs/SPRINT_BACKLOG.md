# CrisisSync – Sprint Backlog

**Group 11**

| Member        | Email                          | Role                                                                  |
| ------------- | ------------------------------ | --------------------------------------------------------------------- |
| Tomer Pine    | Tomer.Pine@e.braude.ac.il      | Team Lead, Product Owner, OCSF communication owner                    |
| Dima Chybisov | Dmitry.Chybisov@e.braude.ac.il | Scrum Master, Backend owner (server logic and concurrency), Git owner |
| Jacob Fumm    | Yaakov.Fumm@e.braude.ac.il     | Frontend owner (JavaFX), Submissions and documentation owner          |
| Itay Rosen    | Itay.Rosen@e.braude.ac.il      | QA and testing owner, Frontend developer                              |
| Or Atias      | Or.Atias@e.braude.ac.il        | Database owner (MySQL and DAO), Backend developer                     |

Backlog and sprints are managed in Linear (team `CS`). Issue IDs below (`CS-N`) are the Linear issue keys; branch names and PRs carry the same key.

## Roles and areas of responsibility

- **Product Owner (Tomer):** owns the product backlog and its priorities, accepts finished work at the end of each sprint.
- **Scrum Master (Dima):** manages the backlog and cycles in Linear, runs planning and retrospective meetings, removes blockers. Tasks are split together at the planning meeting.
- **OCSF / Broadcast (Tomer):** client–server message protocol, the client and server classes extending `AbstractClient` / `AbstractServer`, broadcasting updates to all clients.
- **Server / Concurrency (Dima):** server-side business logic in the controllers and the race-condition prevention mechanism. Or helps on backend tasks.
- **Database (Or):** MySQL schema and setup script, `DBConnector` and the DAO layer (`PreparedStatement` queries).
- **Client UI / JavaFX (Jacob):** JavaFX screens on the client and server side (Boundary layer). Itay helps on frontend tasks.
- **QA / UML (Itay):** test scenarios, PR review before merge, ECB compliance and UML syntax checks.
- **Git (Dima):** branch structure, PR template, keeping `master` healthy.
- **Submissions (Jacob):** collects deliverables, checks file names and format, submits on Moodle.

Members may help outside their area; the final decision in an area stays with its owner.

## Product Backlog (Assignment 3 – full system)

Development tasks for the construction phase up to the final submission, derived from the use cases (`docs/usecase/UseCaseSpecifications.md`) and the Assignment 1 requirements.

| Issue | Area                     | Task                                                                   | Use cases                  |
| ----- | ------------------------ | ---------------------------------------------------------------------- | -------------------------- |
| CS-33 | Core and access          | Login with username/password and role routing for 5 user types         | UC-01, UC-16               |
| CS-34 | Core and access          | Full entity model with ORM: users, crew, equipment, events, tasks      | all                        |
| CS-49 | Core and access          | Audit log of every state change with timestamp and user                | UC-19                      |
| CS-50 | Core and access          | Data loader utility from SQL/JSON/CSV                                  | UC-18                      |
| CS-35 | Tasks and events         | Task tree as a DAG with cycle detection on dependency changes          | UC-04, UC-25               |
| CS-36 | Tasks and events         | Task state machine: Blocked, Ready, Active, Completed, Cancelled       | UC-03, UC-08, UC-09        |
| CS-47 | Tasks and events         | Event close with cost calculation and billing Adapter (mock)           | UC-13, UC-30, UC-31, UC-34 |
| CS-48 | Tasks and events         | Event cancellation with cascading task cancellation                    | UC-10, UC-28               |
| CS-37 | Resources and allocation | All-or-nothing resource package reservation                            | UC-05, UC-26, UC-29        |
| CS-38 | Resources and allocation | Automatic allocation with pluggable criteria and 2 alternative retries | UC-06, UC-27               |
| CS-39 | Resources and allocation | Equipment breakdown during an active task and replacement              | UC-11, UC-12               |
| CS-40 | Resources and allocation | Server push of task and resource changes (no polling)                  | UC-07                      |
| CS-41 | User interfaces          | Live event status screen                                               | UC-07, UC-32               |
| CS-42 | User interfaces          | Dispatcher UI                                                          | UC-02, UC-03               |
| CS-43 | User interfaces          | Field Commander UI                                                     | UC-04, UC-05, UC-06        |
| CS-44 | User interfaces          | Field Crew Member UI                                                   | UC-08, UC-33               |
| CS-45 | User interfaces          | Logistics Officer UI                                                   | UC-22, UC-23, UC-24        |
| CS-46 | User interfaces          | System Administrator UI                                                | UC-17                      |
| CS-51 | Reports                  | Monthly reports framework and resource utilization report              | UC-14, UC-20, UC-21        |
| CS-52 | Reports                  | SLA report                                                             | UC-15                      |
| CS-53 | Reports                  | On-demand report for a chosen past month                               | UC-14, UC-21               |

## Sprint Backlog

Hours are the time recorded in the commits of each issue's PRs. Tasks without commits of their own (CS-13, CS-26, CS-27) and Or's tasks keep the planning estimate. Status is the state at the end of the sprint: **Done** or **Carried over**. Parent issues that only group sub-issues (CS-57 class diagram, CS-72 documentation, CS-73 client–server integration) are not listed separately, so hours are not counted twice.

### Sprint 1 (20.11 – 28.11)

**Sprint Goal:** set up the team's tooling and define the ECB architecture, and model the first business process as an Activity diagram.

| Issue | Task                                                          | Est. hours | Owner | Status |
| ----- | ------------------------------------------------------------- | ---------- | ----- | ------ |
| CS-54 | Set up Linear and Discord tooling                             | 5          | Dima  | Done   |
| CS-55 | Move Linear/Discord tooling out of the project repo           | 1          | Dima  | Done   |
| CS-10 | SPRINT_BACKLOG.md: roles, area owners and product backlog     | 1          | Dima  | Done   |
| CS-9  | Define ECB architecture: boundaries, controllers and entities | 3          | Tomer | Done   |
| CS-6  | Activity diagram: Reserve resource package for a task         | 2          | Itay  | Done   |

### Sprint 2 (29.11 – 5.12)

**Sprint Goal:** complete the ECB Class diagram with a design pattern, plus the Package diagram and the second Activity diagram.

| Issue | Task                                                                   | Est. hours | Owner | Status |
| ----- | ---------------------------------------------------------------------- | ---------- | ----- | ------ |
| CS-11 | ECB Class diagram: stereotypes, attributes, methods and enums          | 9          | Tomer | Done   |
| CS-12 | ECB Class diagram: OCSF, JavaFX and JDBC/DAO layers                    | 4          | Dima  | Done   |
| CS-13 | Design pattern (not Singleton) in the model with a visible Note        | 3          | Dima  | Done   |
| CS-58 | Add TaskDao instead of keeping it in EventDao                          | 2          | Dima  | Done   |
| CS-59 | ECB follow-ups: request flow, race condition, deactivateUser, TLS note | 2          | Dima  | Done   |
| CS-8  | Package diagram: layered architecture without circular dependencies    | 3          | Jacob | Done   |
| CS-7  | Activity diagram: Produce and view SLA report                          | 3          | Jacob | Done   |

### Sprint 3 (6.12 – 12.12)

**Sprint Goal:** finish the Sequence diagrams and merge all diagrams into the VPP, set up MySQL and the Java project, and refactor to OCSF+ as the base of the server.

| Issue | Task                                                              | Est. hours | Owner | Status |
| ----- | ----------------------------------------------------------------- | ---------- | ----- | ------ |
| CS-14 | Sequence diagram 1: Reserve resource package incl. race condition | 3          | Itay  | Done   |
| CS-15 | Sequence diagram 2: Produce and view SLA reports                  | 3          | Itay  | Done   |
| CS-16 | Cross-check sequence diagrams against the Class diagram           | 1          | Itay  | Done   |
| CS-60 | Rebuild ECB class diagram in Visual Paradigm and export PNG       | 7          | Tomer | Done   |
| CS-70 | Update the `updateStatus` signature in `class_ecb.puml` to match  | 1          | Tomer | Done   |
| CS-65 | OCSF → OCSF+ refactor                                             | 3          | Tomer | Done   |
| CS-62 | Merge all 6 diagrams into G11_Assignment2.vpp                     | 2          | Jacob | Done   |
| CS-17 | Java project setup: Liberica JDK 25, OCSF, MySQL Connector/J      | 1          | Jacob | Done   |
| CS-63 | Server monitor JavaFX screen (mock data)                          | 2          | Jacob | Done   |
| CS-18 | MySQL schema crisissync_proto with Equipment table                | 3          | Or    | Done   |
| CS-19 | Server DAO for Equipment with PreparedStatement                   | 6          | Or    | Done   |

### Sprint 4 (13.12 – 17.12)

**Sprint Goal:** a working 4-station prototype (1 server + 3 clients) with live broadcast and race-condition locking in MySQL, the final documentation, and the Assignment 2 submission.

| Issue | Task                                                                           | Est. hours | Owner | Status |
| ----- | ------------------------------------------------------------------------------ | ---------- | ----- | ------ |
| CS-20 | Concurrency control: pessimistic locking (`SELECT … FOR UPDATE`)               | 1          | Tomer | Done   |
| CS-21 | OCSF server: reserve request and locking (race condition)                      | 4          | Dima  | Done   |
| CS-22 | Server monitor UI: connected clients and concurrency log                       | 5          | Jacob | Done   |
| CS-64 | Connect the server to ResourceDAO                                              | 5          | Jacob | Done   |
| CS-74 | Allow log row wraparound in server screen log                                  | 1          | Jacob | Done   |
| CS-66 | Client login screen (CS-23)                                                    | 4          | Itay  | Done   |
| CS-67 | Connect to the server from the login screen (CS-23)                            | 6          | Itay  | Done   |
| CS-68 | Equipment TableView and update form (CS-24)                                    | 1          | Itay  | Done   |
| CS-69 | Load and update the equipment pool through the server (CS-24)                  | 5          | Itay  | Done   |
| CS-25 | Client feedback: success message, Conflict alert, auto-refresh                 | 4          | Or    | Done   |
| CS-27 | Rehearse the 4-machine defense scenario                                        | 3          | Or    | Done   |
| CS-26 | Build G11_Prototype_Server.jar and G11_Prototype_Client.jar                    | 2          | Jacob | Done   |
| CS-29 | ARCHITECTURE.md: team, diagrams, design pattern, race-condition mechanism      | 1          | Tomer | Done   |
| CS-71 | Update the VPP and images and compare against architecture                     | 3          | Tomer | Done   |
| CS-75 | Add documentation to the code where it is missing                              | 1          | Tomer | Done   |
| CS-76 | Add showSuccess / showConflict to ClientListener in the .vpp and class_ecb.png | 3          | Tomer | Done   |
| CS-28 | SPRINT_BACKLOG.md: final sprint goals, hours, owners and status                | 3          | Dima  | Done   |
| CS-31 | Update .gitignore to the course list                                           | 1          | Dima  | Done   |

CS-23 (client login screen) and CS-24 (client equipment table) are covered by their sub-issues CS-66 – CS-69.

## Workload per member (estimated hours)

| Member | Sprint 1 | Sprint 2 | Sprint 3 | Sprint 4 | Total |
| ------ | -------- | -------- | -------- | -------- | ----- |
| Tomer  | 3        | 9        | 11       | 9        | 32    |
| Dima   | 7        | 11       | 0        | 8        | 26    |
| Jacob  | 0        | 6        | 5        | 13       | 24    |
| Itay   | 2        | 0        | 7        | 16       | 25    |
| Or     | 0        | 0        | 9        | 7        | 16    |

Or joined the team on 1.12 (Sprint 2), so their load starts in Sprint 3.
