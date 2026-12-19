package com.miyoushe.watch;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.ViewConfiguration;
import android.widget.ImageView;

/**
 * 单指可操作的图片查看器：
 * - 单指拖动平移；
 * - 长按后上下拖动无级缩放；
 * - 双击在适应屏幕 / 2.5 倍之间切换；
 * - 双指捏合也兼容。
 */
public class ZoomImageView extends ImageView {
    public interface OnZoomListener {
        void onZoom(float factor);
    }

    private static final float MAX_FACTOR = 6f;
    private final Matrix matrix = new Matrix();
    private final RectF rect = new RectF();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final GestureDetector gestures;
    private final ScaleGestureDetector scaleDetector;
    private final int touchSlop;

    private float baseScale = 1f;
    private float currentScale = 1f;
    private float lastX;
    private float lastY;
    private float downX;
    private float downY;
    private boolean zoomGesture;
    private OnZoomListener listener;

    private final Runnable zoomLongPress = () -> {
        zoomGesture = true;
        performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
    };

    public ZoomImageView(Context c) {
        super(c);
        setScaleType(ScaleType.MATRIX);
        setBackgroundColor(0xFF000000);
        touchSlop = ViewConfiguration.get(c).getScaledTouchSlop();
        gestures = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDoubleTap(MotionEvent e) {
                setZoomFactor(getZoomFactor() > 1.15f ? 1f : 2.5f);
                return true;
            }
        });
        scaleDetector = new ScaleGestureDetector(c,
                new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    @Override
                    public boolean onScale(ScaleGestureDetector detector) {
                        if (baseScale <= 0) return false;
                        float target = currentScale * detector.getScaleFactor();
                        setAbsoluteScale(target);
                        return true;
                    }
                });
    }

    public void setOnZoomListener(OnZoomListener l) {
        listener = l;
    }

    @Override
    public void setImageBitmap(Bitmap bm) {
        super.setImageBitmap(bm);
        post(this::fitToView);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        fitToView();
    }

    private void fitToView() {
        if (getDrawable() == null || getWidth() <= 0 || getHeight() <= 0) return;
        float dw = getDrawable().getIntrinsicWidth();
        float dh = getDrawable().getIntrinsicHeight();
        if (dw <= 0 || dh <= 0) return;
        float vw = getWidth();
        float vh = getHeight();
        baseScale = Math.min(vw / dw, vh / dh);
        currentScale = baseScale;
        matrix.reset();
        matrix.setScale(baseScale, baseScale);
        matrix.postTranslate((vw - dw * baseScale) / 2f, (vh - dh * baseScale) / 2f);
        setImageMatrix(matrix);
        notifyZoom();
    }

    public float getZoomFactor() {
        return baseScale <= 0 ? 1f : currentScale / baseScale;
    }

    public void setZoomFactor(float factor) {
        if (baseScale <= 0) return;
        setAbsoluteScale(baseScale * Math.max(1f, Math.min(MAX_FACTOR, factor)));
    }

    private void setAbsoluteScale(float target) {
        if (baseScale <= 0 || getWidth() <= 0 || getHeight() <= 0) return;
        target = Math.max(baseScale, Math.min(baseScale * MAX_FACTOR, target));
        if (currentScale <= 0) currentScale = baseScale;
        float ratio = target / currentScale;
        matrix.postScale(ratio, ratio, getWidth() / 2f, getHeight() / 2f);
        currentScale = target;
        clamp();
        setImageMatrix(matrix);
        notifyZoom();
    }

    private void panBy(float dx, float dy) {
        if (getZoomFactor() <= 1.01f) return;
        matrix.postTranslate(dx, dy);
        clamp();
        setImageMatrix(matrix);
    }

    private void clamp() {
        if (getDrawable() == null) return;
        float dw = getDrawable().getIntrinsicWidth();
        float dh = getDrawable().getIntrinsicHeight();
        rect.set(0, 0, dw, dh);
        matrix.mapRect(rect);
        float vw = getWidth();
        float vh = getHeight();
        float dx = 0;
        float dy = 0;
        if (rect.width() <= vw) dx = (vw - rect.width()) / 2f - rect.left;
        else if (rect.left > 0) dx = -rect.left;
        else if (rect.right < vw) dx = vw - rect.right;
        if (rect.height() <= vh) dy = (vh - rect.height()) / 2f - rect.top;
        else if (rect.top > 0) dy = -rect.top;
        else if (rect.bottom < vh) dy = vh - rect.bottom;
        if (dx != 0 || dy != 0) matrix.postTranslate(dx, dy);
    }

    private void notifyZoom() {
        if (listener != null) listener.onZoom(getZoomFactor());
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        gestures.onTouchEvent(e);
        scaleDetector.onTouchEvent(e);
        if (e.getPointerCount() > 1) {
            handler.removeCallbacks(zoomLongPress);
            zoomGesture = false;
            lastX = e.getX();
            lastY = e.getY();
            return true;
        }
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                lastX = downX = e.getX();
                lastY = downY = e.getY();
                zoomGesture = false;
                handler.postDelayed(zoomLongPress, ViewConfiguration.getLongPressTimeout() + 80);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!zoomGesture && (Math.abs(e.getX() - downX) > touchSlop
                        || Math.abs(e.getY() - downY) > touchSlop)) {
                    handler.removeCallbacks(zoomLongPress);
                }
                if (zoomGesture) {
                    float dy = lastY - e.getY();
                    setZoomFactor(getZoomFactor() + dy / Math.max(1f, getHeight()) * 1.4f);
                } else {
                    panBy(e.getX() - lastX, e.getY() - lastY);
                }
                lastX = e.getX();
                lastY = e.getY();
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                handler.removeCallbacks(zoomLongPress);
                zoomGesture = false;
                return true;
        }
        return super.onTouchEvent(e);
    }
}
