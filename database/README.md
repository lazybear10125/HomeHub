# Database Scripts & Schema Source of Truth

## Runtime Schema Source of Truth
- **JPA Entities (`backend/src/main/java/com/buildingcare/entity/`)** combined with `spring.jpa.hibernate.ddl-auto=update` (configured via `JPA_DDL_AUTO`) manage schema evolution on MariaDB/MySQL at runtime.
- **PostgreSQL (`PostgresSchemaHardener`):** On PostgreSQL deployments (e.g., Render), `PostgresSchemaHardener` applies idempotent constraint/index hardening on startup.
- **Versioned SQL Migrations (`backend/src/main/resources/db/migration/`):** Reference SQL migration scripts (`mysql/` and `postgresql/`, `V1`–`V10`) aligned with the entity model.

## Contents of This Directory (`database/`)
- `apartment_management.sql`: Full reference SQL dump for manual local setup.
- `migrations/`: Standalone historical SQL patch scripts for manual DB maintenance.
