# These draft objects are restored from SavedStateHandle via Java serialization.
-keep class com.jhouanese.cue.ui.screens.TaskEditSession { *; }
-keep class com.jhouanese.cue.domain.model.TaskDetailsDraft { *; }
-keep class com.jhouanese.cue.domain.model.DraftSubtask { *; }

# Glance persists the provider class name across APK updates and uses it in updateAll.
-keep class com.jhouanese.cue.widget.TodayWidget { public <init>(); }
-keep class com.jhouanese.cue.widget.AllTasksWidget { public <init>(); }

# WorkManager creates this merger reflectively before running a Glance session.
-keep class androidx.work.OverwritingInputMerger { public <init>(); }
