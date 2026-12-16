id: calendar
module: calendar
permission: calendar:view
screens: calendar, /app/calendar
title: Calendar: adding events and reminders
keywords: calendar, event, events, add event, reminder, restock reminder, promotion, maintenance, meeting, other, start time, end time, all day, colour, notes, delete event
---
The **Calendar** page organizes shop events such as restocks, deliveries and promotions.

## Add an event
Needs the `calendar:edit` permission.
1. Tap **+ Add Event** (or **+ Add event on today** on mobile) and choose the day.
2. In **New event**, enter **Title** and **Start Time** (both required; validation message "Title and start time are required").
3. Choose an **Event Type**: **Restock reminder**, **Promotion**, **Maintenance**, **Meeting** or **Other**, pick a **Colour**, and optionally set **End Time**, tick **All Day** and add **Notes**.
4. Save the event.

## Edit or delete
Tap an event to open **Edit event**. Change any field and save, or tap **Delete** / **Delete event** and confirm removing it.

## Navigation and troubleshooting
- Use **Previous month** / **Next month** to change month. Days without events show "Nothing scheduled".
- "Failed to load events", "Failed to create event", "Failed to update event" or "Failed to delete event" - check your connection and retry.
- If **+ Add Event** is missing, your role lacks the `calendar:edit` permission - ask the shop owner.
