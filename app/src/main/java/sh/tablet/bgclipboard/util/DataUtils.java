package sh.tablet.bgclipboard.util;

import android.content.SharedPreferences;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.ArrayList;

import io.github.libxposed.service.XposedService;
import sh.tablet.bgclipboard.App;

public class DataUtils {
    private static final String PREFS_GROUP = "packages";
    private static final String KEY_ALLOW_LIST = "allow_list";

    public static void saveData(ArrayList<String> data) {
        XposedService service = App.getService();
        if (service == null) {
            return;
        }
        try {
            SharedPreferences pref = service.getRemotePreferences(PREFS_GROUP);
            Gson gson = new Gson();
            String json = gson.toJson(data);
            pref.edit().putString(KEY_ALLOW_LIST, json).apply();
        } catch (Throwable ignored) {
        }
    }

    public static ArrayList<String> loadData() {
        XposedService service = App.getService();
        if (service == null) {
            return null;
        }
        try {
            SharedPreferences pref = service.getRemotePreferences(PREFS_GROUP);
            Gson gson = new Gson();
            String json = pref.getString(KEY_ALLOW_LIST, null);
            if (json == null) {
                return null;
            }
            Type type = new TypeToken<ArrayList<String>>() {}.getType();
            return gson.fromJson(json, type);
        } catch (Throwable t) {
            return null;
        }
    }
}
