package dev.tinyasr.app;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.File;
import java.util.List;

final class Prefs {
    static SharedPreferences get(Context c) {
        return c.getSharedPreferences("voice", Context.MODE_PRIVATE);
    }

    /** The chosen pack, or the first one installed; null if there is none. */
    static File pack(Context c) {
        List<File> packs = ModelStore.packs(c);
        String name = get(c).getString("pack", "");
        for (File f : packs) {
            if (f.getName().equals(name)) return f;
        }
        return packs.isEmpty() ? null : packs.get(0);
    }
}
