# 裁剪未使用代码 + 合并包名/放宽访问限制，体积更小；功能不变。
-dontwarn **
-allowaccessmodification
-mergeinterfacesaggressively
-repackageclasses ''
-keep public class * extends android.app.Activity
# 只保留类名给清单用；框架回调按签名保留，其余成员可裁剪/内联。
-keepclassmembers class * extends android.app.Activity {
    public void on*(...);
    protected void on*(...);
    public boolean on*(...);
    public void setContentView(...);
    public void addContentView(...);
}
-keep public class * extends android.app.Application { *; }
-keep public class * extends android.app.Service { *; }
-keep public class * extends android.content.BroadcastReceiver { *; }
-keep public class * extends android.content.ContentProvider { *; }
-keep class com.miyoushe.watch.App { *; }
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
# WebView JS 桥接：R8 会剥掉注解并把方法改名，导致页面调用 bridge.xxx 报 "is not a function"。
-keepattributes *Annotation*
-keepattributes JavascriptInterface
-keep class com.miyoushe.watch.VenusCaptcha$Host$Bridge { *; }
