# Mobile BUILD 050 - task templates

Requires mobile BUILD 049. The task editor now switches between the form and a template browser. 90 built-in task templates mirror the PC catalog (10 categories), with Portuguese and English names/descriptions. Filter by category, search in both languages, and switch between all and personal templates. Results load in groups of 20. Applying a template changes title, description, category and priority only; goal, due date and task completion state remain unchanged. Existing nonempty text prompts confirmation.

Save a draft or an existing task as a reusable personal template without creating another task. Personal templates preserve custom content, category and priority; exact duplicates are ignored. Delete personal templates individually; built-ins are read-only. Personal templates are stored locally in an atomic properties file, separate from the event database (max. 500), and corrupted files are not overwritten. They are not yet synced with the PC or included in FocusFlow's manual backup/reset flow. Goal templates are reserved for the upcoming goal stage.

Validation: 110 template, 17 task draft, 29 planning, 24 category catalog, 15 category exchange checks and the category icon test passed; Java 11 syntax parsed. Android Gradle build and on-device visual/keyboard testing remain pending.
