# Mobile BUILD 051 - goals and goal templates

Requires mobile BUILD 050. Goals now have inline search, category filtering, active/archived counts, compact cards with category artwork, target/recurrence and linked task count. Editing, archiving/restoring and deleting remain available. Existing deletion guard for linked tasks remains unchanged.

A full-screen themed editor mirrors the task editor, with name, description, category, daily/weekly/monthly recurrence, a 1–200 Pomodoro stepper, and a time estimate using the current configured focus duration. New goals default to 15 weekly Pomodoros (same as desktop). Optimistic version checking, archived state and previous target revisions are preserved. Unsaved changes prompt confirmation; failed saves retain the form. Drafts are in-memory.

74 built-in goal templates from the PC (Portuguese and English) use the shared template browser. Personal goal templates are stored separately from task templates, including target/period; they are not yet included in manual backup, reset or synchronization. The task event schema and public version remain unchanged.

Validation: 99 goal draft/template checks, 110 task template checks, 17 task draft checks, 29 planning checks, 24 category catalog checks, 15 category exchange checks, category icon tests and Java 11 syntax parse passed. Full Android Gradle build, physical-device UI, keyboard, rotation and sync still need validation. Next: goal details and period progress.
