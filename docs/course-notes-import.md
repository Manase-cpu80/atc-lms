# Course notes import

The importer reads an external tab-separated manifest and the existing `modules/ict.yml` catalogue. It creates one approved demo lecturer for each distinct module in the manifest, assigns a new curriculum module to that account when the module does not already exist, and adds PDF lessons to an `Imported course notes` section. New lessons remain drafts. Existing instructors and module assignments are never replaced.

## Manifest format

Keep the manifest and source PDFs outside this repository. Use UTF-8 TSV with this exact header:

```text
track	semester	module	relativePath
bcs-7-1	1	Programming in C	SEMESTER I\C PROGRAMMING\lecture-notes.pdf
bcs-7-2	3	OOP Using Java	OOP in JAVA\Notes\java-notes.pdf
```

`bcs-7-1` accepts semesters 1 and 2. `bcs-7-2` accepts semester 3. Module names must exactly match the Bachelor of Computer Science entries in `ict.yml`. Digital Logic source files, if approved after content screening, use the catalogue module name `Digital Electronics`.

## Dry run

From the project root, run the app with the local profile and the three explicit paths:

```powershell
$env:SPRING_PROFILES_ACTIVE = 'local'
java -jar target/lms-0.1.0.jar --spring.main.web-application-type=none --import-course-notes --dry-run `
  "--manifest=$env:TEMP\approved-notes.tsv" `
  '--root-7-1=D:\LEARNING\BACHELORS COMP SCI FIRST YEAR' `
  '--root-7-2=D:\LEARNING 2'
```

Dry run is the default. It checks PDF type, size, readable extracted text, conservative personal-information/assessment/book indicators, module names, and existing assignments. A scanned PDF without readable extracted text is marked unverified and skipped. The scanner does not OCR page images.

## Import

Only after reviewing the final dry-run list, set `DB_URL`, `DB_USER`, `DB_PASSWORD`, and `DEMO_LECTURER_PASSWORD` in the process environment, then use the same command with `--execute-import` instead of `--dry-run`. The importer does not print these values. It refuses an existing module assigned to a different lecturer and leaves the assignment unchanged. It also refuses to repurpose a non-demo account whose email matches a demo account.

The command is safe to rerun with the same manifest: duplicate PDF content in the manifest is kept once, and an identical PDF already in the target module is not added again.
