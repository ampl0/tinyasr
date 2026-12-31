package dev.tinyasr.app;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.RemoteException;
import android.speech.RecognitionService;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;

import java.util.ArrayList;
import java.util.Collections;

/** The phone's speech recognizer, for keyboards and apps that use SpeechRecognizer. */
public class TinyAsrRecognitionService extends RecognitionService {

    private final Handler main = new Handler(Looper.getMainLooper());
    private Dictation dictation;
    private Runnable timeout;
    private Runnable limit;

    @Override
    protected void onStartListening(Intent intent, Callback callback) {
        ModelStore.dir(this);
        clearTimers();
        String tag = intent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE);
        String lang = tag == null ? null : tag.split("[-_]")[0];
        timeout = this::finishListening;
        limit = this::finishListening;
        dictation = Dictation.start(this, lang, new Dictation.Listener() {
            @Override
            public void onText(String committed, String partial) {
                main.removeCallbacks(timeout);
                main.postDelayed(timeout, 3000);
                send(() -> callback.partialResults(bundle((committed + " " + partial).trim())));
            }

            @Override
            public void onDone(String text, String error) {
                clearTimers();
                dictation = null;
                send(() -> {
                    if (error != null) callback.error(SpeechRecognizer.ERROR_CLIENT);
                    else if (text.isEmpty()) callback.error(SpeechRecognizer.ERROR_NO_MATCH);
                    else callback.results(bundle(text));
                });
            }
        });
        if (dictation == null) return;
        send(() -> {
            callback.readyForSpeech(new Bundle());
            callback.beginningOfSpeech();
        });
        main.postDelayed(timeout, 8000);
        main.postDelayed(limit, 60000);
    }

    @Override
    protected void onStopListening(Callback callback) {
        finishListening();
    }

    @Override
    protected void onCancel(Callback callback) {
        clearTimers();
        if (dictation != null) dictation.cancel();
        dictation = null;
    }

    private void finishListening() {
        clearTimers();
        if (dictation != null) dictation.stop();
    }

    private void clearTimers() {
        if (timeout != null) main.removeCallbacks(timeout);
        if (limit != null) main.removeCallbacks(limit);
    }

    private static Bundle bundle(String text) {
        Bundle b = new Bundle();
        b.putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION,
                new ArrayList<>(Collections.singletonList(text)));
        return b;
    }

    private interface Call {
        void run() throws RemoteException;
    }

    private static void send(Call call) {
        try {
            call.run();
        } catch (RemoteException ignored) {
            // the client is gone
        }
    }
}
