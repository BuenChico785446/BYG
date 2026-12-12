#version 120

// Volumetric mist over BYG's swamp and sea biomes. Each pixel marches its view ray from the
// camera to the scene point read back from the depth buffer, gathering mist from a layer that
// is thick at the ground or water and thins out over each biome's mist height. Positions are relative to
// the view entity's feet, the origin the world is drawn from.

uniform sampler2D depthTex;
uniform sampler2D gridTex;   // per 4x4 column: r = density / maxDensity, g = floor y / 255, b = ceiling y / 255
uniform sampler2D colorTex;  // per 4x4 column: rgb = mist colour, a = share of the density left between banks
uniform sampler3D noiseTex;  // tileable fractal noise

uniform mat4 invProj;
uniform mat4 invView;
uniform vec2 depthTexSize;
uniform float feetY;
uniform vec2 gridOffset;
uniform float gridSize;
uniform vec3 noiseOffset;    // feet position wrapped to the 192 block noise period
uniform float time;
uniform float maxDensity;
uniform float maxDist;
uniform vec2 slabY;
uniform float light;         // daylight, 0.15 at night to 1 at noon
uniform vec3 fogColor;
uniform float patchiness;    // scales each biome's own patchiness: 0 = even, 1 = as set, 2 = patchiest

const int MAX_STEPS = 40;
const float MIN_STEPS = 6.0;
const float STEP_BLOCKS = 1.5;

float mistAt(vec3 p, out vec3 color) {
    color = vec3(0.0);
    vec2 uv = (p.xz + gridOffset) / gridSize;
    if (uv.x <= 0.0 || uv.y <= 0.0 || uv.x >= 1.0 || uv.y >= 1.0) return 0.0;
    vec3 g = texture2D(gridTex, uv).rgb;
    if (g.r < 0.004) return 0.0;

    float y = p.y + feetY;
    float floorY = g.g * 255.0;
    float ceilY = g.b * 255.0;
    float h = y - floorY;

    float body = smoothstep(-1.5, 0.5, h) * exp(-max(h, 0.0) * 0.11);
    float ceiling = 1.0 - smoothstep(ceilY - 6.0, ceilY + 3.0, y);
    if (body * ceiling < 0.001) return 0.0;

    // Flattened, slowly drifting noise breaks the mist into banks.
    vec3 w = p + noiseOffset;
    float banks = texture3D(noiseTex, vec3(w.x + time * 0.020, w.y * 2.0, w.z + time * 0.012) / 96.0).r;
    float detail = texture3D(noiseTex, vec3(w.x - time * 0.035, w.y * 1.5 + time * 0.01, w.z + time * 0.025) / 32.0).r;
    float shape = smoothstep(0.38, 0.72, banks * 0.75 + detail * 0.25);

    vec4 c = texture2D(colorTex, uv);
    color = c.rgb;
    float haze = clamp(1.0 - patchiness * (1.0 - c.a), 0.0, 1.0);
    return g.r * maxDensity * body * ceiling * (haze + (1.0 - haze) * shape);
}

void main() {
    vec2 uv = gl_FragCoord.xy / depthTexSize;
    float depth = texture2D(depthTex, uv).r;

    vec4 viewPos = invProj * vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    viewPos /= viewPos.w;
    vec3 scenePos = (invView * vec4(viewPos.xyz, 1.0)).xyz;
    vec3 camPos = (invView * vec4(0.0, 0.0, 0.0, 1.0)).xyz;

    vec3 ray = scenePos - camPos;
    float sceneDist = length(ray);
    vec3 dir = ray / max(sceneDist, 0.0001);
    if (depth >= 1.0) sceneDist = maxDist;
    float tMax = min(sceneDist, maxDist);

    float camY = camPos.y + feetY;
    float tEnter = 0.0;
    float tExit = tMax;
    if (abs(dir.y) > 0.0001) {
        float ta = (slabY.x - camY) / dir.y;
        float tb = (slabY.y - camY) / dir.y;
        tEnter = max(tEnter, min(ta, tb));
        tExit = min(tExit, max(ta, tb));
    } else if (camY < slabY.x || camY > slabY.y) {
        discard;
    }
    if (tExit <= tEnter) discard;

    // Step count follows the ray length, so rays that hit something close stay cheap.
    float segment = tExit - tEnter;
    float steps = clamp(ceil(segment / STEP_BLOCKS), MIN_STEPS, float(MAX_STEPS));
    float stepLen = segment / steps;
    // Per-pixel start offset turns banding from the coarse steps into fine grain.
    float jitter = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    float t = tEnter + stepLen * jitter;

    float transmittance = 1.0;
    vec3 gathered = vec3(0.0);
    for (int i = 0; i < MAX_STEPS; i++) {
        if (float(i) >= steps) break;
        vec3 color;
        float d = mistAt(camPos + dir * t, color);
        if (d > 0.0) {
            float absorbed = 1.0 - exp(-d * stepLen);
            gathered += color * transmittance * absorbed;
            transmittance *= 1.0 - absorbed;
            if (transmittance < 0.02) break;
        }
        t += stepLen;
    }

    if (transmittance > 0.995) discard;
    // Mist dims with daylight and leans a little toward the fog colour behind it.
    vec3 mist = gathered * light * 0.75 + fogColor * 0.25 * (1.0 - transmittance);
    gl_FragColor = vec4(mist, transmittance);
}
