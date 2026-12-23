package com.flashpeak.offline;
import android.app.Activity;
import android.content.Context;
import android.graphics.*;
import android.opengl.GLSurfaceView;
import android.os.Bundle;
import android.view.*;
import android.widget.FrameLayout;
import java.util.Locale;

public class MainActivity extends Activity {
    private GLSurfaceView glView;
    private ArenaRenderer renderer;
    private HudOverlay hud;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        FrameLayout root = new FrameLayout(this);
        glView = new GLSurfaceView(this);
        glView.setEGLContextClientVersion(2);
        hud = new HudOverlay(this);
        renderer = new ArenaRenderer((bl, rd, sec) -> runOnUiThread(() -> hud.setHud(bl, rd, sec)));
        glView.setRenderer(renderer);
        glView.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
        root.addView(glView); root.addView(hud);
        setContentView(root);
    }

    @Override protected void onResume() { super.onResume(); if (glView != null) glView.onResume(); }
    @Override protected void onPause() { if (glView != null) glView.onPause(); super.onPause(); }

    private class HudOverlay extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int blue, red, secLeft = 180, joyId = -1;
        private float kx, ky;

        HudOverlay(Context c) { super(c); }
        void setHud(int b, int r, int s) { blue = b; red = r; secLeft = s; invalidate(); }

        private float bx(int i) { return getWidth() * (i == 0 || i == 2 ? 0.89f : (i == 4 ? 0.66f : 0.77f)); }
        private float by(int i) { return getHeight() * (i == 0 ? 0.42f : (i == 1 ? 0.64f : (i == 2 ? 0.78f : (i == 3 ? 0.36f : 0.80f)))); }
        private float br() { return Math.min(getWidth(), getHeight()) * 0.095f; }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), bw = w * 0.28f, bh = h * 0.11f;
            float sx = (w - bw) * 0.5f, sy = h * 0.03f;
            p.setStyle(Paint.Style.FILL); p.setColor(0xAA0E1726);
            c.drawRoundRect(sx, sy, sx + bw, sy + bh, 18f, 18f, p);
            p.setColor(Color.WHITE); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(bh * 0.44f);
            c.drawText(String.format(Locale.US, "BLU %d  |  %d:%02d  |  %d RED", blue, secLeft / 60, secLeft % 60, red), w * 0.5f, sy + bh * 0.66f, p);

            float jx = w * 0.14f, jy = h * 0.72f, jr = Math.min(w, h) * 0.165f;
            p.setColor(0x55FFFFFF); c.drawCircle(jx, jy, jr, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(4f);
            p.setColor(0xBBFFFFFF); c.drawCircle(jx, jy, jr, p);
            p.setStyle(Paint.Style.FILL); p.setColor(0xCC22D3EE);
            c.drawCircle(jx + kx * jr * 0.6f, jy + ky * jr * 0.6f, jr * 0.4f, p);

            float r = br();
            for (int i = 0; i < 5; i++) {
                p.setColor(i == 0 ? 0xCCEF4444 : (i == 1 ? 0xCCF59E0B : (i == 2 ? 0xCC10B981 : (i == 3 ? 0xCC8B5CF6 : 0xCC0EA5E9))));
                c.drawCircle(bx(i), by(i), r, p);
                p.setColor(Color.WHITE); p.setTextSize(r * 0.31f);
                c.drawText(i == 0 ? "SHOOT" : (i == 1 ? "DASH" : (i == 2 ? "PASS" : (i == 3 ? "CURVE" : "TACKLE"))), bx(i), by(i) + r * 0.12f, p);
            }
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            int act = e.getActionMasked(), idx = e.getActionIndex(), id = e.getPointerId(idx);
            float jx = getWidth() * 0.14f, jy = getHeight() * 0.72f, jr = Math.min(getWidth(), getHeight()) * 0.165f;
            if (act == MotionEvent.ACTION_DOWN || act == MotionEvent.ACTION_POINTER_DOWN) {
                float x = e.getX(idx), y = e.getY(idx);
                if (x < getWidth() * 0.45f && joyId == -1) { joyId = id; joy(x, y, jx, jy, jr); }
                else for (int i = 0; i < 5; i++) {
                    if (Math.hypot(x - bx(i), y - by(i)) <= br() * 1.25f) {
                        if (i == 0) renderer.triggerShoot();
                        else if (i == 1) renderer.triggerDash();
                        else if (i == 2) renderer.triggerPass();
                        else if (i == 3) renderer.triggerCurve();
                        else renderer.triggerTackle();
                    }
                }
            } else if (act == MotionEvent.ACTION_MOVE) {
                for (int i = 0; i < e.getPointerCount(); i++)
                    if (e.getPointerId(i) == joyId) joy(e.getX(i), e.getY(i), jx, jy, jr);
            } else if ((act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_POINTER_UP || act == MotionEvent.ACTION_CANCEL) && id == joyId) {
                joyId = -1; kx = 0f; ky = 0f; renderer.setMoveInput(0f, 0f); invalidate();
            }
            return true;
        }

        private void joy(float x, float y, float jx, float jy, float jr) {
            float dx = (x - jx) / jr, dy = (y - jy) / jr, l = (float) Math.hypot(dx, dy);
            if (l > 1f) { dx /= l; dy /= l; }
            kx = dx; ky = dy; renderer.setMoveInput(dx, dy); invalidate();
        }
    }
}
