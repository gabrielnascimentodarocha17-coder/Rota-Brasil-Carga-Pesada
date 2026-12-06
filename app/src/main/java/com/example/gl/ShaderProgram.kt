package com.example.gl

import android.opengl.GLES30
import android.util.Log

class ShaderProgram {
    val programId: Int
    val uMvpLoc: Int
    val uModelLoc: Int
    val uSunDirLoc: Int
    val uSkyColorLoc: Int
    val uHorizonColorLoc: Int
    val uFogDensityLoc: Int
    val uAmbientLoc: Int
    val uCameraPosLoc: Int
    val uHeadlightPosLoc: Int
    val uHeadlightDirLoc: Int
    val uHeadlightPowerLoc: Int
    val uFilterModeLoc: Int
    val uColorOverrideLoc: Int
    val uMaterialPropsLoc: Int
    val uWeatherPropsLoc: Int
    val uNightFactorLoc: Int
    val uPerfModeLoc: Int
    val uLightCountLoc: Int
    val uLightPosRadiusLoc: Int
    val uLightColorPowerLoc: Int
    val uMirrorTexLoc: Int
    val uSurfaceTexLoc: Int
    val uHasSurfaceTexLoc: Int

    init {
        val vs = compileShader(GLES30.GL_VERTEX_SHADER, VERTEX_SHADER)
        val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
        programId = GLES30.glCreateProgram().also { prog ->
            GLES30.glAttachShader(prog, vs)
            GLES30.glAttachShader(prog, fs)
            GLES30.glLinkProgram(prog)
            val linkStatus = IntArray(1)
            GLES30.glGetProgramiv(prog, GLES30.GL_LINK_STATUS, linkStatus, 0)
            if (linkStatus[0] == 0) {
                Log.e(TAG, "Program link error: ${GLES30.glGetProgramInfoLog(prog)}")
            }
        }
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)

        uMvpLoc = GLES30.glGetUniformLocation(programId, "uMvpMatrix")
        uModelLoc = GLES30.glGetUniformLocation(programId, "uModelMatrix")
        uSunDirLoc = GLES30.glGetUniformLocation(programId, "uSunDir")
        uSkyColorLoc = GLES30.glGetUniformLocation(programId, "uSkyColor")
        uHorizonColorLoc = GLES30.glGetUniformLocation(programId, "uHorizonColor")
        uFogDensityLoc = GLES30.glGetUniformLocation(programId, "uFogDensity")
        uAmbientLoc = GLES30.glGetUniformLocation(programId, "uAmbientLevel")
        uCameraPosLoc = GLES30.glGetUniformLocation(programId, "uCameraPos")
        uHeadlightPosLoc = GLES30.glGetUniformLocation(programId, "uHeadlightPos")
        uHeadlightDirLoc = GLES30.glGetUniformLocation(programId, "uHeadlightDir")
        uHeadlightPowerLoc = GLES30.glGetUniformLocation(programId, "uHeadlightPower")
        uFilterModeLoc = GLES30.glGetUniformLocation(programId, "uFilterMode")
        uColorOverrideLoc = GLES30.glGetUniformLocation(programId, "uColorOverride")
        uMaterialPropsLoc = GLES30.glGetUniformLocation(programId, "uMaterialProps")
        uWeatherPropsLoc = GLES30.glGetUniformLocation(programId, "uWeatherProps")
        uNightFactorLoc = GLES30.glGetUniformLocation(programId, "uNightFactor")
        uPerfModeLoc = GLES30.glGetUniformLocation(programId, "uPerfMode")
        uLightCountLoc = GLES30.glGetUniformLocation(programId, "uLightCount")
        uLightPosRadiusLoc = GLES30.glGetUniformLocation(programId, "uLightPosRadius")
        uLightColorPowerLoc = GLES30.glGetUniformLocation(programId, "uLightColorPower")
        uMirrorTexLoc = GLES30.glGetUniformLocation(programId, "uMirrorTex")
        uSurfaceTexLoc = GLES30.glGetUniformLocation(programId, "uSurfaceTex")
        uHasSurfaceTexLoc = GLES30.glGetUniformLocation(programId, "uHasSurfaceTex")
    }

    fun use() {
        GLES30.glUseProgram(programId)
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, src)
        GLES30.glCompileShader(shader)
        val compiled = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] == 0) {
            val label = if (type == GLES30.GL_VERTEX_SHADER) "VERTEX" else "FRAGMENT"
            Log.e(TAG, "$label shader compile error: ${GLES30.glGetShaderInfoLog(shader)}")
        }
        return shader
    }

    companion object {
        private const val TAG = "ShaderProgram"
        const val MAX_WORLD_LIGHTS = 12

        internal const val VERTEX_SHADER = """#version 300 es
            layout(location = 0) in vec3 aPos;
            layout(location = 1) in vec3 aNormal;
            layout(location = 2) in vec3 aColor;
            layout(location = 3) in vec2 aUv;

            uniform mat4 uMvpMatrix;
            uniform mat4 uModelMatrix;

            out vec3 vWorldPos;
            out vec3 vNormal;
            out vec3 vColor;
            out vec2 vUv;

            void main() {
                vec4 worldPos = uModelMatrix * vec4(aPos, 1.0);
                vWorldPos = worldPos.xyz;
                vNormal = mat3(uModelMatrix) * aNormal;
                vColor = aColor;
                vUv = aUv;
                gl_Position = uMvpMatrix * vec4(aPos, 1.0);
            }
        """

        internal const val FRAGMENT_SHADER = """#version 300 es
            precision highp float;

            in vec3 vWorldPos;
            in vec3 vNormal;
            in vec3 vColor;
            in vec2 vUv;

            uniform vec3 uSunDir;
            uniform vec3 uSkyColor;
            uniform vec3 uHorizonColor;
            uniform float uFogDensity;
            uniform float uAmbientLevel;
            uniform vec3 uCameraPos;
            uniform vec3 uHeadlightPos;
            uniform vec3 uHeadlightDir;
            uniform float uHeadlightPower;
            uniform int uFilterMode;
            uniform vec4 uColorOverride;
            // x = specularStrength, y = shininess, z = emissive, w = surfaceMode
            // surfaceMode: 0=authoredMesh, 1=terrainSmooth, 2=road, 3=sky, 4=buildingWindows, 5=mirrorFbo, 6=foliageSmooth, 7=shadow, 8=hudUnlit
            uniform vec4 uMaterialProps;
            // x = cloudCoverage, y = wetRoadFactor, z = timeSec, w = lightningFlash
            uniform vec4 uWeatherProps;
            uniform float uNightFactor;
            uniform float uPerfMode;

            uniform int uLightCount;
            uniform vec4 uLightPosRadius[12];
            uniform vec4 uLightColorPower[12];
            uniform sampler2D uMirrorTex;
            uniform sampler2D uSurfaceTex;
            uniform float uHasSurfaceTex;

            out vec4 fragColor;

            vec3 safeNormalize(vec3 v, vec3 fallback) {
                float lenSq = dot(v, v);
                if (lenSq <= 0.000001) return fallback;
                return v * inversesqrt(lenSq);
            }

            vec3 acesToneMap(vec3 x) {
                vec3 a = x * (2.51 * x + 0.03);
                vec3 b = x * (2.43 * x + 0.59) + 0.14;
                return clamp(a / max(b, vec3(0.001)), 0.0, 1.0);
            }

            float hash21(vec2 p) {
                p = fract(p * vec2(123.34, 456.21));
                p += dot(p, p + 45.32);
                return fract(p.x * p.y);
            }

            float smoothNoise(vec2 p) {
                vec2 i = floor(p);
                vec2 f = fract(p);
                f = f * f * (3.0 - 2.0 * f);
                float a = hash21(i);
                float b = hash21(i + vec2(1.0, 0.0));
                float c = hash21(i + vec2(0.0, 1.0));
                float d = hash21(i + vec2(1.0, 1.0));
                return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
            }

            float fbmTerrain(vec2 p) {
                if (uPerfMode > 0.5) {
                    return 0.88 * smoothNoise(p);
                }
                float v = 0.54 * smoothNoise(p);
                p = p * 2.17 + vec2(11.3, 5.7);
                v += 0.28 * smoothNoise(p);
                p = p * 2.17 + vec2(11.3, 5.7);
                v += 0.14 * smoothNoise(p);
                return v;
            }

            float fbmClouds(vec2 p) {
                if (uPerfMode > 0.5) {
                    return 0.90 * smoothNoise(p);
                }
                float v = 0.54 * smoothNoise(p);
                p = p * 2.08 + vec2(13.4, 7.9);
                v += 0.28 * smoothNoise(p);
                p = p * 2.08 + vec2(13.4, 7.9);
                v += 0.14 * smoothNoise(p);
                return v;
            }

            vec3 applyPhotoFilter(vec3 c) {
                if (uFilterMode == 1) return c * vec3(1.14, 0.96, 0.82);
                if (uFilterMode == 2) {
                    float gray = dot(c, vec3(0.299, 0.587, 0.114));
                    return vec3(gray * 1.12, gray * 0.95, gray * 0.74);
                }
                if (uFilterMode == 3) return pow(max(c, vec3(0.0001)), vec3(0.88)) * vec3(0.92, 0.98, 1.12);
                return c;
            }

            void main() {
                float surfMode = uMaterialProps.w;

                // Quad 2D HUD sem iluminação/neblina (moldura e braço do retrovisor, surfaceMode == 8)
                if (surfMode > 7.5) {
                    fragColor = vec4(clamp(uColorOverride.rgb, 0.0, 1.0), clamp(uColorOverride.a, 0.0, 1.0));
                    return;
                }

                // Sombra projetada direcional suave no solo (surfaceMode == 7)
                if (surfMode > 6.5) {
                    float radial = clamp(1.0 - length(vUv - vec2(0.5)) * 2.0, 0.0, 1.0);
                    float softAlpha = smoothstep(0.0, 0.72, radial) * uColorOverride.a;
                    fragColor = vec4(uColorOverride.rgb, softAlpha);
                    return;
                }

                // Espelho retrovisor dinâmico em FBO (surfaceMode == 5)
                if (surfMode > 4.5 && surfMode < 5.5) {
                    vec3 refl = texture(uMirrorTex, vUv).rgb;
                    float edge = min(min(vUv.x, 1.0 - vUv.x), min(vUv.y, 1.0 - vUv.y));
                    float vignette = smoothstep(0.0, 0.055, edge);
                    vec3 glassSheen = vec3(0.05, 0.07, 0.10) * (1.0 - vUv.y * 0.45);
                    vec3 finalMir = refl * mix(0.76, 1.04, vignette) + glassSheen;
                    fragColor = vec4(clamp(finalMir, 0.0, 1.0), 1.0);
                    return;
                }

                vec3 baseColor = mix(vColor, uColorOverride.rgb, uColorOverride.a);
                float cloudCov = clamp(uWeatherProps.x, 0.0, 1.0);
                float wetRoad = clamp(uWeatherProps.y, 0.0, 1.0);
                float timeSec = uWeatherProps.z;
                float lightning = clamp(uWeatherProps.w, 0.0, 1.0);
                vec3 sunD = safeNormalize(uSunDir, vec3(0.35, 0.85, 0.35));

                if (surfMode > 2.5 && surfMode < 3.5) {
                    // Domo do céu atmosférico High-Poly com dispersão solar, halo lunar e nuvens volumétricas
                    vec3 skyDir = safeNormalize(vWorldPos - uCameraPos, vec3(0.0, 1.0, 0.0));
                    float elev = clamp(skyDir.y, 0.0, 1.0);
                    vec3 skyCol = mix(uHorizonColor, baseColor, smoothstep(0.0, 0.34, elev));

                    float sunDot = max(dot(skyDir, sunD), 0.0);
                    float sunVis = (1.0 - uNightFactor * 0.92) * (1.0 - cloudCov * 0.72);
                    vec3 sunHaloCol = mix(vec3(1.0, 0.56, 0.24), vec3(1.0, 0.93, 0.76), clamp(sunD.y * 2.2, 0.0, 1.0));
                    skyCol += sunHaloCol * pow(max(sunDot, 0.0001), 8.0) * 0.44 * sunVis;
                    skyCol += vec3(1.0, 0.98, 0.92) * smoothstep(0.9968, 0.9993, sunDot) * 1.55 * sunVis;

                    // Lua suave em noites estreladas
                    if (uNightFactor > 0.25) {
                        vec3 moonDir = safeNormalize(vec3(-sunD.x * 0.7, 0.48, -sunD.z * 0.8), vec3(0.0, 0.7, -0.7));
                        float moonDot = max(dot(skyDir, moonDir), 0.0);
                        float moonVis = uNightFactor * (1.0 - cloudCov * 0.78);
                        skyCol += vec3(0.55, 0.68, 0.88) * pow(max(moonDot, 0.0001), 22.0) * 0.22 * moonVis;
                        skyCol += vec3(0.92, 0.96, 1.0) * smoothstep(0.9975, 0.9990, moonDot) * 0.88 * moonVis;
                    }

                    // Estrelas em noites limpas
                    if (uNightFactor > 0.18 && elev > 0.06) {
                        vec2 starGrid = skyDir.xz / (elev + 0.38) * 110.0;
                        float sRnd = hash21(floor(starGrid));
                        if (sRnd > 0.991) {
                            float twinkle = 0.65 + 0.35 * sin(timeSec * 3.0 + sRnd * 90.0);
                            float starVis = (1.0 - cloudCov * 0.9) * uNightFactor * smoothstep(0.06, 0.28, elev);
                            skyCol += vec3(0.88, 0.93, 1.0) * twinkle * starVis * 0.95;
                        }
                    }

                    // Nuvens em camadas com gradiente suave e sombra na base
                    if (elev > 0.012 && cloudCov > 0.04) {
                        vec2 cloudUv = skyDir.xz / (elev + 0.22) * 1.35 + vec2(timeSec * 0.016, timeSec * 0.008);
                        float cDensity = fbmClouds(cloudUv);
                        float thresh = mix(0.68, 0.24, cloudCov);
                        float cloudAlpha = smoothstep(thresh, thresh + 0.22, cDensity) * smoothstep(0.012, 0.16, elev);
                        float cloudShade = smoothstep(thresh, thresh + 0.36, cDensity);

                        vec3 sunCloud = mix(vec3(0.94, 0.96, 0.99), vec3(1.0, 0.84, 0.64), clamp(1.0 - sunD.y * 2.4, 0.0, 1.0));
                        vec3 shadowCloud = mix(vec3(0.60, 0.66, 0.76), vec3(0.72, 0.56, 0.52), clamp(1.0 - sunD.y * 2.4, 0.0, 1.0));
                        vec3 stormCloud = vec3(0.18, 0.21, 0.26) * (1.0 - uNightFactor * 0.78);
                        vec3 nightCloud = vec3(0.07, 0.09, 0.14);
                        vec3 litCloud = mix(shadowCloud, sunCloud, cloudShade);
                        vec3 cloudCol = mix(litCloud, stormCloud, smoothstep(0.45, 0.95, cloudCov));
                        cloudCol = mix(cloudCol, nightCloud, uNightFactor * 0.85);
                        cloudCol += vec3(0.75, 0.85, 1.0) * lightning * 0.85;
                        skyCol = mix(skyCol, cloudCol, cloudAlpha * 0.92);
                    }

                    skyCol += vec3(0.55, 0.68, 0.92) * lightning * 0.45;
                    fragColor = vec4(clamp(applyPhotoFilter(skyCol), 0.0, 1.0), 1.0);
                    return;
                }

                // Normais interpoladas suaves High-Poly em toda a cena
                vec3 norm = safeNormalize(vNormal, vec3(0.0, 1.0, 0.0));
                vec3 viewDir = safeNormalize(uCameraPos - vWorldPos, vec3(0.0, 0.0, 1.0));
                float specStrength = uMaterialProps.x;
                float shininess = max(uMaterialProps.y, 4.0);
                float emissive = uMaterialProps.z;

                float puddleMask = 0.0;
                vec4 pbrSample = uHasSurfaceTex > 0.5
                    ? texture(uSurfaceTex, vWorldPos.xz * 0.14)
                    : vec4(0.5);

                if (surfMode > 0.5 && surfMode < 1.5) {
                    // Terreno PBR (Poly Haven / ambientCG): macro-variação orgânica + textura de solo laterítico + rocha
                    float macroN = fbmTerrain(vWorldPos.xz * 0.055);
                    float microN = mix(macroN, pbrSample.g, 0.65);
                    if (uPerfMode < 0.5) {
                        float nxPerturb = (smoothNoise(vWorldPos.xz * 0.42 + vec2(0.18, 0.0)) - microN) * 0.28;
                        float nzPerturb = (smoothNoise(vWorldPos.xz * 0.42 + vec2(0.0, 0.18)) - microN) * 0.28;
                        norm = safeNormalize(norm + vec3(nxPerturb, 0.0, nzPerturb), norm);
                    }

                    baseColor *= (0.85 + macroN * 0.20 + (pbrSample.g - 0.5) * 0.16);
                    float slope = 1.0 - clamp(norm.y, 0.0, 1.0);
                    float strata = 0.85 + 0.15 * sin(vWorldPos.y * 1.45 + macroN * 4.0);
                    vec3 rockCol = mix(vec3(0.38, 0.34, 0.30), vec3(0.24, 0.22, 0.20), pbrSample.b) * strata;
                    baseColor = mix(baseColor, rockCol, smoothstep(0.13, 0.38, slope));
                    baseColor *= (1.0 - wetRoad * 0.14);
                    specStrength = mix(specStrength, 0.22, wetRoad);
                } else if (surfMode > 1.5 && surfMode < 2.5) {
                    // Rodovia PBR (Poly Haven asphalt_02 / ambientCG Asphalt012 + Ground037): agregado real, trilho de pneus, poças e faixas
                    bool isDirt = vUv.x > 1.5 || baseColor.r > baseColor.b * 1.35;
                    vec4 roadDetail = uHasSurfaceTex > 0.5
                        ? texture(uSurfaceTex, vWorldPos.xz * 0.28)
                        : pbrSample;
                    float aggFine = (roadDetail.r - 0.5) * 0.14 + (hash21(floor(vWorldPos.xz * 14.0)) - 0.5) * 0.04;
                    float dirtTex = (roadDetail.g - 0.5) * 0.22;
                    float laneDist = abs(vUv.x);
                    float rutDelta = (laneDist - 0.46) * 4.5;
                    float rut = exp(-(rutDelta * rutDelta)) * 0.12;
                    float puddle = 0.0;
                    if (wetRoad > 0.02) {
                        float puddleNoise = uPerfMode < 0.5
                            ? mix(fbmTerrain(vWorldPos.xz * 0.16), roadDetail.b, 0.25)
                            : smoothNoise(vWorldPos.xz * 0.16);
                        puddle = smoothstep(0.46, 0.72, puddleNoise) * wetRoad;
                    }
                    puddleMask = puddle;

                    baseColor = baseColor * (1.0 + (isDirt ? dirtTex : aggFine) - rut);
                    baseColor *= (1.0 - wetRoad * 0.26 - puddle * 0.20);
                    float bumpVal = isDirt ? dirtTex : aggFine;
                    norm = safeNormalize(mix(norm + vec3(bumpVal * 0.35, 0.0, -bumpVal * 0.35), vec3(0.0, 1.0, 0.0), puddle * 0.92), vec3(0.0, 1.0, 0.0));
                    specStrength = mix(specStrength, 0.74 + puddle * 0.26, wetRoad);
                    shininess = mix(shininess, 68.0 + puddle * 54.0, wetRoad);

                    if (!isDirt) {
                        float edgeLine = smoothstep(0.82, 0.85, laneDist) * (1.0 - smoothstep(0.91, 0.94, laneDist));
                        float dash = step(0.45, fract(vUv.y / 11.0));
                        float centerLine = (1.0 - smoothstep(0.03, 0.055, laneDist)) * dash;
                        baseColor = mix(baseColor, vec3(0.93, 0.94, 0.95), edgeLine * 0.88);
                        baseColor = mix(baseColor, vec3(0.97, 0.75, 0.10), centerLine * 0.96);
                    }
                } else if (surfMode > 3.5 && surfMode < 4.5) {
                    // Fachadas urbanas High-Poly + concreto PBR (ambientCG Concrete034) com frisos de laje e vidraças reflexivas
                    if (abs(norm.y) < 0.65) {
                        float horizCoord = abs(norm.x) > abs(norm.z) ? vWorldPos.z : vWorldPos.x;
                        float colIdx = floor(horizCoord / 2.7);
                        float rowIdx = floor(vWorldPos.y / 3.3);
                        float fx = fract(horizCoord / 2.7);
                        float fy = fract(vWorldPos.y / 3.3);

                        if (fy < 0.12) {
                            baseColor *= 0.78;
                        } else if (uPerfMode < 0.5) {
                            float concreteTex = uHasSurfaceTex > 0.5
                                ? (texture(uSurfaceTex, vec2(horizCoord, vWorldPos.y) * 0.25).b - 0.65) * 0.12
                                : (smoothNoise(vec2(horizCoord * 1.8, vWorldPos.y * 1.8)) - 0.5) * 0.07;
                            baseColor *= (1.0 + concreteTex);
                        }

                        float isWin = step(0.17, fx) * step(fx, 0.83) * step(0.24, fy) * step(fy, 0.82);
                        if (isWin > 0.5) {
                            float wRnd = hash21(vec2(colIdx, rowIdx) + floor(baseColor.rb * 23.0));
                            float litChance = step(0.32, wRnd);
                            vec3 warmWin = vec3(1.0, 0.84, 0.54);
                            vec3 coolWin = vec3(0.76, 0.90, 1.0);
                            vec3 winGlow = mix(warmWin, coolWin, step(0.72, wRnd));
                            vec3 dayGlass = mix(vec3(0.11, 0.19, 0.28), uSkyColor * 0.62, 0.34);

                            float frame = 1.0 - step(0.21, fx) * step(fx, 0.79) * step(0.28, fy) * step(fy, 0.78);
                            float lightOn = clamp(uNightFactor * 1.15, 0.0, 1.0) * litChance;
                            vec3 glassCol = mix(dayGlass, winGlow, lightOn);
                            baseColor = mix(glassCol, vec3(0.16, 0.18, 0.21), frame * 0.72);
                            emissive = max(emissive, lightOn * (1.0 - frame * 0.8) * 0.95);
                            specStrength = mix(0.88, 0.28, lightOn);
                            shininess = 72.0;
                        }
                    } else if (uHasSurfaceTex > 0.5) {
                        baseColor *= (0.88 + pbrSample.b * 0.22);
                    }
                } else if (surfMode > 5.5 && surfMode < 6.5) {
                    // Folhagem e rochas High-Poly com micro-rugosidade PBR e variação orgânica suave
                    if (uPerfMode < 0.5) {
                        float leafNoise = mix(smoothNoise(vWorldPos.xz * 1.35 + vWorldPos.yy * 1.1), pbrSample.a, 0.45);
                        baseColor *= (0.86 + leafNoise * 0.28);
                    }
                } else if (uHasSurfaceTex > 0.5 && uPerfMode < 0.5 && specStrength > 0.15) {
                    // Sutil variação de micro-rugosidade escovada em chassis, concreto e veículos
                    specStrength *= (0.90 + pbrSample.a * 0.20);
                }

                // Iluminação hemisférica + Sol + Clearcoat + Reflexo Ambiental Fresnel
                float hemi = norm.y * 0.5 + 0.5;
                vec3 skyAmb = uSkyColor * (uAmbientLevel * 1.24);
                vec3 groundAmb = vec3(0.16, 0.13, 0.10) * (uAmbientLevel * 0.86);
                vec3 ambientLight = mix(groundAmb, skyAmb, hemi) + vec3(0.38, 0.45, 0.62) * lightning * 0.55;

                float ndlSun = dot(norm, sunD);
                float diff = max(ndlSun, 0.0);
                float wrapDiff = mix(diff, max(ndlSun * 0.74 + 0.26, 0.0), 0.16);
                vec3 sunCol = mix(vec3(1.0, 0.76, 0.50), vec3(1.0, 0.97, 0.90), clamp(sunD.y * 2.2, 0.0, 1.0));
                sunCol *= (1.0 - cloudCov * 0.50);

                // Subsurface scattering suave nas copas das árvores
                vec3 foliageGlow = vec3(0.0);
                if (uPerfMode < 0.5 && surfMode > 5.5 && surfMode < 6.5) {
                    float backLight = pow(max(dot(-sunD, viewDir), 0.0001), 2.5) * (1.0 - uNightFactor * 0.85);
                    foliageGlow = baseColor * sunCol * backLight * 0.34;
                }

                // Especular principal + lobe secundário de verniz automotivo (clearcoat)
                float spec = 0.0;
                if (specStrength > 0.08 && diff > 0.01) {
                    vec3 halfVec = safeNormalize(sunD + viewDir, norm);
                    float specAngle = max(dot(norm, halfVec), 0.0001);
                    spec = pow(specAngle, shininess) * specStrength * (1.0 - cloudCov * 0.60);
                    if (uPerfMode < 0.5 && specStrength > 0.45) {
                        spec += pow(specAngle, shininess * 2.6) * (specStrength * 0.42) * (1.0 - cloudCov * 0.55);
                    }
                }

                // Reflexo Fresnel com gradiente de ambiente (base estritamente > 0 para evitar NaN em GLSL ES 3.00)
                vec3 envFresnel = vec3(0.0);
                if (uPerfMode < 0.5) {
                    float ndv = clamp(dot(norm, viewDir), 0.0, 1.0);
                    float fresnel = pow(clamp(1.0 - ndv, 0.0001, 1.0), 3.6);
                    vec3 reflDir = reflect(-viewDir, norm);
                    float reflUp = clamp(reflDir.y * 0.5 + 0.5, 0.0, 1.0);
                    vec3 envGround = vec3(0.14, 0.13, 0.12) * max(1.0 - uNightFactor * 0.7, 0.18);
                    vec3 envColor = mix(envGround, mix(uHorizonColor, uSkyColor, smoothstep(0.45, 0.95, reflUp)), smoothstep(0.32, 0.62, reflUp));
                    float envIntensity = clamp(specStrength - 0.10, 0.0, 0.92) * 0.46 + puddleMask * 0.42;
                    envFresnel = envColor * (fresnel + puddleMask * 0.25) * envIntensity;
                }

                // Faróis duplos do caminhão projetados na pista
                float headContrib = 0.0;
                float headSpec = 0.0;
                if (uHeadlightPower > 0.01) {
                    vec3 toFrag = vWorldPos - uHeadlightPos;
                    float distSqH = dot(toFrag, toFrag);
                    if (distSqH < 10000.0 && distSqH > 0.0001) {
                        float distToLight = sqrt(distSqH);
                        vec3 lightDir = toFrag / distToLight;
                        vec3 hDir = safeNormalize(uHeadlightDir, vec3(0.0, 0.0, 1.0));
                        float spot = smoothstep(0.70, 0.95, dot(lightDir, hDir));
                        if (spot > 0.005) {
                            float atten = 1.0 / (1.0 + 0.016 * distToLight + 0.0012 * distSqH);
                            headContrib = spot * atten * uHeadlightPower;
                            if (specStrength > 0.10) {
                                vec3 headSpecDir = safeNormalize(-lightDir + viewDir, norm);
                                headSpec = pow(max(dot(norm, headSpecDir), 0.0001), shininess * 0.7) * specStrength * headContrib * 0.48;
                            }
                        }
                    }
                }

                // Iluminação Pública & Construções (até 12 pontos de luz dinâmicos)
                vec3 worldLightsDiff = vec3(0.0);
                vec3 worldLightsSpec = vec3(0.0);
                for (int i = 0; i < 12; i++) {
                    if (i >= uLightCount) break;
                    vec4 lPosR = uLightPosRadius[i];
                    vec3 toSurf = lPosR.xyz - vWorldPos;
                    float distSq = dot(toSurf, toSurf);
                    float rad = max(lPosR.w, 1.0);
                    if (distSq < rad * rad && distSq > 0.0001) {
                        vec4 lColP = uLightColorPower[i];
                        float d = sqrt(distSq);
                        vec3 lDir = toSurf / d;
                        float fade = 1.0 - (d / rad);
                        float falloff = (fade * fade) / (1.0 + 0.012 * distSq);
                        float ndl = max(dot(norm, lDir), 0.15);
                        worldLightsDiff += lColP.rgb * (lColP.w * falloff * ndl);

                        if (uPerfMode < 0.5 && specStrength > 0.12) {
                            vec3 hVec = safeNormalize(lDir + viewDir, norm);
                            float pSpec = pow(max(dot(norm, hVec), 0.0001), shininess * 0.6) * specStrength;
                            worldLightsSpec += lColP.rgb * (lColP.w * falloff * pSpec * 0.58);
                        }
                    }
                }

                vec3 lit = baseColor * (ambientLight + sunCol * wrapDiff * 0.86 + worldLightsDiff)
                    + foliageGlow
                    + sunCol * spec
                    + envFresnel
                    + worldLightsSpec
                    + vec3(1.0, 0.93, 0.76) * (headContrib * (baseColor + vec3(0.20)) + headSpec)
                    + baseColor * emissive;

                // Neblina atmosférica com gradiente de horizonte + Tone Mapping ACES Filmic (Poly Haven HDRI)
                float camDist = length(vWorldPos - uCameraPos);
                float fogFactor = 1.0 - exp(-camDist * uFogDensity * 0.0085);
                fogFactor = clamp(fogFactor, 0.0, 0.94);
                vec3 col = mix(lit, uHorizonColor + vec3(0.35, 0.42, 0.58) * lightning * 0.35, fogFactor);
                if (uPerfMode < 0.5) {
                    col = acesToneMap(col * 1.12);
                }

                col = applyPhotoFilter(col);
                fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
            }
        """
    }
}
