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

## System settings

Use **System** to set the college name shown in the shared navigation, upload a PNG or JPEG logo (up to 1 MB and 2048 by 2048 pixels), reset to the installed ATC logo, choose the current active semester, and set the PDF note upload limit from 1 to 5 MB. Uploaded logo versions and notes are stored in the database, so they survive redeploys; resetting the logo deactivates the prior image without erasing it. The storage total counts saved logo and PDF note bytes; it excludes database indexes, other records and backups. The privacy notice is available from the System page.

Before enabling authenticator sign-in for administrators, set `ADMIN_MFA_ENCRYPTION_KEY` in the deployment environment to a long random secret (at least 32 characters). Keep the same value across restarts and back it up in the deployment secret manager; changing or losing it prevents saved authenticator secrets from being decrypted. Administrators should save their one-time recovery codes securely during setup. Active-session tracking is in application memory, so ending other sessions is limited to the running application instance.

## Operations

Before a release that changes the database, take a PostgreSQL custom-format backup and verify that the backup file is non-empty. Keep it outside the repository in encrypted storage with restricted access. See [database backup and restore](database-backup-restore.md). Never put database credentials, backup files, user CSV files or one-time links in source control or support tickets.
