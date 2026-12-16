-keepattributes Signature,RuntimeVisibleAnnotations,AnnotationDefault

-keep class com.hamric.core.network.model.** {
    <init>(...);
    <fields>;
    <methods>;
}

-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}
