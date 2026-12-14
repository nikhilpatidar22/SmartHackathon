# Database migrations

These files are the **single source of truth** for the database schema.

They are written for PostgreSQL 13+ (Supabase uses PostgreSQL 15/16) and use
only portable SQL. They are applied in version order:

| Version | File | Contents |
| ------- | ---- | -------- |
| V1 | `V1__create_users_profiles_and_auth.sql` | `users`, `profiles`, `auth_sessions`, `revoked_access_tokens` |
| V2 | `V2__create_core_domain_schema.sql` | hackathons, problem statements, registrations, teams, projects, submissions, judging, scores, announcements |

## How they are run

`main-backend/pom.xml` copies this directory into the Spring Boot classpath
(`db/migration`), and Flyway runs the migrations when the Spring Boot app
starts. This means:

* Running Spring Boot once creates/updates the schema.
* Flyway records applied versions in `flyway_schema_history`, so migrations are
  never applied twice.
* **Do not** create tables with `ddl-auto=update`. JPA is configured with
  `ddl-auto=validate` so entity mismatches are caught at startup.

## Supabase notes

* Run the migrations against the **direct** database connection or the
  **session-mode pooler** port (`5432`), not the transaction-mode pooler
  (`6543`), because Flyway needs a long-lived connection for advisory locks.
* Enable `DB_SSL=true` in the auth service and use `sslmode=require` in the
  Spring JDBC URL.
* Applying migrations with Flyway does **not** require Supabase Auth or the
  `service_role` key. Use the database password / least-privilege SQL role.

## Applying manually (optional)

If you ever need to inspect or apply a migration by hand, run it in the
Supabase SQL editor in order. Prefer Flyway so that `flyway_schema_history`
stays consistent.
