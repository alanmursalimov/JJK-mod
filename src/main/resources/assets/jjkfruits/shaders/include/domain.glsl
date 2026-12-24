#version 330

// Shared by every domain that is drawn as a room (client.fx.RoomVisual): values from the vertices, noise, a hand,
// and the way a room appears and breaks. A room only answers one question: what does this ray see?

in vec3 viewRay;   // camera -> fragment
in vec3 cameraPos; // camera relative to the centre of the domain; the floor is y = 0
in vec4 control;   // r = strength, g = collapse, b = calm (fewer flickers), a = 1 sphere, 0 floor
in float seed;

out vec4 fragColor;

const float TURN = 6.28318530718;
#define SECONDS (GameTime * 1200.0)

vec3 room(vec3 dir, vec3 e, float pixel);

// GLSL leaves smoothstep with falling edges and pow of a negative number undefined; the rooms use both.
float ramp(float from, float to, float x) {
    float t = clamp((x - from) / (to - from), 0.0, 1.0);
    return t * t * (3.0 - 2.0 * t);
}

float square(float x) {
    return x * x;
}

vec3 hash3(ivec3 cell) {
    uvec3 v = uvec3(cell) * 1664525u + 1013904223u;
    v.x += v.y * v.z;
    v.y += v.z * v.x;
    v.z += v.x * v.y;
    v ^= v >> 16u;
    v.x += v.y * v.z;
    v.y += v.z * v.x;
    v.z += v.x * v.y;
    return vec3(v >> 8u) / 16777216.0;
}

float softNoise(vec3 p) {
    vec3 cell = floor(p);
    vec3 f = p - cell;
    f = f * f * (3.0 - 2.0 * f);
    ivec3 c = ivec3(cell);
    float x00 = mix(hash3(c).x, hash3(c + ivec3(1, 0, 0)).x, f.x);
    float x10 = mix(hash3(c + ivec3(0, 1, 0)).x, hash3(c + ivec3(1, 1, 0)).x, f.x);
    float x01 = mix(hash3(c + ivec3(0, 0, 1)).x, hash3(c + ivec3(1, 0, 1)).x, f.x);
    float x11 = mix(hash3(c + ivec3(0, 1, 1)).x, hash3(c + ivec3(1, 1, 1)).x, f.x);
    return mix(mix(x00, x10, f.y), mix(x01, x11, f.y), f.z);
}

float rough(vec3 p) {
    return softNoise(p) * 0.55 + softNoise(p * 2.1 + 7.3) * 0.29 + softNoise(p * 4.3 + 3.1) * 0.16;
}

vec3 turnY(vec3 p, float a) {
    float s = sin(a);
    float c = cos(a);
    return vec3(c * p.x + s * p.z, p.y, c * p.z - s * p.x);
}

vec3 turnX(vec3 p, float a) {
    float s = sin(a);
    float c = cos(a);
    return vec3(p.x, c * p.y - s * p.z, s * p.y + c * p.z);
}

// How far the ray runs until it meets the upright cylinder of this radius from the inside.
float toWall(vec3 e, vec3 dir, float radius) {
    float a = max(dot(dir.xz, dir.xz), 0.00001);
    float b = dot(e.xz, dir.xz);
    return (sqrt(max(b * b + a * (radius * radius - dot(e.xz, e.xz)), 0.0)) - b) / a;
}

// How far until it meets the floor; very far if it never does.
float toFloor(vec3 e, vec3 dir) {
    return dir.y < -0.0001 ? e.y / -dir.y : 100000.0;
}

// Sparks on an upright cylinder around the domain, climbing at this many blocks a second.
float sparks(vec3 e, vec3 dir, float radius, float size, float climb, float pixel) {
    float room = ramp(0.85, 0.55, length(e.xz) / radius); // gone before the eye touches the cylinder
    if (room <= 0.0) {
        return 0.0;
    }
    vec3 q = e + dir * toWall(e, dir, radius);
    float cells = floor(TURN * radius / size);
    vec2 uv = vec2((atan(q.z, q.x) / TURN + 0.5) * cells, q.y / size);
    float column = floor(uv.x);
    uv.y -= SECONDS * climb / size * (0.6 + 0.8 * hash3(ivec3(int(column), int(radius), 3)).x) + 40.0 * hash3(ivec3(int(column), int(radius), 9)).y;
    vec3 h = hash3(ivec3(int(column), int(floor(uv.y)), int(radius)));
    if (h.z > 0.45) {
        return 0.0;
    }
    vec2 at = fract(uv) - 0.2 - 0.6 * h.xy;
    float dot2 = dot(at, at) * size * size;
    float wide = max(0.035, pixel * radius);
    return exp(-dot2 / (wide * wide)) * min(1.0, 0.0012 / (wide * wide)) * (0.4 + 0.6 * h.y) * room;
}

float segment(vec2 p, vec2 a, vec2 b, float ra, float rb) {
    vec2 ba = b - a;
    float h = clamp(dot(p - a, ba) / dot(ba, ba), 0.0, 1.0);
    return length(p - a - ba * h) - mix(ra, rb, h);
}

float blend(float a, float b, float k) {
    float h = clamp(0.5 + 0.5 * (b - a) / k, 0.0, 1.0);
    return mix(b, a, h) - k * h * (1.0 - h);
}

// Signed distance to an open hand that reaches up from (0, 0): about 3 high and 2 wide. curl 0..1 bends the fingers.
float hand(vec2 p, float curl) {
    float d = segment(p, vec2(0.0, -3.0), vec2(0.0, 0.9), 0.34, 0.27);
    d = blend(d, segment(p, vec2(-0.20, 1.25), vec2(0.22, 1.25), 0.36, 0.33), 0.25);
    for (int i = 0; i < 4; i++) {
        float side = float(i) - 1.5;
        float size = 1.0 - 0.09 * side * side;
        vec2 root = vec2(side * 0.24, 1.48);
        vec2 way = normalize(vec2(side * 0.20, 1.0));
        vec2 mid = root + way * 0.62 * size;
        vec2 bent = normalize(vec2(side * 0.10 - curl * 0.9, 1.0 - curl * 0.8));
        d = blend(d, segment(p, root, mid, 0.125, 0.105), 0.06);
        d = blend(d, segment(p, mid, mid + bent * 0.66 * size, 0.105, 0.050), 0.04);
    }
    vec2 thumb = vec2(-0.86, 1.38);
    d = blend(d, segment(p, vec2(-0.30, 0.98), thumb, 0.15, 0.115), 0.10);
    return blend(d, segment(p, thumb, thumb + vec2(-0.12 + 0.3 * curl, 0.48), 0.115, 0.055), 0.05);
}

// Splits space into shards. x: how far to the nearest crack, y: random number of the shard.
vec2 shards(vec3 p) {
    vec3 cell = floor(p);
    float first = 9.0;
    float second = 9.0;
    float id = 0.0;
    for (int x = -1; x <= 1; x++) {
        for (int y = -1; y <= 1; y++) {
            for (int z = -1; z <= 1; z++) {
                vec3 o = vec3(float(x), float(y), float(z));
                vec3 h = hash3(ivec3(cell + o) + ivec3(512));
                vec3 d = cell + o + h - p;
                float r = dot(d, d);
                if (r < first) {
                    second = first;
                    first = r;
                    id = h.z;
                } else if (r < second) {
                    second = r;
                }
            }
        }
    }
    return vec2(sqrt(second) - sqrt(first), id);
}

void main() {
    vec3 place = cameraPos + viewRay;
    float pixel = 1.4 / max(ScreenSize.y, 1.0);
    float strength = control.r;
    float collapse = control.g;

    float rim = 0.0;
    if (collapse > 0.0) {
        vec2 shard = control.a < 0.5 ? shards(place * 0.45) : shards(normalize(place) * 5.5);
        float left = 0.15 + 0.80 * shard.y - collapse;
        if (left < 0.0 || shard.x < collapse * 0.16) {
            discard;
        }
        rim = ramp(collapse * 0.16 + 0.10, collapse * 0.16, shard.x) * ramp(0.0, 0.10, collapse);
        strength *= ramp(0.0, 0.25, left);
    }

    // someone looking at the domain from outside still looks out of the middle of the room
    vec3 e = cameraPos * min(1.0, 18.0 / max(length(cameraPos), 0.001));
    e.y = max(e.y, 0.15);
    vec3 col = room(normalize(viewRay), e, pixel) * strength;
    col += vec3(0.70, 0.88, 0.84) * rim * 0.40 * (1.0 - collapse);
    col = 1.0 - exp(-1.7 * col);
    col += (hash3(ivec3(ivec2(gl_FragCoord.xy), 29)).x - 0.5) / 255.0;
    fragColor = vec4(col, 1.0);
}
