package com.flashpeak.offline;
import android.opengl.*;
import java.nio.*;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

public class ArenaRenderer implements GLSurfaceView.Renderer {
    public interface HudListener { void onHud(int blue, int red, int secLeft); }
    private static final float HW = 14f, HL = 22f, GW = 4.2f;
    private static final float[] KX = {0,-5,5,0,-5,5}, KZ = {6,12,12,-6,-12,-12};
    private static final String VS = "uniform mat4 uMVP;attribute vec3 aPos;varying vec3 vL;void main(){vL=aPos;gl_Position=uMVP*vec4(aPos,1.0);}";
    private static final String FS = "precision mediump float;uniform vec4 uColor;varying vec3 vL;void main(){float s=0.7+0.3*clamp(vL.y+0.55+0.35*vL.x,0.0,1.0);gl_FragColor=vec4(uColor.rgb*s,uColor.a);}";
    private final float[] proj = new float[16], view = new float[16], vp = new float[16];
    private final float[] base = new float[16], mod = new float[16], mvp = new float[16];
    private final float[] px = KX.clone(), pz = KZ.clone(), fx = {0,0,0,0,0,0}, fz = {-1,-1,-1,1,1,1};
    private final float[] dash = new float[6], slide = new float[6], ph = new float[6], spd = new float[6];
    private final HudListener hud;
    private int prog, aPos, uMvp, uCol, owner = -1, sB, sR, lastSec = -1;
    private float matchSec = 180f, bx, by = 0.36f, bz, bvx, bvy, bvz, spin, cd, cx, cz = 12f;
    private FloatBuffer cubeBuf;
    private volatile float inX, inY;
    private volatile boolean rShoot, rCurve, rPass, rDash, rTackle;
    private long lastNs;

    public ArenaRenderer(HudListener h) { hud = h; }
    public void setMoveInput(float x, float y) { inX = x; inY = y; }
    public void triggerShoot() { rShoot = true; }
    public void triggerCurve() { rCurve = true; }
    public void triggerPass() { rPass = true; }
    public void triggerDash() { rDash = true; }
    public void triggerTackle() { rTackle = true; }
    @Override public void onSurfaceCreated(GL10 gl, EGLConfig cfg) {
        GLES20.glClearColor(0.04f, 0.10f, 0.19f, 1f);
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        prog = GLES20.glCreateProgram();
        for (int t = 0; t < 2; t++) {
            int s = GLES20.glCreateShader(t == 0 ? GLES20.GL_VERTEX_SHADER : GLES20.GL_FRAGMENT_SHADER);
            GLES20.glShaderSource(s, t == 0 ? VS : FS);
            GLES20.glCompileShader(s);
            GLES20.glAttachShader(prog, s);
        }
        GLES20.glLinkProgram(prog);
        aPos = GLES20.glGetAttribLocation(prog, "aPos");
        uMvp = GLES20.glGetUniformLocation(prog, "uMVP");
        uCol = GLES20.glGetUniformLocation(prog, "uColor");
        float[] c = {-0.5f,-0.5f,0.5f,0.5f,-0.5f,0.5f,0.5f,0.5f,0.5f,-0.5f,-0.5f,0.5f,0.5f,0.5f,0.5f,-0.5f,0.5f,0.5f,-0.5f,-0.5f,-0.5f,-0.5f,0.5f,-0.5f,0.5f,0.5f,-0.5f,-0.5f,-0.5f,-0.5f,0.5f,0.5f,-0.5f,0.5f,-0.5f,-0.5f,-0.5f,0.5f,-0.5f,-0.5f,0.5f,0.5f,0.5f,0.5f,0.5f,-0.5f,0.5f,-0.5f,0.5f,0.5f,0.5f,0.5f,0.5f,-0.5f,-0.5f,-0.5f,-0.5f,0.5f,-0.5f,-0.5f,0.5f,-0.5f,0.5f,-0.5f,-0.5f,-0.5f,0.5f,-0.5f,0.5f,-0.5f,-0.5f,0.5f,0.5f,-0.5f,-0.5f,0.5f,0.5f,-0.5f,0.5f,0.5f,0.5f,0.5f,-0.5f,-0.5f,0.5f,0.5f,0.5f,0.5f,-0.5f,0.5f,-0.5f,-0.5f,-0.5f,-0.5f,-0.5f,0.5f,-0.5f,0.5f,0.5f,-0.5f,-0.5f,-0.5f,-0.5f,0.5f,0.5f,-0.5f,0.5f,-0.5f};
        cubeBuf = ByteBuffer.allocateDirect(c.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        cubeBuf.put(c).position(0);
        lastNs = System.nanoTime();
    }

    @Override public void onSurfaceChanged(GL10 gl, int w, int h) {
        GLES20.glViewport(0, 0, w, h);
        Matrix.perspectiveM(proj, 0, 56f, (float) w / Math.max(1, h), 0.5f, 120f);
    }
    @Override public void onDrawFrame(GL10 gl) {
        long now = System.nanoTime();
        float dt = Math.min(0.05f, (now - lastNs) / 1e9f);
        lastNs = now;
        step(dt);
        cx += (px[0] - fx[0] * 6.6f - cx) * Math.min(1f, dt * 8f);
        cz += (pz[0] - fz[0] * 6.6f - cz) * Math.min(1f, dt * 8f);
        Matrix.setLookAtM(view, 0, cx, 3.85f, cz, px[0] * 0.72f + bx * 0.28f, 1.05f, pz[0] * 0.72f + bz * 0.28f, 0f, 1f, 0f);
        Matrix.multiplyMM(vp, 0, proj, 0, view, 0);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
        GLES20.glUseProgram(prog);
        GLES20.glEnableVertexAttribArray(aPos);
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 0, cubeBuf);
        for (int k = 0; k != 11; k++) box(0f, -0.1f, -20f + k * 4f, HW * 2f, 0.2f, 4f, 0.12f, (k & 1) == 0 ? 0.54f : 0.45f, 0.22f);
        box(0f, 0.01f, 0f, HW * 2f, 0.02f, 0.16f, 0.96f, 0.96f, 0.96f);
        for (int c = 0; c != 20; c++) box((float) Math.cos(c * Math.PI / 10.0) * 3.8f, 0.01f, (float) Math.sin(c * Math.PI / 10.0) * 3.8f, 0.65f, 0.02f, 0.22f, 0.96f, 0.96f, 0.96f);
        for (int s = -1; s != 3; s += 2) {
            float zE = s * HL, zP = s * (HL - 6.5f);
            box(0f, 0.01f, zP, 14.4f, 0.02f, 0.16f, 0.96f, 0.96f, 0.96f);
            box(-7.2f, 0.01f, (zE + zP) * 0.5f, 0.16f, 0.02f, 6.5f, 0.96f, 0.96f, 0.96f);
            box(7.2f, 0.01f, (zE + zP) * 0.5f, 0.16f, 0.02f, 6.5f, 0.96f, 0.96f, 0.96f);
            box(0f, 1.4f, zE, GW * 2f, 2.8f, 0.28f, 0.93f, 0.94f, 0.98f);
        }
        for (int i = 0; i != 6; i++) drawChar(i);
        box(bx, 0.02f, bz, 0.58f, 0.02f, 0.58f, 0.05f, 0.16f, 0.08f);
        box(bx, by, bz, 0.54f, 0.54f, 0.54f, 0.99f, 0.99f, 0.99f);
        box(bx, by, bz, 0.58f, 0.20f, 0.20f, 0.10f, 0.10f, 0.14f);
        GLES20.glDisableVertexAttribArray(aPos);
    }

    private void drawChar(int i) {
        boolean bT = (i == 0 || i == 1 || i == 2);
        float amp = Math.min(1f, spd[i] / 9f), sw = (float) Math.sin(ph[i]) * 0.27f * amp;
        Matrix.setIdentityM(base, 0);
        Matrix.translateM(base, 0, px[i], slide[i] > 0f ? 0.34f : Math.abs((float) Math.cos(ph[i])) * 0.07f * amp, pz[i]);
        Matrix.rotateM(base, 0, (float) Math.toDegrees(Math.atan2(fx[i], fz[i])), 0f, 1f, 0f);
        Matrix.rotateM(base, 0, slide[i] > 0f ? -68f : 11f * amp, 1f, 0f, 0f);
        part(0f, 1.72f, 0f, 0.40f, 0.40f, 0.40f, 0.96f, 0.80f, 0.66f);
        part(0f, 1.93f, -0.02f, 0.43f, 0.12f, 0.43f, i == 0 ? 1f : 0.14f, i == 0 ? 0.85f : 0.12f, 0.14f);
        part(0f, 1.15f, 0f, 0.56f, 0.66f, 0.32f, i == 0 ? 0.10f : (bT ? 0.14f : 0.92f), i == 0 ? 0.86f : (bT ? 0.42f : 0.20f), bT ? 0.98f : 0.24f);
        part(-0.39f, 1.14f, -sw, 0.17f, 0.58f, 0.17f, 0.96f, 0.80f, 0.66f);
        part(0.39f, 1.14f, sw, 0.17f, 0.58f, 0.17f, 0.96f, 0.80f, 0.66f);
        part(-0.16f, 0.42f, sw, 0.21f, 0.82f, 0.21f, 0.12f, 0.16f, 0.25f);
        part(0.16f, 0.42f, -sw, 0.21f, 0.82f, 0.21f, 0.12f, 0.16f, 0.25f);
    }

private void step(float dt) {
        if ((matchSec -= dt) <= 0f) { matchSec = 180f; sB = 0; sR = 0; kickoff(); }
        int sec = Math.max(0, (int) Math.ceil(matchSec));
        if (sec != lastSec && hud != null) { lastSec = sec; hud.onHud(sB, sR, sec); }
        if (cd > 0f) cd -= dt;
        for (int i = 0; i < 6; i++) { if (dash[i] > 0f) dash[i] -= dt; if (slide[i] > 0f) slide[i] -= dt; }
        if (rDash) { rDash = false; dash[0] = 0.24f; }
        if (rTackle) { rTackle = false; slide[0] = 0.38f; if (owner > 0 && Math.hypot(px[0] - px[owner], pz[0] - pz[owner]) <= 2.6f) { owner = 0; cd = 0.25f; } }
        move(0, inX, inY, dt);
        if (owner == 0 && (rShoot || rCurve)) { boolean cv = rCurve; rShoot = false; rCurve = false; kick(fx[0], fz[0], cv ? 23f : 26f, cv ? 4.4f : 5.2f, cv ? (inX >= 0f ? 10.5f : -10.5f) : 0f); }
        else if (owner == 0 && rPass) { rPass = false; int m = Math.hypot(px[0] - px[1], pz[0] - pz[1]) <= Math.hypot(px[0] - px[2], pz[0] - pz[2]) ? 1 : 2; float dx = px[m] - px[0], dz = pz[m] - pz[0], l = Math.max(0.01f, (float) Math.hypot(dx, dz)); kick(dx / l, dz / l, 18f, 2f, 0f); }
        else { rShoot = false; rCurve = false; rPass = false; }
        for (int i = 1; i < 6; i++) {
            float dx = owner == i ? -px[i] : bx - px[i], dz = owner == i ? (i < 3 ? -HL : HL) - pz[i] : bz + (i == 2 ? 6f : (i == 5 ? -6f : 0f)) - pz[i];
            float l = Math.max(0.01f, (float) Math.hypot(dx, dz)); move(i, dx / l, dz / l, dt);
            if (owner == i && l <= 12f) kick(dx / l, dz / l, 21f, 3.8f, 0f);
        }
        if (owner >= 0) { bx = px[owner] + fx[owner] * 0.9f; by = 0.36f; bz = pz[owner] + fz[owner] * 0.9f; spin = 0f; return; }
        float sp = (float) Math.hypot(bvx, bvz);
        if (sp > 1f && Math.abs(spin) > 0.1f) { bvx += (-bvz / sp) * spin * dt; bvz += (bvx / sp) * spin * dt; spin *= 0.985f; }
        bx += bvx * dt; bz += bvz * dt; bvy -= 14f * dt; by += bvy * dt;
        if (by <= 0.34f) { by = 0.34f; bvy = -bvy * 0.48f; bvx *= 0.94f; bvz *= 0.94f; }
        if (Math.abs(bx) > HW - 0.4f) { bx = Math.signum(bx) * (HW - 0.4f); bvx = -bvx * 0.8f; }
        if (Math.abs(bz) > HL) { if (Math.abs(bx) <= GW) { if (bz <= 0f) sB++; else sR++; lastSec = -1; kickoff(); return; } bz = Math.signum(bz) * (HL - 0.4f); bvz = -bvz * 0.8f; }
        if (cd <= 0f) for (int i = 0; i < 6; i++) if (Math.hypot(px[i] - bx, pz[i] - bz) <= (slide[i] > 0f ? 1.85f : 1.15f) && by <= 1.6f) { owner = i; break; }
    }

    private void move(int i, float dx, float dz, float dt) {
        if (slide[i] > 0f) { px[i] += fx[i] * 13.5f * dt; pz[i] += fz[i] * 13.5f * dt; spd[i] = 0f; }
        else {
            float m = (float) Math.hypot(dx, dz);
            if (m > 0.08f) {
                float nx = dx / Math.max(1f, m), nz = dz / Math.max(1f, m);
                spd[i] = dash[i] > 0f ? 14f : (i == 0 ? 9f : 7f); ph[i] += spd[i] * dt * 1.75f;
                px[i] += nx * spd[i] * dt; pz[i] += nz * spd[i] * dt;
                fx[i] = fx[i] * 0.82f + nx * 0.18f; fz[i] = fz[i] * 0.82f + nz * 0.18f;
                float n = Math.max(0.01f, (float) Math.hypot(fx[i], fz[i])); fx[i] /= n; fz[i] /= n;
            } else spd[i] = 0f;
        }
        px[i] = Math.max(-HW + 0.8f, Math.min(HW - 0.8f, px[i])); pz[i] = Math.max(-HL + 0.8f, Math.min(HL - 0.8f, pz[i]));
    }

    private void kick(float dx, float dz, float p, float lift, float sp) { owner = -1; cd = 0.25f; bvx = dx * p; bvz = dz * p; bvy = lift; spin = sp; }
    private void kickoff() { owner = -1; bx = bz = bvx = bvy = bvz = spin = 0f; by = 0.36f; System.arraycopy(KX, 0, px, 0, 6); System.arraycopy(KZ, 0, pz, 0, 6); }
    private void part(float x, float y, float z, float sx, float sy, float sz, float r, float g, float b) { System.arraycopy(base, 0, mod, 0, 16); Matrix.translateM(mod, 0, x, y, z); Matrix.scaleM(mod, 0, sx, sy, sz); drawMod(r, g, b); }
    private void box(float x, float y, float z, float sx, float sy, float sz, float r, float g, float b) { Matrix.setIdentityM(mod, 0); Matrix.translateM(mod, 0, x, y, z); Matrix.scaleM(mod, 0, sx, sy, sz); drawMod(r, g, b); }
    private void drawMod(float r, float g, float b) { Matrix.multiplyMM(mvp, 0, vp, 0, mod, 0); GLES20.glUniformMatrix4fv(uMvp, 1, false, mvp, 0); GLES20.glUniform4f(uCol, r, g, b, 1f); GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36); }
}
