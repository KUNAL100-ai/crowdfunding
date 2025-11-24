# OnlineCrowdfundingPlatform — README

> Single-file Java Swing example project: a small GUI-based crowdfunding platform (source: `OnlineCrowdfundingPlatform.java`).

---

## Project overview

This project is a compact Java example that implements a simple **crowdfunding platform** with a Swing GUI, an embedded SQLite database, and an object-oriented design (DAO pattern, interfaces, exceptions). The code is structured as a single `.java` file containing multiple classes (for learning / assignment purposes) and compiled `.class` files are included along with a JDBC driver and sample databases.

Purpose: demonstrate OOP concepts, collections, basic database access (JDBC + SQLite), a GUI, and simple business logic (campaigns, users, donations).

---

## What I inspected

I inspected the uploaded ZIP at `/mnt/data/crowdfunding.zip`. The archive contains compiled classes, one primary Java source file (`OnlineCrowdfundingPlatform.java`), two SQLite DB files, and the SQLite JDBC JAR. The single Java source file contains the full implementation for the system.

---

## File / directory listing (from the ZIP)

```
Admin.class
AppException.class
Backer.class
Campaign.class
CampaignDAO.class
crowdfund.db
CrowdfundApp$1.class
CrowdfundApp$2.class
CrowdfundApp$3.class
CrowdfundApp$4.class
CrowdfundApp$5.class
CrowdfundApp$6.class
CrowdfundApp$7.class
CrowdfundApp.class
crowdfunding.db
Database.class
DatabaseHelper.class
Donation.class
DonationProcessor.class
InvalidOperationException.class
New.class
Notifiable.class
OnlineCrowdfundingPlatform.class
OnlineCrowdfundingPlatform.java
PlatformGUI$1.class
PlatformGUI.class
RegularUser.class
Repository.class
sqlite-jdbc-3.36.0.3.jar
User.class
UserDAO.class
```

**Notes:**

* Two SQLite DB files are present (`crowdfund.db`, `crowdfunding.db`) — likely pre-populated sample data.
* The `sqlite-jdbc-3.36.0.3.jar` provides the JDBC driver used to connect to SQLite if needed at runtime.
* Many `.class` files are present; the only available `.java` source is `OnlineCrowdfundingPlatform.java` which contains the implementation for the main classes and GUI.

---

## How to build & run (local Java environment)

**Requirements**

* Java 11+ (JDK)
* `sqlite-jdbc-3.36.0.3.jar` is included in the repo, but if you prefer use the system-provided driver ensure it is on the classpath.

**Compile** (if you want to rebuild from source):

```bash
# from project root where OnlineCrowdfundingPlatform.java exists
javac OnlineCrowdfundingPlatform.java
```

**Run**

```bash
# basic run (if you compiled) - include JDBC jar on classpath if required
java -cp .:sqlite-jdbc-3.36.0.3.jar OnlineCrowdfundingPlatform

# on Windows (class path separator is ; )
java -cp .;sqlite-jdbc-3.36.0.3.jar OnlineCrowdfundingPlatform
```

If you prefer to run the provided compiled classes, ensure the `.class` files are in the same directory and run the same `java -cp` command.

**Open the DB files**

You can open the included SQLite files with the `sqlite3` CLI or any GUI DB browser (DB Browser for SQLite):

```bash
sqlite3 crowdfunding.db
sqlite> .tables
sqlite> select * from campaigns limit 5;
```

---

## High-level architecture

The project is implemented as a set of classes inside a single Java file. The key architectural elements:

* **Model classes**: `User`, `RegularUser`, `Admin`, `Campaign`, `Donation`, `Backer` — these represent the domain data.
* **DAO / Repository**: `CampaignDAO`, `UserDAO`, `Repository`, `DatabaseHelper`, `Database` — handle persistence and JDBC operations to the SQLite DB.
* **Service / Processor**: `DonationProcessor` — encapsulates donation workflows, validation, and business rules.
* **GUI**: `PlatformGUI` (and nested listener classes) — implemented with Swing to provide a desktop UI for interacting with the platform.
* **Interfaces & Exceptions**: `Notifiable`, `AppException`, `InvalidOperationException` — show use of interfaces and custom exceptions.

The solution uses the **DAO pattern** for separating persistence code from domain logic and a simple **MVC-like** separation where GUI code interacts with DAOs to fetch/update model objects.

---

## Class-by-class explanation (summary)

> The `OnlineCrowdfundingPlatform.java` file defines the following core classes (extracted and summarized):

### `OnlineCrowdfundingPlatform` (main)

* Contains `main(...)` which initializes DB, DAO objects and launches the Swing GUI (`PlatformGUI`).
* Sets up sample data if databases are empty and wires components together.

### `AppException`

* Custom checked/unchecked exception class (used for application-level errors). Wraps and surfaces meaningful error messages.

### `Notifiable` (interface)

* Defines a contract for objects that can receive notifications (example method `notify(...)`). Used for decoupling notification logic.

### `RegularUser` and `Admin` (Users)

* `User` is the base model; `RegularUser` and `Admin` extend it.
* `Admin` likely has methods for approving/rejecting campaigns, while `RegularUser` can create campaigns, view, and donate.

### `Campaign`

* Model storing campaign attributes: `id`, `title`, `description`, `goal`, `funded` (current amount), `approved` (boolean), and getters.
* Holds simple business logic (e.g., check if fully funded) in helper methods.

### `Donation`

* Represents a donation: amount, donor (user id), campaign id, timestamp.
* Used by `DonationProcessor` to persist and apply donation amounts to campaigns.

### `DatabaseHelper` and `Database`

* Centralized DB connection handling: open/close connections, helper methods for queries and prepared statements.
* Encapsulates JDBC connection URL for the SQLite file and resource cleanup.

### `CampaignDAO` and `UserDAO`

* Data-access objects for CRUD operations on `Campaign` and `User` tables.
* Methods: `createCampaign(...)`, `getCampaignById(...)`, `updateCampaign(...)`, `listCampaigns(...)`, and similar for users.
* Use `Database`/`DatabaseHelper` for JDBC operations and map `ResultSet` rows to model objects.

### `PlatformGUI`

* Swing-based graphical interface.
* Contains components: windows, forms to create campaigns, lists to display campaigns, buttons for donate, approve, and user login flow.
* Uses inner classes for event listeners (the ZIP contains `PlatformGUI$1.class` etc.).

### `DonationProcessor`

* Coordinates donation workflow: validate donor and campaign, update campaign funded amount, persist `Donation`, and call DAO updates.
* May send notifications using `Notifiable` objects after successful donations.

### `Repository`, `CrowdfundApp`, `New`, and `Backer` classes

* Support classes used to organize sample data, bootstrapping, or specialized actor roles. `Backer` likely models a specific donor type.

---

## Important implementation details (observed)

* **Single-file teaching style**: The entire project is placed in one `.java` file (multiple top-level classes), which is fine for teaching but not recommended for production.
* **Persistence**: Uses SQLite and JDBC. The project includes `sqlite-jdbc-3.36.0.3.jar` which makes running easier.
* **GUI**: Uses Swing. This is synchronous and runs on the Event Dispatch Thread — any long-running DB operations should be executed off the EDT (the code may or may not do that; consider using `SwingWorker`).
* **Threading**: The project claims multithreading & synchronization demonstration; look for `synchronized` blocks or `Thread` usage inside `DonationProcessor` or DAOs.
* **Validation & Exceptions**: Business rules (goal checking, approval requirement) should throw `InvalidOperationException` or `AppException` when violated.

---

## How the classes interact (runtime flow)

1. **Start**: `main()` initializes `DatabaseHelper`, DAOs and GUI.
2. **Display**: `PlatformGUI` shows campaigns from `CampaignDAO.listCampaigns()`.
3. **Create campaign**: `RegularUser` fills a form -> GUI calls `CampaignDAO.createCampaign(...)` -> DB inserted.
4. **Donate**: GUI collects donation info -> `DonationProcessor.processDonation(...)` validates and updates campaign via `CampaignDAO.updateCampaign(...)` and inserts into `Donation` table.
5. **Notifications**: After key events (e.g., campaign funded), `Notifiable` callbacks are invoked to notify users/admins.

---

## Suggested improvements & best practices

* **Split into multiple source files**: one class per file (`model/`, `dao/`, `ui/`, `service/`) to improve maintainability.
* **Use connection pooling** for improved DB performance (HikariCP or another pool) — although for SQLite this is less critical.
* **Move long-running DB work off the EDT** using `SwingWorker` to avoid freezing the UI.
* **Add logging** (SLF4J + Logback) instead of `System.out` prints for better observability.
* **Add unit tests** (JUnit) for DAOs, processors, and model validation.
* **Handle SQL injection & resources**: ensure all SQL uses `PreparedStatement` and result sets / statements are closed in `finally` or try-with-resources.
* **Migrations**: manage schema with SQL migration files or a migration tool to evolve DB schemas safely.

---

## Quick troubleshooting

* If `ClassNotFoundException: org.sqlite.JDBC` occurs, run with the JDBC jar on the classpath: `java -cp .:sqlite-jdbc-3.36.0.3.jar OnlineCrowdfundingPlatform`.
* If the GUI opens but DB queries fail, check that the SQLite DB files (`crowdfunding.db` / `crowdfund.db`) are readable and their schema matches DAO expectations.
