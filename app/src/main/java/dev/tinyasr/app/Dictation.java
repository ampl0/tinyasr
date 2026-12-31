package dev.tinyasr.app;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;

import java.io.File;
import java.util.Arrays;

/**
 * One microphone-to-text session. Public methods are called on the main thread;
 * every engine call runs on the Engine thread, in the order submitted.
 */
final class Dictation {

    interface Listener {
        /** committed only grows; partial may still change. */
        void onText(String committed, String partial);

        void onDone(String text, String error);
    }

    private static Dictation active;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final MicCapture mic = new MicCapture();
    private final StringBuilder committed = new StringBuilder();
    private final Listener listener;
    private String partial = "";
    private String path;
    private long session;
    private boolean stopped;
    private volatile boolean cancelled;

    private Dictation(Listener listener) {
        this.listener = listener;
    }

    static void cancelActive() {
        if (active != null) active.cancel();
    }

    /** Returns null and reports through onDone if recording cannot start. */
    static Dictation start(Context context, String language, Listener listener) {
        cancelActive();
        File pack = Prefs.pack(context);
        String error = null;
        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            error = "Allow the microphone in the app";
        } else if (pack == null || !ModelStore.hasVad(context)) {
            error = "Import a .tzf model and silero_vad.onnx";
        }
        if (error != null) {
            listener.onDone("", error);
            return null;
        }
        Dictation d = new Dictation(listener);
        d.path = pack.getAbsolutePath();
        String wanted = language != null ? language
                : Prefs.get(context).getString("lang", "");
        d.run(h -> {
            String lang = Arrays.asList(h.langs()).contains(wanted) ? wanted : null;
            d.session = TinyAsr.nativeSessionNew(h.models(), lang, lang, 0);
            if (d.session == 0) throw new IllegalStateException("could not start the engine");
        });
        try {
            d.mic.start((pcm, length, level) -> {
                float[] samples = Engine.pcm16ToFloat(pcm, length);
                d.run(h -> {
                    if (d.session == 0 || d.cancelled) return;
                    d.read(TinyAsr.nativeSessionPush(d.session, samples, samples.length));
                });
            });
        } catch (RuntimeException e) {
            d.fail("Microphone unavailable");
            return null;
        }
        active = d;
        return d;
    }

    /** Stops recording and delivers the final text. */
    void stop() {
        if (stopped) return;
        stopped = true;
        mic.stop();
        run(h -> {
            if (session == 0) return;
            read(TinyAsr.nativeSessionFinish(session));
            free();
            String text = committed.toString();
            main.post(() -> {
                if (active == this) active = null;
                if (!cancelled) listener.onDone(text, null);
            });
        });
    }

    /** Stops without any further callbacks. */
    void cancel() {
        cancelled = true;
        stopped = true;
        mic.stop();
        if (active == this) active = null;
        run(h -> free());
    }

    private void run(Engine.Job job) {
        Engine.get().submit(path, job, error -> {
            if (error != null) main.post(() -> fail(error));
        });
    }

    private void fail(String error) {
        if (cancelled) return;
        cancel();
        listener.onDone("", error);
    }

    private void free() {
        if (session != 0) {
            TinyAsr.nativeSessionFree(session);
            session = 0;
        }
    }

    private void read(String json) throws Exception {
        boolean changed = Transcript.dispatch(json, new Transcript.Sink() {
            @Override
            public void commit(String text) {
                if (committed.length() > 0) committed.append(' ');
                committed.append(text);
                partial = "";
            }

            @Override
            public void partial(String text) {
                partial = text;
            }

            @Override
            public void language(String lang) {
            }
        });
        if (!changed) return;
        String c = committed.toString();
        String p = partial;
        main.post(() -> {
            if (!cancelled) listener.onText(c, p);
        });
    }
}
