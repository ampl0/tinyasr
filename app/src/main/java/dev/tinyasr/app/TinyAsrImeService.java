package dev.tinyasr.app;

import android.content.Intent;
import android.inputmethodservice.InputMethodService;
import android.os.Build;
import android.os.IBinder;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class TinyAsrImeService extends InputMethodService
        implements MicButton.Actions, Dictation.Listener {

    private Dictation dictation;
    private MicButton mic;
    private TextView status;
    private int written;
    private String lead = "";

    @Override
    public View onCreateInputView() {
        float dp = getResources().getDisplayMetrics().density;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setBackgroundColor(0xff202124);
        int pad = (int) (12 * dp);
        root.setPadding(pad, pad, pad, pad);

        status = new TextView(this);
        status.setTextColor(0xffffffff);
        status.setGravity(Gravity.CENTER);
        status.setText("Tap or hold to talk");
        root.addView(status);

        mic = new MicButton(this, this);
        root.addView(mic, new LinearLayout.LayoutParams((int) (96 * dp), (int) (96 * dp)));

        LinearLayout row = new LinearLayout(this);
        key(row, "Keyboard", v -> back());
        key(row, "Space", v -> type(" "));
        key(row, "\u232b", v -> sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL));
        key(row, "Enter", v -> sendKeyChar('\n'));
        key(row, "Settings", v -> openSettings());
        root.addView(row, new LinearLayout.LayoutParams(-1, -2));
        return root;
    }

    private void key(LinearLayout row, String label, View.OnClickListener action) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(12);
        b.setOnClickListener(action);
        row.addView(b, new LinearLayout.LayoutParams(0, -2, 1));
    }

    @Override
    public boolean onEvaluateFullscreenMode() {
        return false;
    }

    @Override
    public boolean isListening() {
        return dictation != null;
    }

    @Override
    public void start() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        if (isPassword(getCurrentInputEditorInfo())) {
            status.setText("Voice is off in password fields");
            return;
        }
        ModelStore.dir(this);
        CharSequence before = ic.getTextBeforeCursor(1, 0);
        lead = before == null || before.length() == 0
                || Character.isWhitespace(before.charAt(0)) ? "" : " ";
        written = 0;
        status.setText("Listening");
        dictation = Dictation.start(this, null, this);
        mic.show(dictation != null);
    }

    @Override
    public void stop() {
        if (dictation == null) return;
        status.setText("Finishing");
        dictation.stop();
    }

    @Override
    public void onText(String committed, String partial) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        ic.beginBatchEdit();
        if (committed.length() > written) {
            ic.commitText(lead + committed.substring(written), 1);
            written = committed.length();
            lead = "";
        }
        String tail = partial.isEmpty() ? ""
                : lead + (written > 0 ? " " : "") + partial;
        ic.setComposingText(tail, 1);
        ic.endBatchEdit();
    }

    @Override
    public void onDone(String text, String error) {
        if (error == null) onText(text, "");
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) ic.finishComposingText();
        dictation = null;
        mic.show(false);
        status.setText(error == null ? "Tap or hold to talk" : error);
    }

    @Override
    public void onFinishInputView(boolean finishingInput) {
        if (dictation != null) {
            dictation.cancel();
            dictation = null;
            InputConnection ic = getCurrentInputConnection();
            if (ic != null) ic.finishComposingText();
            mic.show(false);
            status.setText("Tap or hold to talk");
        }
        super.onFinishInputView(finishingInput);
    }

    private void type(String text) {
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) ic.commitText(text, 1);
    }

    @SuppressWarnings("deprecation")
    private void back() {
        if (Build.VERSION.SDK_INT >= 28) {
            if (!switchToPreviousInputMethod()) pick();
            return;
        }
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        IBinder token = getWindow().getWindow().getAttributes().token;
        if (!imm.switchToLastInputMethod(token)) pick();
    }

    private void pick() {
        ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).showInputMethodPicker();
    }

    private void openSettings() {
        startActivity(new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    private static boolean isPassword(EditorInfo info) {
        if (info == null) return false;
        int cls = info.inputType & InputType.TYPE_MASK_CLASS;
        int var = info.inputType & InputType.TYPE_MASK_VARIATION;
        if (cls == InputType.TYPE_CLASS_NUMBER) {
            return var == InputType.TYPE_NUMBER_VARIATION_PASSWORD;
        }
        return cls == InputType.TYPE_CLASS_TEXT
                && (var == InputType.TYPE_TEXT_VARIATION_PASSWORD
                || var == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                || var == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD);
    }
}
