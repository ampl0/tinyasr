package dev.tinyasr.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** Setup screen: permissions, keyboard, and local models. */
public class MainActivity extends Activity {

    private TextView models;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (24 * getResources().getDisplayMetrics().density);
        root.setPadding(pad, pad, pad, pad);
        root.setFitsSystemWindows(true);

        button(root, "1. Allow microphone", v ->
                requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1));
        button(root, "2. Enable voice keyboard", v ->
                open(Settings.ACTION_INPUT_METHOD_SETTINGS));
        button(root, "3. Set as system voice input", v ->
                open(Settings.ACTION_VOICE_INPUT_SETTINGS));
        button(root, "Import model files", v -> pickFiles());
        button(root, "Change model", v -> chooseModel());
        models = new TextView(this);
        root.addView(models);

        EditText lang = new EditText(this);
        lang.setHint("Language code, e.g. en (blank = auto)");
        lang.setSingleLine();
        lang.setText(Prefs.get(this).getString("lang", ""));
        lang.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void afterTextChanged(Editable s) {
                Prefs.get(MainActivity.this).edit()
                        .putString("lang", s.toString().trim().toLowerCase(java.util.Locale.ROOT))
                        .apply();
            }
        });
        root.addView(lang);

        EditText test = new EditText(this);
        test.setHint("Test here");
        root.addView(test);
        button(root, "Switch keyboard", v ->
                ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
                        .showInputMethodPicker());

        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);
        setContentView(scroll);
        refresh();
    }

    private void button(LinearLayout root, String label, View.OnClickListener action) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setOnClickListener(action);
        root.addView(b);
    }

    private void open(String action) {
        try {
            startActivity(new Intent(action));
        } catch (RuntimeException e) {
            toast("This phone hides that screen");
        }
    }

    private void refresh() {
        File pack = Prefs.pack(this);
        models.setText("Model: " + (pack == null ? "none" : pack.getName())
                + "\nVAD: " + (ModelStore.hasVad(this) ? "ok" : "missing"));
    }

    private void pickFiles() {
        startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("*/*")
                .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true), 2);
    }

    private void chooseModel() {
        List<File> packs = ModelStore.packs(this);
        String[] names = new String[packs.size()];
        for (int i = 0; i < names.length; i++) names[i] = packs.get(i).getName();
        if (names.length == 0) {
            toast("Import a .tzf model first");
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Model")
                .setItems(names, (d, i) -> {
                    Prefs.get(this).edit().putString("pack", names[i]).apply();
                    refresh();
                })
                .show();
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        if (request != 2 || result != RESULT_OK || data == null) return;
        List<Uri> uris = new ArrayList<>();
        ClipData clip = data.getClipData();
        if (clip != null) {
            for (int i = 0; i < clip.getItemCount(); i++) uris.add(clip.getItemAt(i).getUri());
        } else if (data.getData() != null) {
            uris.add(data.getData());
        }
        Dictation.cancelActive();
        models.setText("Importing");
        new Thread(() -> {
            String message = "Imported";
            for (Uri uri : uris) {
                try {
                    ModelStore.importUri(getApplicationContext(), uri);
                } catch (Exception e) {
                    message = e.getMessage();
                }
            }
            String done = message;
            // Drop the resident model so a replaced file is read again.
            Engine.get().unload(() -> runOnUiThread(() -> {
                toast(done);
                refresh();
            }));
        }).start();
    }

    private void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_LONG).show();
    }
}
