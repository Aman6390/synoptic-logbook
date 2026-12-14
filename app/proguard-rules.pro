# Persisted SharedPreferences enums (resolved via valueOf / values)
-keep enum com.synoptic.logbook.FKey { *; }
-keep enum com.synoptic.logbook.AppThemeMode { *; }
-keep enum com.synoptic.logbook.CustomFieldType { *; }
-keep enum com.synoptic.logbook.OktaThumbDock { *; }
-keep enum com.synoptic.logbook.EditableOptionCategory { *; }

# Room Database, DAO, Entity & ViewModel
-keep class com.synoptic.logbook.AppDatabase { *; }
-keep class com.synoptic.logbook.AppDatabase_Impl { *; }
-keep class com.synoptic.logbook.WeatherObservationEntity { *; }
-keep interface com.synoptic.logbook.ObservationDao { *; }
-keep class com.synoptic.logbook.ObservationViewModel { public <init>(android.app.Application); }
