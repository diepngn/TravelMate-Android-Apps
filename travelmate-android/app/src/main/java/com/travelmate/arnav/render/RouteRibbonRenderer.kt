package com.travelmate.arnav.render

import android.opengl.GLES20
import android.opengl.GLES30
import android.opengl.Matrix
import com.travelmate.arnav.geo.DepthSurfaceSampler
import com.travelmate.arnav.routing.RouteRibbonGeometry
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.abs

/**
 * Trình dựng dải dẫn đường AR ổn định (Cyan Translucent Route Ribbon + White Scrolling Chevrons):
 *  - Một dải đường màu xanh cyan bán trong suốt (opacity ~78%) nằm êm trên mặt đường, bề rộng mặc định 1.50m
 *  - Cuộn hoa văn mũi tên trắng liên tục bằng animation offset trong Fragment Shader (1 draw call duy nhất)
 *  - Hỗ trợ rẽ trái/phải uốn cong mượt theo tiếp tuyến, vòng quay đầu chữ U và vùng đến nơi
 *  - Chỉ cập nhật lại vertex buffer khi hình học thực sự thay đổi vượt ngưỡng chống rung
 */
class RouteRibbonRenderer(
    private val ribbonWidthMeters: Float = RouteRibbonGeometry.DEFAULT_RIBBON_WIDTH_METERS
) {

    private var programId = 0
    private var depthTextureId = -1
    private var depthTextureReady = false

    private var ribbonPosBuf: FloatBuffer? = null
    private var ribbonUvBuf: FloatBuffer? = null
    private var ribbonVertexCount = 0
    private var ribbonTotalLengthM = 0f

    private var padPosBuf: FloatBuffer? = null
    private var padUvBuf: FloatBuffer? = null
    private var padVertexCount = 0
    private var hasArrivalPad = false

    private val vpMatrix = FloatArray(16)
    private val startNano = System.nanoTime()

    private var lastBuiltPointCount = -1
    private var lastBuiltStartX = Float.NaN
    private var lastBuiltStartY = Float.NaN
    private var lastBuiltStartZ = Float.NaN
    private var lastBuiltEndX = Float.NaN
    private var lastBuiltEndZ = Float.NaN
    private var lastBuiltWidthM = Float.NaN
    private var lastBuiltSignature = Long.MIN_VALUE

    private var uVpLoc = -1
    private var uViewLoc = -1
    private var uScrollMetersLoc = -1
    private var uTotalLengthLoc = -1
    private var uIsArrivalPadLoc = -1
    private var uBaseOpacityLoc = -1
    private var uUseOcclusionLoc = -1
    private var uDepthTexLoc = -1
    private var uUvBlLoc = -1
    private var uUvBrLoc = -1
    private var uUvTlLoc = -1
    private var uUvTrLoc = -1

    fun createOnGlThread() {
        val vs = compileShader(GLES30.GL_VERTEX_SHADER, VERTEX_SHADER)
        val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
        programId = GLES30.glCreateProgram()
        GLES30.glAttachShader(programId, vs)
        GLES30.glAttachShader(programId, fs)
        GLES30.glLinkProgram(programId)
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)

        uVpLoc = GLES30.glGetUniformLocation(programId, "u_Vp")
        uViewLoc = GLES30.glGetUniformLocation(programId, "u_View")
        uScrollMetersLoc = GLES30.glGetUniformLocation(programId, "u_ScrollMeters")
        uTotalLengthLoc = GLES30.glGetUniformLocation(programId, "u_TotalLength")
        uIsArrivalPadLoc = GLES30.glGetUniformLocation(programId, "u_IsArrivalPad")
        uBaseOpacityLoc = GLES30.glGetUniformLocation(programId, "u_BaseOpacity")
        uUseOcclusionLoc = GLES30.glGetUniformLocation(programId, "u_UseOcclusion")
        uDepthTexLoc = GLES30.glGetUniformLocation(programId, "u_DepthTex")
        uUvBlLoc = GLES30.glGetUniformLocation(programId, "u_UvBL")
        uUvBrLoc = GLES30.glGetUniformLocation(programId, "u_UvBR")
        uUvTlLoc = GLES30.glGetUniformLocation(programId, "u_UvTL")
        uUvTrLoc = GLES30.glGetUniformLocation(programId, "u_UvTR")

        val textures = IntArray(1)
        GLES30.glGenTextures(1, textures, 0)
        depthTextureId = textures[0]
        GLES30.glBindTexture(GLES20.GL_TEXTURE_2D, depthTextureId)
        GLES30.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_NEAREST)
        GLES30.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_NEAREST)
        depthTextureReady = false
    }

    fun draw(
        viewMatrix: FloatArray,
        projectionMatrix: FloatArray,
        centerlineWorldPoints: List<FloatArray>,
        arrivalZoneCenter: FloatArray?,
        geometrySignature: Long,
        depthSampler: DepthSurfaceSampler,
        widthMeters: Float = this.ribbonWidthMeters
    ) {
        if (programId == 0 || (centerlineWorldPoints.size < 2 && arrivalZoneCenter == null)) return
        syncDepthTextureIfNeeded(depthSampler)
        rebuildGeometryIfChanged(centerlineWorldPoints, arrivalZoneCenter, geometrySignature, widthMeters)
        if (ribbonVertexCount < 4 && !hasArrivalPad) return

        Matrix.multiplyMM(vpMatrix, 0, projectionMatrix, 0, viewMatrix, 0)
        val elapsedSec = (System.nanoTime() - startNano) * 1e-9f
        val scrollMeters = (elapsedSec * ARROW_SCROLL_SPEED_MPS) % ARROW_PERIOD_METERS

        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthMask(false)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

        GLES30.glUseProgram(programId)
        GLES30.glUniformMatrix4fv(uVpLoc, 1, false, vpMatrix, 0)
        GLES30.glUniformMatrix4fv(uViewLoc, 1, false, viewMatrix, 0)
        GLES30.glUniform1f(uScrollMetersLoc, scrollMeters)
        GLES30.glUniform1f(uBaseOpacityLoc, RIBBON_OPACITY)

        if (depthTextureReady && depthTextureId != -1) {
            GLES30.glUniform1i(uUseOcclusionLoc, 1)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
            GLES30.glBindTexture(GLES20.GL_TEXTURE_2D, depthTextureId)
            GLES30.glUniform1i(uDepthTexLoc, 1)

            val uv = depthSampler.quadDepthUv
            GLES30.glUniform2f(uUvBlLoc, uv.get(0), uv.get(1))
            GLES30.glUniform2f(uUvBrLoc, uv.get(2), uv.get(3))
            GLES30.glUniform2f(uUvTlLoc, uv.get(4), uv.get(5))
            GLES30.glUniform2f(uUvTrLoc, uv.get(6), uv.get(7))
        } else {
            GLES30.glUniform1i(uUseOcclusionLoc, 0)
        }

        if (ribbonVertexCount >= 4) {
            val pos = ribbonPosBuf
            val uv = ribbonUvBuf
            if (pos != null && uv != null) {
                pos.position(0)
                uv.position(0)
                GLES30.glUniform1i(uIsArrivalPadLoc, 0)
                GLES30.glUniform1f(uTotalLengthLoc, ribbonTotalLengthM)
                GLES30.glEnableVertexAttribArray(0)
                GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 0, pos)
                GLES30.glEnableVertexAttribArray(1)
                GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, 0, uv)
                GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, ribbonVertexCount)
            }
        }

        if (hasArrivalPad && padVertexCount >= 4) {
            val pPos = padPosBuf
            val pUv = padUvBuf
            if (pPos != null && pUv != null) {
                pPos.position(0)
                pUv.position(0)
                GLES30.glUniform1i(uIsArrivalPadLoc, 1)
                GLES30.glEnableVertexAttribArray(0)
                GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 0, pPos)
                GLES30.glEnableVertexAttribArray(1)
                GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, 0, pUv)
                GLES30.glDrawArrays(GLES30.GL_TRIANGLE_FAN, 0, padVertexCount)
            }
        }

        GLES30.glDisableVertexAttribArray(0)
        GLES30.glDisableVertexAttribArray(1)
        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)
    }

    fun releaseOnGlThread() {
        if (depthTextureId != -1) {
            GLES30.glDeleteTextures(1, intArrayOf(depthTextureId), 0)
            depthTextureId = -1
        }
        if (programId != 0) {
            GLES30.glDeleteProgram(programId)
            programId = 0
        }
        depthTextureReady = false
    }

    private fun rebuildGeometryIfChanged(
        points: List<FloatArray>,
        arrivalZoneCenter: FloatArray?,
        signature: Long,
        widthMeters: Float
    ) {
        val first = points.firstOrNull()
        val last = points.lastOrNull()
        val movedSignificantly = if (first == null || last == null || lastBuiltStartX.isNaN()) {
            true
        } else {
            abs(first[0] - lastBuiltStartX) > 0.03f ||
                abs(first[1] - lastBuiltStartY) > 0.015f ||
                abs(first[2] - lastBuiltStartZ) > 0.03f ||
                abs(last[0] - lastBuiltEndX) > 0.04f ||
                abs(last[2] - lastBuiltEndZ) > 0.04f
        }
        val widthChanged = lastBuiltWidthM.isNaN() || abs(widthMeters - lastBuiltWidthM) > 0.04f

        if (signature != lastBuiltSignature || points.size != lastBuiltPointCount || movedSignificantly || widthChanged) {
            lastBuiltSignature = signature
            lastBuiltPointCount = points.size
            lastBuiltWidthM = widthMeters
            if (first != null && last != null) {
                lastBuiltStartX = first[0]
                lastBuiltStartY = first[1]
                lastBuiltStartZ = first[2]
                lastBuiltEndX = last[0]
                lastBuiltEndZ = last[2]
            }

            val mesh = RouteRibbonGeometry.buildRibbonMesh(points, widthMeters)
            if (mesh != null) {
                ribbonPosBuf = ensureFloatBuffer(ribbonPosBuf, mesh.positions)
                ribbonUvBuf = ensureFloatBuffer(ribbonUvBuf, mesh.texCoords)
                ribbonVertexCount = mesh.vertexCount
                ribbonTotalLengthM = mesh.totalLengthMeters
            } else {
                ribbonVertexCount = 0
                ribbonTotalLengthM = 0f
            }

            if (arrivalZoneCenter != null) {
                val pad = RouteRibbonGeometry.buildArrivalPadMesh(
                    centerX = arrivalZoneCenter[0],
                    groundY = arrivalZoneCenter[1],
                    centerZ = arrivalZoneCenter[2]
                )
                padPosBuf = ensureFloatBuffer(padPosBuf, pad.positions)
                padUvBuf = ensureFloatBuffer(padUvBuf, pad.texCoords)
                padVertexCount = pad.vertexCount
                hasArrivalPad = true
            } else {
                hasArrivalPad = false
            }
        }
    }

    private fun ensureFloatBuffer(existing: FloatBuffer?, src: FloatArray): FloatBuffer {
        val target = if (existing != null && existing.capacity() >= src.size) {
            existing
        } else {
            ByteBuffer.allocateDirect(src.size * Float.SIZE_BYTES)
                .order(ByteOrder.nativeOrder())
                .asFloatBuffer()
        }
        target.clear()
        target.put(src)
        target.position(0)
        return target
    }

    private fun syncDepthTextureIfNeeded(depthSampler: DepthSurfaceSampler) {
        val snap = depthSampler.snapshot ?: return
        val buf = depthSampler.rawRgBytes ?: return
        if (!depthSampler.hasNewDepthTextureData || depthTextureId == -1) return

        buf.position(0)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES20.GL_TEXTURE_2D, depthTextureId)
        GLES30.glPixelStorei(GLES30.GL_UNPACK_ALIGNMENT, 2)
        GLES30.glTexImage2D(
            GLES20.GL_TEXTURE_2D,
            0,
            GLES30.GL_RG8,
            snap.width,
            snap.height,
            0,
            GLES30.GL_RG,
            GLES20.GL_UNSIGNED_BYTE,
            buf
        )
        depthSampler.hasNewDepthTextureData = false
        depthTextureReady = true
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, src)
        GLES30.glCompileShader(shader)
        return shader
    }

    companion object {
        private const val ARROW_SCROLL_SPEED_MPS = 1.95f
        private const val ARROW_PERIOD_METERS = 1.60f
        private const val RIBBON_OPACITY = 0.78f

        private const val VERTEX_SHADER = """#version 300 es
            layout(location = 0) in vec3 a_Position;
            layout(location = 1) in vec2 a_TexCoord;
            uniform mat4 u_Vp;
            uniform mat4 u_View;
            out vec2 v_TexCoord;
            out float v_ViewDepthM;
            out vec4 v_ClipPos;
            void main() {
                vec4 clip = u_Vp * vec4(a_Position, 1.0);
                vec4 viewPos = u_View * vec4(a_Position, 1.0);
                gl_Position = clip;
                v_ClipPos = clip;
                v_TexCoord = a_TexCoord;
                v_ViewDepthM = -viewPos.z;
            }
        """

        private const val FRAGMENT_SHADER = """#version 300 es
            precision mediump float;
            in vec2 v_TexCoord;
            in float v_ViewDepthM;
            in vec4 v_ClipPos;
            uniform float u_ScrollMeters;
            uniform float u_TotalLength;
            uniform int u_IsArrivalPad;
            uniform float u_BaseOpacity;
            uniform int u_UseOcclusion;
            uniform sampler2D u_DepthTex;
            uniform vec2 u_UvBL;
            uniform vec2 u_UvBR;
            uniform vec2 u_UvTL;
            uniform vec2 u_UvTR;
            out vec4 fragColor;

            float sampleSoftDepthOcclusion() {
                if (u_UseOcclusion != 1 || v_ClipPos.w <= 0.001) return 1.0;
                vec2 ndc = v_ClipPos.xy / v_ClipPos.w;
                vec2 f = clamp(ndc * 0.5 + 0.5, 0.0, 1.0);
                vec2 depthUv = mix(mix(u_UvBL, u_UvBR, f.x), mix(u_UvTL, u_UvTR, f.x), f.y);
                vec2 rg = texture(u_DepthTex, depthUv).rg;
                float realDepthMm = rg.r * 255.0 + rg.g * 65280.0;
                float realDepthM = realDepthMm * 0.001;
                // Occlusion mềm với ngưỡng 0.08m tránh nhấp nháy theo nhiễu mặt đường
                if (realDepthM > 0.20 && v_ViewDepthM > realDepthM + 0.08) {
                    return mix(1.0, 0.22, smoothstep(realDepthM + 0.08, realDepthM + 0.28, v_ViewDepthM));
                }
                return 1.0;
            }

            void main() {
                float occ = sampleSoftDepthOcclusion();

                if (u_IsArrivalPad == 1) {
                    float r = length(v_TexCoord - vec2(0.5)) * 2.0;
                    float fillMask = 1.0 - smoothstep(0.88, 1.0, r);
                    float ringMask = smoothstep(0.68, 0.78, r) * (1.0 - smoothstep(0.88, 0.98, r));
                    vec3 cyanBody = vec3(0.03, 0.76, 0.95);
                    vec3 whiteRing = vec3(1.0, 1.0, 1.0);
                    vec3 col = mix(cyanBody, whiteRing, ringMask * 0.90);
                    float alpha = clamp((fillMask * 0.48 + ringMask * 0.44), 0.0, 0.92) * occ;
                    if (alpha < 0.01) discard;
                    fragColor = vec4(col, alpha);
                    return;
                }

                float x = v_TexCoord.x - 0.5;
                float absX = abs(x);
                // Bo mềm hai mép ribbon
                float edgeAlpha = 1.0 - smoothstep(0.42, 0.50, absX);
                if (edgeAlpha < 0.01) discard;

                // Phát sáng nhẹ ở hai viền ngoài để dễ nhìn dưới nắng
                float borderGlow = smoothstep(0.36, 0.42, absX) * (1.0 - smoothstep(0.45, 0.50, absX));

                // Hiệu ứng cuộn mũi tên trắng lặp đều dọc theo chiều dài cung đường (v)
                float vAnim = v_TexCoord.y - u_ScrollMeters;
                float phase = fract(vAnim / 1.60) - 0.5;
                float targetV = 0.16 - absX * 0.85;
                float distToChevron = abs(phase - targetV);
                float chevronSpan = 1.0 - smoothstep(0.24, 0.29, absX);
                float chevronMask = (1.0 - smoothstep(0.085, 0.125, distToChevron)) * chevronSpan;

                // Mờ dần mượt 2 đầu dải dẫn đường
                float nearFade = smoothstep(0.0, 0.85, v_TexCoord.y);
                float farFadeStart = max(1.0, u_TotalLength - 4.5);
                float farFade = 1.0 - smoothstep(farFadeStart, max(farFadeStart + 0.5, u_TotalLength), v_TexCoord.y);

                vec3 cyanBase = vec3(0.024, 0.733, 0.929); // Cyan-nước (#06BBE8)
                vec3 cyanBorder = vec3(0.45, 0.94, 1.0);
                vec3 pureWhite = vec3(1.0, 1.0, 1.0);

                vec3 col = mix(cyanBase, cyanBorder, borderGlow * 0.65);
                col = mix(col, pureWhite, chevronMask);

                float alpha = mix(u_BaseOpacity, 0.95, max(chevronMask, borderGlow * 0.45)) * edgeAlpha * nearFade * farFade * occ;
                if (alpha < 0.01) discard;
                fragColor = vec4(col, alpha);
            }
        """
    }
}
