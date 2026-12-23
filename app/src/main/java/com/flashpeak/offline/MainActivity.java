package com.flashpeak.offline;

import android.app.Activity;
import android.opengl.GLSurfaceView;
import android.os.Bundle;
import android.view.MotionEvent;

public class MainActivity extends Activity {
    private GLSurfaceView glView;
    private ArenaRenderer renderer;
    private int movePointerId = -1;
    private float joyStartX, joyStartY;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        glView = new GLSurfaceView(this);
        glView.setEGLContextClientVersion(2);
        renderer = new ArenaRenderer();
        glView.setRenderer(renderer);
        glView.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
        setContentView(glView);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        int idx = e.getActionIndex();
        int id = e.getPointerId(idx);
        float x = e.getX(idx);
        float y = e.getY(idx);
        float w = glView.getWidth();
        float h = glView.getHeight();

        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            if (x < w * 0.5f && movePointerId == -1) {
                movePointerId = id;
                joyStartX = x;
                joyStartY = y;
            } else if (x >= w * 0.5f) {
                if (y < h * 0.35f) {
                    renderer.triggerShoot();
                } else if (y < h * 0.68f) {
                    renderer.triggerDash();
                } else {
                    renderer.triggerPass();
                }
            }
        } else if (action == MotionEvent.ACTION_MOVE) {
            for (int i = 0; i < e.getPointerCount(); i++) {
                if (e.getPointerId(i) == movePointerId) {
                    float dx = (e.getX(i) - joyStartX) / 120f;
                    float dy = (e.getY(i) - joyStartY) / 120f;
                    float len = (float) Math.hypot(dx, dy);
                    if (len > 1f) {
                        dx /= len;
                        dy /= len;
                    }
                    renderer.setMoveInput(dx, dy);
                }
            }
        } else if (action == MotionEvent.ACTION_UP
                || action == MotionEvent.ACTION_POINTER_UP
                || action == MotionEvent.ACTION_CANCEL) {
            if (id == movePointerId) {
                movePointerId = -1;
                renderer.setMoveInput(0f, 0f);
            }
        }
        return true;
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (glView != null) glView.onResume();
    }

    @Override
    protected void onPause() {
        if (glView != null) glView.onPause();
        super.onPause();
    }
}
