package sh.tablet.bgclipboard;

import android.app.AppOpsManager;
import android.content.ClipData;
import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import androidx.annotation.NonNull;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Method;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import io.github.libxposed.api.XposedInterface.ExceptionMode;
import io.github.libxposed.api.XposedModule;
import io.github.libxposed.api.XposedModuleInterface.ModuleLoadedParam;
import io.github.libxposed.api.XposedModuleInterface.SystemServerStartingParam;

/**
 * Entry class of the module, registered in {@code META-INF/xposed/java_init.list}.
 * <p>
 * Grants clipboard read access to whitelisted packages by hooking
 * {@code com.android.server.clipboard.ClipboardService#isDefaultIme(int, String)}
 * in the system server process, plus an OPPO/ColorOS-specific extension hook.
 */
public class BGClipboard extends XposedModule {
    private static final String TAG = "BGClipboard";
    private static final String PREFS_GROUP = "packages";
    private static final String KEY_ALLOW_LIST = "allow_list";
    private static final List<String> DEFAULT_PACKAGES =
            new ArrayList<>(Arrays.asList("com.fooview.android.fooview", "com.baidu.input_oppo"));

    private final Gson gson = new Gson();
    private final Type listType = new TypeToken<ArrayList<String>>() {}.getType();
    private volatile List<String> allowedPackages = new ArrayList<>(DEFAULT_PACKAGES);

    /** Debug-only log: writes to both logcat (tag "BGClipboard") and the Xposed log. */
    private void debug(String msg) {
        if (BuildConfig.DEBUG) {
            Log.i(TAG, msg);
            log(Log.INFO, TAG, msg);
        }
    }

    @Override
    public void onModuleLoaded(@NonNull ModuleLoadedParam param) {
        debug("onModuleLoaded: process=" + param.getProcessName()
                + ", systemServer=" + param.isSystemServer()
                + ", framework=" + getFrameworkName() + " (api " + getApiVersion() + ")");
    }

    @Override
    public void onSystemServerStarting(@NonNull SystemServerStartingParam param) {
        debug("onSystemServerStarting: preparing hooks");

        loadAllowList();

        // Core AOSP hook (always installed first).
        hookIsDefaultIme(param.getClassLoader());

        // OPPO/ColorOS extension hook (optional, every failure safely falls back).
        hookOppoClipboardService(param.getClassLoader());
    }

    private void loadAllowList() {
        try {
            SharedPreferences prefs = getRemotePreferences(PREFS_GROUP);
            updateAllowList(prefs);
            prefs.registerOnSharedPreferenceChangeListener((sp, key) -> {
                if (KEY_ALLOW_LIST.equals(key)) {
                    updateAllowList(sp);
                }
            });
        } catch (Throwable t) {
            log(Log.WARN, TAG, "Cannot read remote preferences, using defaults", t);
        }
    }

    private void hookIsDefaultIme(ClassLoader classLoader) {
        try {
            Class<?> clazz = Class.forName(
                    "com.android.server.clipboard.ClipboardService", true, classLoader);
            Method method = clazz.getDeclaredMethod("isDefaultIme", int.class, String.class);
            try {
                method.setAccessible(true);
            } catch (Throwable ignored) {
            }
            hook(method).intercept(chain -> {
                String packageName = (String) chain.getArg(1);
                boolean allowed = allowedPackages.contains(packageName);
                if (BuildConfig.DEBUG) {
                    int userId = (Integer) chain.getArg(0);
                    debug("isDefaultIme(userId=" + userId + ", pkg=" + packageName
                            + ") -> " + allowed + (allowed ? " [WHITELISTED]" : " [denied]"));
                }
                return allowed;
            });
            debug("HOOK INSTALLED on com.android.server.clipboard.ClipboardService#isDefaultIme(int, String)");
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "Failed to hook ClipboardService.isDefaultIme", t);
            debug("HOOK FAILED isDefaultIme: " + t);
        }
    }

    /**
     * OPPO/OnePlus/realme ColorOS hook. On these devices the clipboard read goes through an
     * additional OEM gate {@code ClipboardServiceExtImpl#hookGetPrimaryClipResult}. This hook
     * returns the original ClipData for whitelisted packages.
     *
     * Every step degrades gracefully: class missing / signature changed / install failure all
     * fall back to the core {@link #hookIsDefaultIme} hook without crashing system_server.
     */
    private void hookOppoClipboardService(ClassLoader classLoader) {
        // Step 1: locate the OEM class (absent on non-ColorOS devices).
        Class<?> clazz;
        try {
            clazz = Class.forName(
                    "com.android.server.clipboard.ClipboardServiceExtImpl", false, classLoader);
        } catch (ClassNotFoundException e) {
            debug("OPPO/ColorOS ClipboardServiceExtImpl not found — skip OPPO hook (non-ColorOS device?)");
            return;
        }

        // Step 2: locate the method with the exact ColorOS14 signature.
        Method method;
        try {
            method = clazz.getDeclaredMethod("hookGetPrimaryClipResult",
                    Context.class,
                    ClipData.class,
                    AppOpsManager.class,
                    String.class,
                    int.class,
                    int.class,
                    int.class,
                    int.class);
        } catch (NoSuchMethodException e) {
            debug("OPPO/ColorOS hookGetPrimaryClipResult signature mismatch — skip OPPO hook: " + e.getMessage());
            return;
        }

        // Step 3: install the hook. Callback errors are contained (PROTECTIVE mode + try/catch).
        try {
            try {
                method.setAccessible(true);
            } catch (Throwable ignored) {
            }
            hook(method)
                    .setExceptionMode(ExceptionMode.PROTECTIVE)
                    .intercept(chain -> {
                        Object originalResult = chain.proceed();
                        try {
                            String packageName = (String) chain.getArg(3);
                            if (allowedPackages.contains(packageName)) {
                                debug("OPPO hookGetPrimaryClipResult: whitelisted pkg=" + packageName
                                        + ", returning ClipData");
                                return chain.getArg(1);
                            }
                        } catch (Throwable t) {
                            log(Log.ERROR, TAG, "OPPO hookGetPrimaryClipResult after-hook failed", t);
                        }
                        return originalResult;
                    });
            debug("HOOK INSTALLED on ClipboardServiceExtImpl#hookGetPrimaryClipResult (OPPO/ColorOS)");
        } catch (Throwable t) {
            debug("OPPO/ColorOS hook install failed — fallback to AOSP isDefaultIme only: " + t);
        }
    }

    private void updateAllowList(SharedPreferences prefs) {
        String json = prefs.getString(KEY_ALLOW_LIST, null);
        if (json == null) {
            allowedPackages = new ArrayList<>(DEFAULT_PACKAGES);
            debug("allow list empty, using defaults: " + allowedPackages);
            return;
        }
        try {
            List<String> list = gson.fromJson(json, listType);
            if (list != null) {
                allowedPackages = new ArrayList<>(list);
                debug("allow list loaded: " + allowedPackages);
            }
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "Failed to parse allow list", t);
        }
    }
}
