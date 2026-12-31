package dev.tinyasr.app;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.widget.Button;

/** Tap to start and tap again to stop, or hold and release. */
@SuppressLint("ViewConstructor")
final class MicButton extends Button {

    interface Actions {
        boolean isListening();

        void start();

        void stop();
    }

    private final Actions actions;
    private long downAt;
    private boolean startedByThisPress;

    MicButton(Context context, Actions actions) {
        super(context);
        this.actions = actions;
        setGravity(Gravity.CENTER);
        setAllCaps(false);
        setTextSize(16);
        setTextColor(0xffffffff);
        show(false);
    }

    void show(boolean listening) {
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(listening ? 0xffd93025 : 0xff1a73e8);
        setBackground(circle);
        setText(listening ? "Stop" : "Talk");
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downAt = SystemClock.elapsedRealtime();
                startedByThisPress = !actions.isListening();
                if (startedByThisPress) actions.start();
                else actions.stop();
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (startedByThisPress && SystemClock.elapsedRealtime() - downAt > 400) {
                    actions.stop();
                }
                return true;
            default:
                return true;
        }
    }

    /** Accessibility services click instead of touching. */
    @Override
    public boolean performClick() {
        super.performClick();
        if (actions.isListening()) actions.stop();
        else actions.start();
        return true;
    }
}
