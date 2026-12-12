# UI formatters

`Formatters.kt` contains the shared `Fmt` object for distances, durations, pace, elevation, and activity dates.

## Activity dates

Call `Fmt.activityDate(timestampMillis)` with an epoch timestamp in milliseconds, such as `ActivityEntity.startedAt`.

The formatter uses the device time zone and Catalan labels:

- Today: `Avui, 07:12`
- Yesterday: `Ahir, 07:12`
- Two days ago: `Abans-d’ahir, 07:12`
- Other dates: a Catalan date including the year, followed by `HH:mm`.

Calendar dates determine the relative label, rather than elapsed 24-hour periods. Future dates use the full date format.

An optional `java.time.Clock` parameter allows deterministic tests and explicit time zones.

Store timestamps in the database, and format them when presenting activities. Do not persist relative labels: they become stale as the day changes. Screens kept open across midnight should refresh their labels.

`RecordingManager` uses this formatter when creating the finished activity summary. Feed and profile sample labels are still hardcoded; database-backed UI should call the same formatter when mapping timestamps to display values.
