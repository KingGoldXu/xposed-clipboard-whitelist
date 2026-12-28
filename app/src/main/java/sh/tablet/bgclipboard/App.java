package sh.tablet.bgclipboard;

import android.app.Application;

import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;

import io.github.libxposed.service.XposedService;
import io.github.libxposed.service.XposedServiceHelper;
import com.google.android.material.color.DynamicColors;

/**
 * Application entry that binds to the LSPosed framework service and exposes it
 * so the UI can write remote preferences (read by the module hook).
 */
public class App extends Application implements XposedServiceHelper.OnServiceListener {
    private static volatile XposedService sService;

    public static XposedService getService() {
        return sService;
    }

    public interface ServiceStateListener {
        void onServiceStateChanged(XposedService service);
    }

    private static final Set<ServiceStateListener> sListeners = new CopyOnWriteArraySet<>();

    public static void addServiceStateListener(ServiceStateListener listener) {
        sListeners.add(listener);
    }

    public static void removeServiceStateListener(ServiceStateListener listener) {
        sListeners.remove(listener);
    }

    private static void notifyServiceStateChanged(XposedService service) {
        for (ServiceStateListener listener : sListeners) {
            listener.onServiceStateChanged(service);
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        DynamicColors.applyToActivitiesIfAvailable(this);
        XposedServiceHelper.registerListener(this);
    }

    @Override
    public void onServiceBind(XposedService service) {
        sService = service;
        notifyServiceStateChanged(service);
    }

    @Override
    public void onServiceDied(XposedService service) {
        if (sService == service) {
            sService = null;
        }
        notifyServiceStateChanged(null);
    }
}
