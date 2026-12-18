# Mobile BUILD 049 - task editor

Requires mobile BUILD 048. Task create/edit now uses a themed native full-screen dialog with an independently scrollable form and fixed save/cancel footer. Information, organization and planning sections; category icons, linked goal selector (existing archived or unavailable goal retained), date picker, today/tomorrow shortcuts, clear date, three colored exclusive priority choices. Inline validation for title and description; unsaved-change confirmation on cancel; database save failure retains the draft on screen. Existing task completion state and optimistic version checks are maintained. The existing goal editor is not redesigned yet. Templates are planned for BUILD 050.

The storage schema, sync protocol, public version and signing configuration remain unchanged. Unchanged legacy long descriptions and category IDs are preserved rather than truncated or normalized on edit.

Validation: Java 11 syntax parsed. MobileTaskDraft 17 checks, MobilePlanning 29 checks, MobileCategoryCatalog 24 checks, CategoryExchange 15 checks and category art tests passed. Android Gradle build and real-device interaction (including keyboard, back navigation, rotation and display insets) not tested. Draft is in-memory; persistence across Android process recreation is not implemented.
