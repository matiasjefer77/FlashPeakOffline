package com.flashpeak.offline;

import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

public class ArenaRenderer implements GLSurfaceView.Renderer {
    private static final float HW = 14f, HL = 22f, GW = 4.2f;
    private static final float[] KX = {0f, -5f, 5f, 0f, -5f, 5f};
    private static final float[] KZ = {6f, 12f, 12f, -6f, -12f, -12f};
    private static final String VS = "uniform mat4 uMVP;attribute vec3 aPos;void main(){gl_Position=uMVP*vec4(aPos,1.0);}";
    private static final String FS = "precision mediump float;uniform vec4 uColor;void main(){gl_FragColor=uColor;}";

    private final float[] proj = new float[16], view = new float[16], vp = new float[16], mod = new float[16], mvp = new float[16];
    private final float[] px = KX.clone(), pz = KZ.clone();
    private final float[] fx = {0f, 0f, 0f, 0f, 0f, 0f}, fz = {-1f, -1f, -1f, 1f, 1f, 1f}, dash = new float[6];
    private int prog, aPos, uMvp, uCol, owner = -1;
    private FloatBuffer cubeBuf;
    private float bx, by = 0.45f, bz, bvx, bvy, bvz, cd;
    private volatile float inX, inY;
    private volatile boolean rShoot, rPass, rDash;
    private long lastNs;

    public void setMoveInput(float x, float y) { inX = x; inY = y; }
    public void triggerShoot() { rShoot = true; }
    public void triggerPass() { rPass = true; }
    public void triggerDash() { rDash = true; }

    @Override
    public void onSurfaceCreated(GL10 gl, EGLConfig cfg) {
        GLES20.glClearColor(0.08f, 0.14f, 0.22f, 1f);
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        prog = GLES20.glCreateProgram();
        GLES20.glAttachShader(prog, sh(GLES20.GL_VERTEX_SHADER, VS));
        GLES20.glAttachShader(prog, sh(GLES20.GL_FRAGMENT_SHADER, FS));
        GLES20.glLinkProgram(prog);
        aPos = GLES20.glGetAttribLocation(prog, "aPos");
        uMvp = GLES20.glGetUniformLocation(prog, "uMVP");
        uCol = GLES20.glGetUniformLocation(prog, "uColor");
        float[] c = {
            -0.5f,-0.5f, 0.5f, 0.5f,-0.5f, 0.5f, 0.5f, 0.5f, 0.5f,-0.5f,-0.5f, 0.5f, 0.5f, 0.5f, 0.5f,-0.5f, 0.5f, 0.5f,
            -0.5f,-0.5f,-0.5f,-0.5f, 0.5f,-0.5f, 0.5f, 0.5f,-0.5f,-0.5f,-0.5f,-0.5f, 0.5f, 0.5f,-0.5f, 0.5f,-0.5f,-0.5f,
            -0.5f, 0.5f,-0.5f,-0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f,-0.5f, 0.5f,-0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f,-0.5f,
            -0.5f,-0.5f,-0.5f, 0.5f,-0.5f,-0.5f, 0.5f,-0.5f, 0.5f,-0.5f,-0.5f,-0.5f, 0.5f,-0.5f, 0.5f,-0.5f,-0.5f, 0.5f,
             0.5f,-0.5f,-0.5f, 0.5f, 0.5f,-0.5f, 0.5f, 0.5f, 0.5f, 0.5f,-0.5f,-0.5f, 0.5f, 0.5f, 0.5f, 0.5f,-0.5f, 0.5f,
            -0.5f,-0.5f,-0.5f,-0.5f,-0.5f, 0.5f,-0.5f, 0.5f, 0.5f,-0.5f,-0.5f,-0.5f,-0.5f, 0.5f, 0.5f,-0.5f, 0.5f,-0.5f
        };
        cubeBuf = ByteBuffer.allocateDirect(c.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        cubeBuf.put(c).position(0);
        lastNs = System.nanoTime();
    }

    @Override
    public void onSurfaceChanged(GL10 gl, int w, int h) {
        GLES20.glViewport(0, 0, w, h);
        Matrix.perspectiveM(proj, 0, 58f, (float) w / Math.max(1, h), 0.5f, 120f);
    }

    @Override
    public void onDrawFrame(GL10 gl) {
        long now = System.nanoTime();
        step(Math.min(0.05f, (now - lastNs) / 1_000_000_000f));
        lastNs = now;
        Matrix.setLookAtM(view, 0, px[0] - fx[0] * 6.5f, 3.8f, pz[0] - fz[0] * 6.5f,
                px[0] * 0.7f + bx * 0.3f, 1f, pz[0] * 0.7f + bz * 0.3f, 0f, 1f, 0f);
        Matrix.multiplyMM(vp, 0, proj, 0, view, 0);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
        GLES20.glUseProgram(prog);
        GLES20.glEnableVertexAttribArray(aPos);
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 0, cubeBuf);
        box(0f, -0.1f, 0f, HW * 2f, 0.2f, HL * 2f, 0.14f, 0.52f, 0.24f);
        box(0f, 0.01f, 0f, HW * 2f, 0.02f, 0.18f, 0.95f, 0.95f, 0.95f);
        box(0f, 1.4f, -HL, GW * 2f, 2.8f, 0.3f, 0.9f, 0.9f, 0.95f);
        box(0f, 1.4f, HL, GW * 2f, 2.8f, 0.3f, 0.9f, 0.9f, 0.95f);
        for (int i = 0; i < 6; i++) {
            float r = i == 0 ? 0.15f : (i < 3 ? 0.12f : 0.92f);
            float g = i == 0 ? 0.85f : (i < 3 ? 0.42f : 0.22f);
            float b = i == 0 ? 1.0f : (i < 3 ? 0.95f : 0.25f);
            box(px[i], 0.9f, pz[i], 0.88f, 1.8f, 0.88f, r, g, b);
        }
        box(bx, by, bz, 0.55f, 0.55f, 0.55f, 1f, 0.92f, 0.2f);
        GLES20.glDisableVertexAttribArray(aPos);
    }

    private void step(float dt) {
        if (cd > 0f) cd -= dt;
        for (int i = 0; i < 6; i++) if (dash[i] > 0f) dash[i] -= dt;
        if (rDash) { rDash = false; dash[0] = 0.22f; }
        move(0, inX, inY, dt);
        if (owner == 0) {
            if (rShoot) { rShoot = false; kick(fx[0], fz[0], 25f, 5.2f); }
            else if (rPass) {
                rPass = false;
                int m = dist(0, 1) < dist(0, 2) ? 1 : 2;
                float dx = px[m] - px[0], dz = pz[m] - pz[0];
                float l = Math.max(0.01f, (float) Math.hypot(dx, dz));
                kick(dx / l, dz / l, 17f, 2f);
            }
        } else { rShoot = false; rPass = false; }
        for (int i = 1; i < 6; i++) {
            if (owner == i) {
                float dx = -px[i], dz = (i < 3 ? -HL : HL) - pz[i];
                float l = Math.max(0.01f, (float) Math.hypot(dx, dz));
                move(i, dx / l, dz / l, dt);
                if (l < 12f) kick(dx / l, dz / l, 21f, 3.8f);
            } else {
                float dx = bx - px[i], dz = bz + (i == 2 ? 6f : (i == 5 ? -6f : 0f)) - pz[i];
                float l = Math.max(0.01f, (float) Math.hypot(dx, dz));
                move(i, dx / l, dz / l, dt);
            }
        }
        if (owner >= 0) {
            bx = px[owner] + fx[owner] * 0.9f;
            by = 0.45f;
            bz = pz[owner] + fz[owner] * 0.9f;
            return;
        }
        bx += bvx * dt;
        bz += bvz * dt;
        bvy -= 14f * dt;
        by += bvy * dt;
        if (by < 0.3f) { by = 0.3f; bvy = -bvy * 0.45f; bvx *= 0.94f; bvz *= 0.94f; }
        if (Math.abs(bx) > HW - 0.4f) { bx = Math.signum(bx) * (HW - 0.4f); bvx = -bvx * 0.8f; }
        if (Math.abs(bz) > HL) {
            if (Math.abs(bx) < GW) { kickoff(); return; }
            bz = Math.signum(bz) * (HL - 0.4f);
            bvz = -bvz * 0.8f;
        }
        if (cd <= 0f) {
            for (int i = 0; i < 6; i++) {
                if (Math.hypot(px[i] - bx, pz[i] - bz) < 1.15f && by < 1.6f) { owner = i; break; }
            }
        }
    }

    private void move(int i, float dx, float dz, float dt) {
        float m = (float) Math.hypot(dx, dz);
        if (m > 0.08f) {
            float nx = dx / Math.max(1f, m), nz = dz / Math.max(1f, m);
            float sp = dash[i] > 0f ? 14f : (i == 0 ? 8.8f : 7f);
            px[i] += nx * sp * dt;
            pz[i] += nz * sp * dt;
            fx[i] = fx[i] * 0.82f + nx * 0.18f;
            fz[i] = fz[i] * 0.82f + nz * 0.18f;
            float n = Math.max(0.01f, (float) Math.hypot(fx[i], fz[i]));
            fx[i] /= n;
            fz[i] /= n;
        }
        px[i] = Math.max(-HW + 0.8f, Math.min(HW - 0.8f, px[i]));
        pz[i] = Math.max(-HL + 0.8f, Math.min(HL - 0.8f, pz[i]));
    }

    private void kick(float dx, float dz, float p, float lift) {
        owner = -1; cd = 0.25f; bvx = dx * p; bvz = dz * p; bvy = lift;
    }

    private void kickoff() {
        owner = -1; bx = 0f; by = 0.45f; bz = 0f; bvx = 0f; bvy = 0f; bvz = 0f;
        System.arraycopy(KX, 0, px, 0, 6);
        System.arraycopy(KZ, 0, pz, 0, 6);
    }

    private float dist(int a, int b) { return (float) Math.hypot(px[a] - px[b], pz[a] - pz[b]); }

    private void box(float x, float y, float z, float sx, float sy, float sz, float r, float g, float b) {
        Matrix.setIdentityM(mod, 0);
        Matrix.translateM(mod, 0, x, y, z);
        Matrix.scaleM(mod, 0, sx, sy, sz);
        Matrix.multiplyMM(mvp, 0, vp, 0, mod, 0);
        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvp, 0);
        GLES20.glUniform4f(uCol, r, g, b, 1f);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36);
    }

    private int sh(int t, String s) {
        int id = GLES20.glCreateShader(t);
        GLES20.glShaderSource(id, s);
        GLES20.glCompileShader(id);
        return id;
    }
}
