# Mobile BUILD 048 - task list and filters

Requires mobile BUILD 047. Adds inline text search, four status filters with counts (overdue is a subset of pending), category and priority selectors, date filter via the existing calendar (collapsed by default), clear filters, and compact task cards with category art, status, priority, due date and linked goal. Edit/delete actions moved to the card menu; full descriptions remain accessible when editing. Dashboard uses the same cards. New task controls use the existing theme and current UI language. No changes to persistence, event payloads, sync protocol, or public release version.

Validation: Java 11 syntax parse, 29 planning checks, 24 catalog checks, 15 category exchange checks and category art tests passed. Android Gradle compilation, visual layout, keyboard interaction and physical-device synchronization require local verification.

Next: BUILD 049 - task creation/editing.
