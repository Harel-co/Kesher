
# Kesher's own entry points, which the platform instantiates by name and R8 cannot see.
-keep class com.harelco.kesher.KesherApp { *; }
-keep class com.harelco.kesher.MainActivity { *; }
-keep class com.harelco.kesher.car.** { *; }
-keep class com.harelco.kesher.service.BlockScreeningService { *; }
-keep class com.harelco.kesher.util.ReminderReceiver { *; }
-keep class com.harelco.kesher.widget.FavoritesWidgetProvider { *; }
-keep class * extends androidx.car.app.CarAppService { *; }
-keep class * extends android.telecom.CallScreeningService { *; }
-keep class * extends android.appwidget.AppWidgetProvider { *; }
-keep class * extends android.content.BroadcastReceiver { *; }
