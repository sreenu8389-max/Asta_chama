# Keep line numbers for Google Play Console crash deobfuscation while hiding original file names.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Preserve annotations and generic signatures needed by Firebase Firestore CustomClassMapper.
-keepattributes RuntimeVisibleAnnotations,Signature,InnerClasses,EnclosingMethod

# Keep Firestore data models annotated with @Keep or @IgnoreExtraProperties and their members
# so Firestore toObject()/toObjects() and set() serialization work reliably under R8 obfuscation.
-keep @androidx.annotation.Keep class * {
    *;
}
-keep @com.google.firebase.firestore.IgnoreExtraProperties class * {
    *;
}
-keepclassmembers class * {
    @com.google.firebase.firestore.DocumentId *;
    @com.google.firebase.firestore.PropertyName *;
    @com.google.firebase.firestore.ServerTimestamp *;
    @com.google.firebase.firestore.Exclude *;
}

# Preserve enum values()/valueOf() for app enums resolved by name from DataStore and Firestore.
-keepclassmembers enum com.example.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# R8 Full Mode compatibility for transitive Room / WorkManager (pulled in by play-services-ads).
# Older consumer rules in room-runtime 2.2.5 and work-runtime 2.7.0 omit constructors, causing
# R8 Full Mode to strip WorkDatabase_Impl.<init>() and InputMerger.<init>() and crash on startup.
-keep class * extends androidx.room.RoomDatabase {
    <init>();
}
-keep class * extends androidx.work.InputMerger {
    <init>();
}
-keep class * extends androidx.work.Worker {
    <init>(...);
}
-keep class * implements androidx.versionedparcelable.VersionedParcelable {
    <init>();
}

