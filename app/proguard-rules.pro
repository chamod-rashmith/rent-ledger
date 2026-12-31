# RentLedger R8 Full-Mode Rules
# Follows Android App Optimization keep-rules best practices:
# narrow, targeted rules only (no broad package wildcards).

# Preserve line numbers for stack-trace retracing via mapping.txt without leaking source filenames.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Firestore reflection-mapped entity models in com.example.data.
# Each entity carries @Keep and @IgnoreExtraProperties; explicitly retain
# constructors, fields, and getter/setter methods under R8 full mode.
-keepclassmembers @com.google.firebase.firestore.IgnoreExtraProperties class com.example.data.* {
    <init>(...);
    <fields>;
    public *** get*(...);
    public boolean is*(...);
    public void set*(...);
}

# WorkManager instantiates RentReminderWorker reflectively via (Context, WorkerParameters).
-keepclassmembers class com.example.notifications.RentReminderWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Remove verbose/debug/info log calls from release builds while keeping Log.w / Log.e
# for structured FirestoreErrorHandler diagnostics.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
