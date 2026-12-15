package lt.example.gnss

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.view.TextureView
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Kranų piešimas OpenGL: gylio buferis (dalys niekada nepersidengia neteisinga tvarka), Saulės apšvietimas ir blizgesys,
 * permatomas šešėlis ant žemės. Duomenys – Crane3D.Gl (akies koordinatės); pm – projekcijos matrica (gylio ribos – near / far).
 * Vienas objektas vienam GL kontekstui (programa kuriama tingiai, reset() – praradus kontekstą).
 */
class CraneGlDraw {
    private var prog = 0
    private var buf: FloatBuffer? = null
    fun reset() { prog = 0; buf = null }

    /**
     * Kameros projekcija su savo gylio ribomis. Kamera gali būti P · T (perspektyva × pasvirimo sukimas), todėl z eilutė
     * perskaičiuojama iš w eilutės (w = −T₂·v): z = A·(T₂·v) + B = −A·w_eil·v + B.
     */
    fun draw(g: Crane3D.Gl) {
        if (prog == 0) prog = program(VS, FS)
        val p = prog
        val need = maxOf(g.nv * 13, g.ns * 3)
        var b = buf
        if (b == null || b.capacity() < need) { b = ByteBuffer.allocateDirect(need * 4 * 3 / 2).order(ByteOrder.nativeOrder()).asFloatBuffer(); buf = b }
        GLES20.glUseProgram(p)
        for (i in 0 until 5) GLES20.glDisableVertexAttribArray(i)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST); GLES20.glDepthMask(true)
        // gylis iš w: z = −A·w + B (perspektyva su savo near / far)
        val n = g.near; val f = g.far
        GLES20.glUniform2f(GLES20.glGetUniformLocation(p, "uAB"), (f + n) / (n - f), 2f * f * n / (n - f))
        GLES20.glUniform3f(GLES20.glGetUniformLocation(p, "uL"), g.L[0], g.L[1], g.L[2])
        GLES20.glUniform3f(GLES20.glGetUniformLocation(p, "uUp"), g.up[0], g.up[1], g.up[2])
        GLES20.glUniform3f(GLES20.glGetUniformLocation(p, "uCam"), g.cam[0], g.cam[1], g.cam[2])
        GLES20.glUniform1f(GLES20.glGetUniformLocation(p, "uSun"), if (g.sun) 1f else 0f)
        val uMode = GLES20.glGetUniformLocation(p, "uMode")
        val lq = GLES20.glGetAttribLocation(p, "aClip"); val lp = GLES20.glGetAttribLocation(p, "aPos"); val ln = GLES20.glGetAttribLocation(p, "aNrm"); val lc = GLES20.glGetAttribLocation(p, "aCol")
        // 1) šešėlis: permatomas; persidengę šešėliai netamsėja (gylio testas LESS toje pačioje plokštumoje)
        if (g.ns > 0) {
            b!!.clear(); b.put(g.s, 0, g.ns * 3); b.position(0)
            GLES20.glUniform1f(uMode, 1f)
            // alfa kanalas – atskirai (ONE): kitaip alfa dauginama iš savęs (0,32² ≈ 0,10) ir šešėlis TextureView'e vos matomas
            GLES20.glEnable(GLES20.GL_BLEND); GLES20.glBlendFuncSeparate(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA, GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthFunc(GLES20.GL_LESS)
            GLES20.glEnableVertexAttribArray(lq); GLES20.glVertexAttribPointer(lq, 3, GLES20.GL_FLOAT, false, 12, b)
            if (lp >= 0) { GLES20.glDisableVertexAttribArray(lp); GLES20.glVertexAttrib3f(lp, 0f, 0f, -1f) }
            if (ln >= 0) { GLES20.glDisableVertexAttribArray(ln); GLES20.glVertexAttrib3f(ln, 0f, 0f, 1f) }
            if (lc >= 0) { GLES20.glDisableVertexAttribArray(lc); GLES20.glVertexAttrib4f(lc, 0f, 0f, 0f, 1f) }
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, g.ns)
        }
        // 2) kranas
        b!!.clear(); b.put(g.v, 0, g.nv * 13)
        GLES20.glUniform1f(uMode, 0f)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glEnableVertexAttribArray(lq); b.position(0); GLES20.glVertexAttribPointer(lq, 3, GLES20.GL_FLOAT, false, 52, b)
        if (lp >= 0) { GLES20.glEnableVertexAttribArray(lp); b.position(3); GLES20.glVertexAttribPointer(lp, 3, GLES20.GL_FLOAT, false, 52, b) }
        if (ln >= 0) { GLES20.glEnableVertexAttribArray(ln); b.position(6); GLES20.glVertexAttribPointer(ln, 3, GLES20.GL_FLOAT, false, 52, b) }
        if (lc >= 0) { GLES20.glEnableVertexAttribArray(lc); b.position(9); GLES20.glVertexAttribPointer(lc, 4, GLES20.GL_FLOAT, false, 52, b) }
        b.position(0)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, g.nv)
        for (i in 0 until 5) GLES20.glDisableVertexAttribArray(i)
    }

    private fun program(vs: String, fs: String): Int {
        fun sh(t: Int, s: String) = GLES20.glCreateShader(t).also { GLES20.glShaderSource(it, s); GLES20.glCompileShader(it) }
        val pr = GLES20.glCreateProgram()
        GLES20.glAttachShader(pr, sh(GLES20.GL_VERTEX_SHADER, vs)); GLES20.glAttachShader(pr, sh(GLES20.GL_FRAGMENT_SHADER, fs))
        GLES20.glLinkProgram(pr); return pr
    }

    companion object {
        private const val VS = """
            uniform vec2 uAB;
            attribute vec3 aClip; attribute vec3 aPos; attribute vec3 aNrm; attribute vec4 aCol;
            varying vec3 vN; varying vec3 vP; varying vec4 vC;
            void main() { vN = aNrm; vP = aPos; vC = aCol; gl_Position = vec4(aClip.x, aClip.y, -uAB.x * aClip.z + uAB.y, aClip.z); }
        """
        private const val FS = """
            precision highp float;
            uniform vec3 uL; uniform vec3 uUp; uniform vec3 uCam; uniform float uMode; uniform float uSun;
            varying vec3 vN; varying vec3 vP; varying vec4 vC;
            void main() {
                if (uMode > 0.5) { gl_FragColor = vec4(0.0, 0.0, 0.0, 0.36); return; }
                vec3 n = normalize(vN); vec3 v = normalize(uCam - vP);
                if (dot(n, v) < 0.0) n = -n;
                float d = max(dot(n, uL), 0.0);
                float sky = 0.5 + 0.5 * dot(n, uUp);
                float amb = 0.30 + 0.22 * sky;
                vec3 h = normalize(uL + v);
                float sp = pow(max(dot(n, h), 0.0), 36.0) * vC.a * (d > 0.0 ? 1.0 : 0.0);
                vec3 c = vC.rgb * (amb + (0.45 + 0.25 * uSun) * d) + vec3(1.0, 0.97, 0.9) * sp * (0.5 + 0.5 * uSun);
                gl_FragColor = vec4(min(c, vec3(1.0)), 1.0);
            }
        """
    }
}

/**
 * Permatomas GL sluoksnis kranams virš plano peržiūros (TextureView – lieka vaizdų eilėje: mygtukai virš jo, lietimai pereina į planą).
 * Piešiama UI gijoje, kai planas persipiešia (render).
 */
class CraneTexView(ctx: Context) : TextureView(ctx), TextureView.SurfaceTextureListener {
    private var dpy: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var ectx: EGLContext = EGL14.EGL_NO_CONTEXT
    private var surf: EGLSurface = EGL14.EGL_NO_SURFACE
    private val drawer = CraneGlDraw()
    private var pending: Crane3D.Gl? = null; private var hasPending = false
    var failed = false; private set

    init { isOpaque = false; surfaceTextureListener = this }

    override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
        try {
            dpy = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            val ver = IntArray(2); EGL14.eglInitialize(dpy, ver, 0, ver, 1)
            // gylis 24 bitai (jei yra), kitaip 16
            var cfg: EGLConfig? = null
            for (depth in intArrayOf(24, 16)) {
                val attr = intArrayOf(EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8,
                    EGL14.EGL_DEPTH_SIZE, depth, EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, EGL14.EGL_NONE)
                val cfgs = arrayOfNulls<EGLConfig>(1); val nc = IntArray(1)
                if (EGL14.eglChooseConfig(dpy, attr, 0, cfgs, 0, 1, nc, 0) && nc[0] > 0 && cfgs[0] != null) { cfg = cfgs[0]; break }
            }
            if (cfg == null) { failed = true; return }
            ectx = EGL14.eglCreateContext(dpy, cfg, EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0)
            surf = EGL14.eglCreateWindowSurface(dpy, cfg, st, intArrayOf(EGL14.EGL_NONE), 0)
            if (ectx == EGL14.EGL_NO_CONTEXT || surf == EGL14.EGL_NO_SURFACE) { failed = true; return }
            drawer.reset()
            if (hasPending) render(pending)
        } catch (_: Exception) { failed = true }
    }
    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) { if (hasPending) render(pending) }
    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
        try {
            if (dpy != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(dpy, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                if (surf != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(dpy, surf)
                if (ectx != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(dpy, ectx)
            }
        } catch (_: Exception) {}
        surf = EGL14.EGL_NO_SURFACE; ectx = EGL14.EGL_NO_CONTEXT
        return true
    }
    override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}

    private var prevRef: FloatArray? = null
    /**
     * TextureView rodo kadrą vienu kadru vėliau nei drobė (planas) – judinant žemėlapį kranai „kliba“. Kompensuojama: vaizdas
     * pastumiamas per paskutinį pagrindo poslinkį ekrane (tolygiam judėjimui vėlavimas dingsta; sustojus – poslinkis 0).
     */
    private fun lagCompensate(g: Crane3D.Gl?) {
        val r = g?.ref; val p = prevRef; prevRef = r
        var dx = 0f; var dy = 0f
        if (r != null && p != null) { dx = (r[0] - p[0]) * 0.9f; dy = (r[1] - p[1]) * 0.9f
            val l = kotlin.math.hypot(dx, dy); if (l > 90f) { dx *= 90f / l; dy *= 90f / l } }
        if (translationX != dx) translationX = dx
        if (translationY != dy) translationY = dy
    }

    /** Nupiešti kranus (g == null – išvalyti). */
    fun render(g: Crane3D.Gl?) {
        pending = g; hasPending = true
        lagCompensate(g)
        if (surf == EGL14.EGL_NO_SURFACE || failed) return
        try {
            if (!EGL14.eglMakeCurrent(dpy, surf, surf, ectx)) return
            GLES20.glViewport(0, 0, width, height)
            GLES20.glClearColor(0f, 0f, 0f, 0f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
            if (g != null) drawer.draw(g)
            EGL14.eglSwapBuffers(dpy, surf)
        } catch (_: Exception) {}
    }
}
