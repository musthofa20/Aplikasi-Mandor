# MANDOR — Project Instructions (`GEMINI.md`)

Workspace root for **MANDOR** (*Manajemen Absensi, Gaji, dan Tunjangan BBM*), an offline-first single-device Android application.

## Current Repository State

- Git repository and Sprint 1 Android project (`app/`, `gradle/`, `settings.gradle.kts`, `build.gradle.kts`) have been scaffolded in the workspace alongside [PRD_MANDOR_v1.0.md](./PRD_MANDOR_v1.0.md).
- Treat `PRD_MANDOR_v1.0.md` (v1.0, 17 December 2026) as the authoritative baseline for product scope, business rules, data schema, and MVP acceptance criteria.

## Target Tech Stack

- **Platform / Language**: Android, Kotlin
- **UI**: Jetpack Compose (Indonesian UI language)
- **Architecture**: MVVM (`ViewModel` + Kotlin `Flow`)
- **Local Persistence**: SQLite via Room (foreign keys enabled), DataStore for preferences
- **DI**: Hilt (optional based on complexity)
- **System Integrations**: Android Sharesheet / Share Intent (e.g., WhatsApp), Storage Access Framework (SAF) for local backup/restore

## Core Constraints & Business Rules

1. **Strictly Offline & Single-Device**: No backend, server, cloud storage, or multi-device sync.
2. **No Project/Location Tracking**: Do not add project names, work locations, GPS, or shifts. Moving between sites in one day still equals one `HADIR` day.
3. **One Attendance Per Worker Per Day (`BR-001`)**: Enforce `UNIQUE(employee_id, attendance_date)`.
4. **Paid Status (`BR-003`)**: Only `HADIR` (`PRESENT`) pays 100% of daily salary; `SAKIT` (`SICK`), `IZIN` (`PERMIT`), `ALPHA` (`ABSENT`), and `LIBUR` (`HOLIDAY`) pay `Rp0`.
5. **Effective-Dated Salary & Snapshots (`BR-004`)**:
   - Store salary changes in `employee_salary_history` with `effective_date`.
   - When recording attendance, store the applicable daily wage as `daily_salary_snapshot` on `attendances` so future raises never alter past recaps.
   - Retroactive salary changes affecting existing attendance require explicit user confirmation and an `audit_logs` entry.
6. **Separate BBM Allowance (`BR-005`)**: `fuel_transactions` allow unlimited entries per worker per day and must always be totaled and displayed separately from salary (`Total Biaya = Total Gaji + Total BBM`).
7. **Data Integrity & Types (`NFR-004`, `Section 10.7`)**:
   - Represent IDR amounts as integers (never floating point).
   - Store business dates as local `YYYY-MM-DD` strings (`Asia/Jakarta` timezone) and technical timestamps consistently (UTC epoch or ISO-8601).
   - Deactivate (`is_active = false`) instead of hard-deleting workers or salary records referenced by transactions.
   - Wrap critical writes and backup restores in database transactions.

## Planned Tables (`Section 10`)

- `employees`
- `employee_salary_history`
- `attendances`
- `fuel_transactions`
- `audit_logs`
- `app_settings`

## Changes Requiring Product Owner Approval (`Section 17`)

Do not introduce any of the following without explicit approval:
- Project or work-location fields
- Multiple attendance records per worker per day
- Paying statuses other than `HADIR`
- Changing the effective-date salary mechanism
- Server or cross-device sync
- Merging BBM into salary
