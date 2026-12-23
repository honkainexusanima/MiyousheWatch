package com.miyoushe.watch;

import android.app.Activity;
import android.app.Application;
import android.content.ComponentCallbacks2;
import android.os.Bundle;

public class App extends Application {
    private static App instance;

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        CrashLog.install(this);
        Prefs.init(this);
        ImageLoader.configure();
        Community.init(this);
        CaptchaExt.init(this);
        Lang.init(this);
        IconSwitcher.ensure(this);
        Http.init(this);
        CheckInScheduler.ensure(this);
        Http.warmUp();
        Ui.applyMetrics(this);
        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            @Override public void onActivityCreated(Activity a, Bundle b) {}
            @Override public void onActivityStarted(Activity a) {}
            @Override public void onActivityResumed(Activity a) { FontManager.attach(a); }
            @Override public void onActivityPaused(Activity a) {}
            @Override public void onActivityStopped(Activity a) {}
            @Override public void onActivitySaveInstanceState(Activity a, Bundle b) {}
            @Override public void onActivityDestroyed(Activity a) { DownloadNotifier.clear(a); }
        });
    }

    public static App get() {
        return instance;
    }

    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        ImageLoader.trim(level);
    }

    @Override
    public void onLowMemory() {
        super.onLowMemory();
        ImageLoader.trim(ComponentCallbacks2.TRIM_MEMORY_COMPLETE);
    }
}
