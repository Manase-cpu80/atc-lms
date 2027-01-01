# ATC Learning administrator guide

## Access and account safety

Sign in with an administrator account created by an authorized administrator. The application does not offer public admin registration. Keep credentials private and use the account directory to review roles, approval state and enabled status. Administrators cannot disable their own account or the last enabled administrator. Lecturer rejection removes the pending account; confirm before using it.

## Academic setup and modules

Use **Academic setup** to add, edit, archive or restore departments, programmes, academic years and semesters. Archiving hides an item from new selections while preserving its record. Use **Modules** to create and edit curriculum modules, filter the list, assign an approved lecturer, change an assignment or remove it. Archived modules and their lessons are retained.

## Users and CSV

The Users directory supports search, role/status filters and pagination. Open a user to edit the supported profile fields, enable or disable access, or issue a one-time password setup link. Links expire after 30 minutes and are shown only in the response where they are issued; share them privately.

CSV imports are limited to 5 MB and 1,000 rows. Upload a UTF-8 file, choose the account type, review every row, then confirm. Valid rows are rechecked for duplicates at import time. Lecturers remain pending approval. Each imported account receives a one-time setup link so the user chooses a password. CSV exports do not include password hashes and prefix formula-like values for spreadsheet safety.

## Announcements, reports and audit

Administrators may post to everyone or one module. Approved lecturers may post only to their assigned modules. The report page shows real programme enrolments and lesson completion records. Quiz reports are unavailable until the application has quiz and result records. The audit log records successful administrator write requests without request fields, passwords or reset tokens.

## Operations

Before a release that changes the database, take a PostgreSQL custom-format backup and verify that the backup file is non-empty. Keep it outside the repository in encrypted storage with restricted access. See [database backup and restore](database-backup-restore.md). Never put database credentials, backup files, user CSV files or one-time links in source control or support tickets.
