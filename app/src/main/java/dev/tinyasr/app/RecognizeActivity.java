package dev.tinyasr.app;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;

/** Popup for apps and keyboards that ask for speech with RECOGNIZE_SPEECH. */
public class RecognizeActivity extends Activity
        implements MicButton.Actions, Dictation.Listener {

    private Dictation dictation;
    private MicButton mic;
    private TextView status;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        float dp = getResources().getDisplayMetrics().density;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        int pad = (int) (24 * dp);
        root.setPadding(pad, pad, pad, pad);
        status = new TextView(this);
        status.setGravity(Gravity.CENTER);
        status.setMinWidth((int) (240 * dp));
        root.addView(status);
        mic = new MicButton(this, this);
        root.addView(mic, new LinearLayout.LayoutParams((int) (96 * dp), (int) (96 * dp)));
        setContentView(root);
        start();
    }

    @Override
    public boolean isListening() {
        return dictation != null;
    }

    @Override
    public void start() {
        ModelStore.dir(this);
        status.setText("Listening");
        dictation = Dictation.start(this, null, this);
        mic.show(dictation != null);
    }

    @Override
    public void stop() {
        if (dictation != null) dictation.stop();
    }

    @Override
    public void onText(String committed, String partial) {
        status.setText((committed + " " + partial).trim());
    }

    @Override
    public void onDone(String text, String error) {
        dictation = null;
        mic.show(false);
        if (error != null) {
            status.setText(error);
            return;
        }
        setResult(RESULT_OK, new Intent().putStringArrayListExtra(
                RecognizerIntent.EXTRA_RESULTS,
                new ArrayList<>(Collections.singletonList(text))));
        finish();
    }

    @Override
    protected void onStop() {
        if (dictation != null) dictation.cancel();
        dictation = null;
        mic.show(false);
        super.onStop();
    }
}
