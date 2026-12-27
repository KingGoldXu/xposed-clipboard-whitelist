package sh.tablet.bgclipboard;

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

import io.github.libxposed.api.XposedModule;
import io.github.libxposed.api.XposedModuleInterface.SystemServerStartingParam;

/**
 * Entry class of the module, registered in {@code META-INF/xposed/java_init.list}.
 * <p>
 * Grants clipboard read access to whitelisted packages by hooking
 * {@code com.android.server.clipboard.ClipboardService#isDefaultIme(int, String)}
 * in the system server process.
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

    @Override
    public void onSystemServerStarting(@NonNull SystemServerStartingParam param) {
        // 1. Load the allow list written by the module's UI, and keep it in sync.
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

        // 2. Hook ClipboardService.isDefaultIme to let whitelisted packages read the clipboard.
        try {
            Class<?> clazz = Class.forName(
                    "com.android.server.clipboard.ClipboardService", true, param.getClassLoader());
            Method method = clazz.getDeclaredMethod("isDefaultIme", int.class, String.class);
            try {
                method.setAccessible(true);
            } catch (Throwable ignored) {
            }
            hook(method).intercept(chain -> {
                String packageName = (String) chain.getArg(1);
                return allowedPackages.contains(packageName);
            });
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "Failed to hook ClipboardService.isDefaultIme", t);
        }
    }

    private void updateAllowList(SharedPreferences prefs) {
        String json = prefs.getString(KEY_ALLOW_LIST, null);
        if (json == null) {
            allowedPackages = new ArrayList<>(DEFAULT_PACKAGES);
            return;
        }
        try {
            List<String> list = gson.fromJson(json, listType);
            if (list != null) {
                allowedPackages = new ArrayList<>(list);
            }
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "Failed to parse allow list", t);
        }
    }
}
