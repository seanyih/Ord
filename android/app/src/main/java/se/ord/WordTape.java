package se.ord;

import android.animation.*;
import android.view.*;
import android.view.animation.DecelerateInterpolator;
import java.util.function.IntConsumer;

final class WordTape extends ViewGroup {
    private final IntConsumer move;
    private int start, end;
    private float offset, down;
    private ValueAnimator motion;
    private boolean dragging;

    WordTape(MainActivity owner, IntConsumer move) {
        super(owner);
        this.move = move;
        setFocusable(true);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        setAccessibilityDelegate(new AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View v, android.view.accessibility.AccessibilityNodeInfo n) {
                super.onInitializeAccessibilityNodeInfo(v,n);
                n.setScrollable(true);
                n.addAction(4096);
                n.addAction(8192);
            }
            @Override public boolean performAccessibilityAction(View v,int action,android.os.Bundle args) {
                if (action == 4096 || action == 8192) {
                    settle(action == 4096 ? 1 : -1);
                    return true;
                }
                return super.performAccessibilityAction(v,action,args);
            }
        });
    }

    void bind(View previous, View current, View next, int direction) {
        stop();
        removeAllViews();
        previous.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        next.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        addView(previous);
        addView(current);
        addView(next);
        offset = direction < 0 ? Float.MAX_VALUE : 0;
    }

    @Override protected void onMeasure(int width, int height) {
        int w = MeasureSpec.getSize(width), h = MeasureSpec.getSize(height);
        setMeasuredDimension(w,h);
        for (int i=0; i<getChildCount(); i++) {
            View child = getChildAt(i);
            child.measure(width, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
            child.measure(width, MeasureSpec.makeMeasureSpec(Math.max(h,child.getMeasuredHeight()), MeasureSpec.EXACTLY));
        }
    }

    @Override protected void onLayout(boolean changed,int left,int top,int right,int bottom) {
        if (getChildCount()!=3) return;
        start = -getChildAt(0).getMeasuredHeight();
        int y = start;
        for (int i=0; i<3; i++) {
            View v = getChildAt(i);
            v.layout(0,y,getWidth(),y+v.getMeasuredHeight());
            y += v.getMeasuredHeight();
        }
        end = getChildAt(1).getMeasuredHeight();
        position(Math.min(offset, end-getHeight()));
    }

    private void position(float y) {
        offset = Math.max(-getHeight(), Math.min(y, end));
        scrollTo(0, Math.round(offset));
    }
    private void stop() {
        dragging = false;
        if (motion != null) {
            motion.removeAllListeners();
            motion.cancel();
            motion = null;
        }
    }
    private void settle(int delta) {
        stop();
        float goal = delta > 0 ? end : delta < 0 ? -getHeight()
                : Math.max(0, Math.min(offset, end-getHeight()));
        motion = ValueAnimator.ofFloat(offset, goal);
        motion.setDuration(150 + (long)(165 * Math.abs(goal-offset) / Math.max(1,getHeight())));
        motion.setInterpolator(new DecelerateInterpolator(1.6f));
        motion.addUpdateListener(a -> position((float)a.getAnimatedValue()));
        motion.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator a) {
                motion = null;
                if (delta != 0) move.accept(delta);
            }
        });
        motion.start();
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                stop();
                down = e.getY()+offset;
                dragging = true;
                return true;
            case MotionEvent.ACTION_MOVE:
                if (dragging) position(down-e.getY());
                return true;
            case MotionEvent.ACTION_UP:
                if (dragging) {
                    position(down-e.getY());
                    float threshold = .18f*getHeight();
                    settle(offset > end-getHeight()+threshold ? 1 : offset < -threshold ? -1 : 0);
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
            case MotionEvent.ACTION_POINTER_DOWN:
                if (dragging) settle(0);
                return true;
            default: return true;
        }
    }
}
