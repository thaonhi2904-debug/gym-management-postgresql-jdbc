# Gym Management System (PostgreSQL 3NF & Java JDBC)

A relational database and data-access project modeling a gym operations system with **10 normalized tables (3NF)**, **table-per-type ISA inheritance**, **historic pricing**, explicit referential integrity rules, and a pure **Java + JDBC** DAO/DTO layer featuring an ACID-compliant multi-table transaction.

## Architecture & Diagrams

### Entity-Relationship Diagram (10 Tables, 3NF & ISA)
![ER Diagram](docs/images/er_diagram.png)

### Atomic Renewal Transaction (`COMMIT` vs `ROLLBACK`)
![Renewal Transaction Sequence Diagram](docs/images/04_renew_transaction.png)

## Key Technical Highlights

* **Normalized Schema (`sql/schema.sql`):** 10 tables covering Staff & Trainers (`staff`, `personal_trainer`), Members & Subscriptions (`member`, `membership_plan`, `subscription`), and Equipment & Maintenance (`equipment`, `machines`, `weight_category`, `weights`, `maintenance_log`).
* **Table-per-Type ISA Inheritance:** Models `personal_trainer` (`1:1` with `staff`) and `machines` / `weights` (`1:1` with `equipment`) with `ON DELETE CASCADE` on subtype links, `RESTRICT` on business history links, and `SET NULL` where optional references apply.
* **Historic Pricing & Constraints:** Captures `paid_amount` at transaction time in `subscription` and enforces domain invariants via `CHECK`, `UNIQUE`, and foreign-key constraints alongside B+-tree indexes.
* **Pure JDBC DAO/DTO Layer (No ORM):** Separates immutable DTOs (`src/dto/`) from SQL access (`src/dao/`) using parameterized `PreparedStatement` queries and `try-with-resources`.
* **Concurrency-Safe Transaction:** `SubscriptionDao.renewSubscriptionAndActivateMember` disables auto-commit, acquires a row-level lock with `SELECT ... FOR UPDATE`, reads the authoritative plan price from `membership_plan`, inserts the subscription, activates the member, commits on success, rolls back on failure, and restores the original auto-commit state in `finally`.

## Project Structure

```text
GymManagementProject/
├── diagrams/               # PlantUML source diagrams (.puml)
├── docs/images/            # ER & sequence diagrams rendered for README
├── lib/                    # PostgreSQL JDBC driver (.jar)
├── sql/
│   ├── schema.sql          # DDL: 10 tables, constraints, indexes
│   └── seed_dml.sql        # Seed data for local testing
├── src/
│   ├── dao/                # MemberDao, MembershipPlanDao, SubscriptionDao
│   ├── dto/                # MemberDto, MembershipPlanDto, SubscriptionDto
│   ├── Database.java       # Env-driven JDBC connection helper
│   └── Main.java           # End-to-end CRUD & transaction demo
├── docker-compose.yml      # Local PostgreSQL 17 + auto-init scripts
└── .gitignore
```

## Quick Start

### 1. Start PostgreSQL with Docker
```bash
docker compose up -d
```
On first startup, PostgreSQL creates `gym_db` (`postgres` / `postgres`) and automatically runs `sql/schema.sql` followed by `sql/seed_dml.sql`.

### 2. Compile & Run (PowerShell)
```powershell
javac -encoding UTF-8 -cp "lib\postgresql-42.7.4.jar" -d out (Get-ChildItem -Recurse src\*.java).FullName
java -Dstdout.encoding=UTF-8 -Dfile.encoding=UTF-8 -cp "out;lib\postgresql-42.7.4.jar" Main
```

Optional environment overrides:
* `DB_URL` (default: `jdbc:postgresql://localhost:5432/gym_db`)
* `DB_USER` (default: `postgres`)
* `DB_PASSWORD` (default: `postgres`)

## Notes

* PlantUML sources are kept in `diagrams/` for reproducibility.
* If you rename either PNG file in `docs/images/`, update the corresponding Markdown image path above.