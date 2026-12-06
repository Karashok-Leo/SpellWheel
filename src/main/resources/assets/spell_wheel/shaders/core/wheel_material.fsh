#version 150

in vec2 wheelPos;
out vec4 fragColor;

uniform vec2 WheelRadii;     // hub, rim
uniform vec4 HoverSector;    // inner radius, outer radius, center angle, half angle
uniform float SlotCount;
uniform vec4 Dial;           // unit direction, pupil offset
uniform vec3 AccentColor;    // equipped spell school
uniform vec2 Viewport;
uniform vec2 PageInfo;       // current page (zero based), page count
uniform float PageWindow;    // animated index of the first visible page
uniform float PageLift[7];   // inset-to-raised progress for each visible socket
uniform float SlotData[32];  // center x/y, diamond radius, packed school RGB, up to 8 slots
uniform vec2 SlotSelection;  // hovered slot, equipped slot on this page
uniform float SlotLift[8];   // eased hover response, also used to place the icon
uniform float EquippedScale; // front face and sprite scale about their shared socket center
uniform float FaceTransform[48]; // row-major 2x2 basis and perspective vector for each square
uniform float MotionPhase;   // one slow cycle in [0, 1)
uniform vec3 Transition;     // opening ms, closing ms, card visibility shared with the sprites
uniform vec3 PageTurn;       // cosine, sine and pass (0 all, 1 base, 2 front faces)
uniform vec3 RailMetrics;    // hub rail half, inlay inset, inlay half
uniform vec4 SlotMetrics;    // face half, hover lift scale, pointer margin, icon half

const float PI = 3.14159265;
const float TAU = 6.28318531;
const vec2 LIGHT = vec2(-0.60, -0.80);
const vec3 INK = vec3(0.026, 0.030, 0.044);
const vec3 IVORY = vec3(1.00, 0.95, 0.82);

void over(inout vec4 layer, vec3 color, float alpha) {
    layer = vec4(color * alpha, alpha) + layer * (1.0 - alpha);
}

float band(float offset, float halfWidth, float pixel) {
    return clamp((halfWidth - offset) / pixel + 0.5, 0.0, 1.0)
         - clamp((-halfWidth - offset) / pixel + 0.5, 0.0, 1.0);
}

float boxMask(vec2 p, vec2 halfSize, vec2 pixel) {
    return band(p.x, halfSize.x, pixel.x) * band(p.y, halfSize.y, pixel.y);
}

vec2 tangent(vec2 axis) { return vec2(-axis.y, axis.x); }

vec2 localPoint(vec2 p, vec2 axis) {
    return vec2(dot(p, axis), dot(p, tangent(axis)));
}

float cutMask(vec2 p, vec2 axis, vec2 size, bool triangle, vec2 pixel) {
    vec2 slope = normalize(size.yx);
    float aa = max(pixel.x, pixel.y) * 0.55;
    float sum = 0.0;
    for (int i = 0; i < 4; i++) {
        vec2 offset = vec2((i == 0 || i == 3) ? -0.25 : 0.25, i < 2 ? -0.25 : 0.25);
        vec2 q = p + localPoint(offset * pixel, axis);
        float d = triangle ? max(q.x - size.x, dot(vec2(-q.x, abs(q.y)), slope)) : dot(abs(q) - vec2(size.x, 0.0), slope);
        sum += clamp(0.5 - d / aa, 0.0, 1.0);
    }
    return 0.25 * sum;
}

void metalRail(inout vec4 layer, float offset, float width, vec2 radial, float pixel, vec3 metal) {
    width = max(width, 0.56 * pixel);
    float mask = band(offset, width, pixel);
    if (mask <= 0.0) {
        return;
    }
    float shoulder = 0.48 * width;
    float shoulderCenter = width - 0.5 * shoulder;
    float inside = band(offset + shoulderCenter, 0.5 * shoulder, pixel);
    float outside = band(offset - shoulderCenter, 0.5 * shoulder, pixel);
    float key = dot(radial, LIGHT);
    vec3 face = mix(metal * 0.53, mix(metal, IVORY, 0.46), smoothstep(-0.80, 0.87, key));
    vec3 innerBevel = mix(metal * 0.38, IVORY, smoothstep(-0.70, 1.0, -key));
    vec3 outerBevel = mix(metal * 0.38, IVORY, smoothstep(-0.70, 1.0, key));
    vec3 filtered = face + ((innerBevel - face) * inside + (outerBevel - face) * outside) / mask;
    over(layer, filtered, mask);
}

void ruler(inout vec4 layer, float r, float rim, float angle, float pixel, vec3 metal) {
    float stepAngle = TAU / 64.0;
    float tick = floor(angle / stepAngle + 0.5);
    bool major = mod(tick, 4.0) == 0.0;
    float end = rim + 1.20;
    float start = rim - (major ? 4.9 : 2.8);
    float side = r * sin(angle - tick * stepAngle);
    float mask = band(side, major ? 0.31 : 0.22, pixel) * band(r - 0.5 * (start + end), 0.5 * (end - start), pixel);
    over(layer, major ? mix(metal, IVORY, 0.69) : metal, mask * (major ? 0.96 : 0.66));
}

float facetLight(vec2 p, vec2 axis, vec2 extent, vec2 pixel) {
    vec2 face = clamp(p / (0.6 * max(pixel.x, pixel.y)), -1.0, 1.0) * normalize(extent.yx);
    return dot(face, localPoint(LIGHT, axis));
}

void bezelMark(inout vec4 layer, vec2 discPos, float angle, float rim, vec2 pixel, vec3 metal) {
    float index = floor(angle / (PI * 0.25) + 0.5);
    float a = index * PI * 0.25 - PI * 0.5;
    vec2 axis = vec2(cos(a), sin(a));
    vec2 p = localPoint(discPos, axis) - vec2(rim + 2.0, 0.0);
    bool cardinal = mod(index, 2.0) == 0.0;
    vec2 extent = cardinal ? vec2(6.0, 4.9) : vec2(4.1, 3.1);
    if (any(greaterThan(abs(p), extent + 3.0))) {
        return;
    }

    vec2 shadow = p - localPoint(-LIGHT * 1.25, axis);
    over(layer, INK, 0.64 * cutMask(shadow, axis, extent + 0.75, false, pixel * 1.6));
    over(layer, INK, cutMask(p, axis, extent + 0.45, false, pixel));
    float light = facetLight(p, axis, extent, pixel);
    vec3 setting = mix(metal * 0.40, IVORY, smoothstep(-0.82, 0.85, light));
    over(layer, setting, cutMask(p, axis, extent, false, pixel));

    vec2 stone = extent * 0.63;
    over(layer, INK, cutMask(p, axis, stone + 0.25, false, pixel));
    vec3 jewel = mix(0.12 * AccentColor + 0.035, 0.72 * AccentColor + 0.23, smoothstep(-0.88, 0.82, light));
    over(layer, jewel, cutMask(p, axis, stone, false, pixel));
    vec2 glint = p - localPoint(LIGHT * (cardinal ? 0.60 : 0.32), axis);
    over(layer, mix(AccentColor, IVORY, 0.73), cutMask(glint, axis, stone * 0.31, false, pixel));
}

void dividers(inout vec4 layer, float r, float angle, float pixel, vec3 metal) {
    if (SlotCount <= 1.0) {
        return;
    }
    float inner = WheelRadii.x;
    float outer = WheelRadii.y;
    float stepAngle = TAU / SlotCount;
    float side = r * sin(mod(angle, stepAngle) - stepAngle * 0.5);
    float mask = band(side, 0.29, pixel) * band(r - (inner + outer) * 0.5, (outer - inner) * 0.5, pixel);
    over(layer, metal, mask * 0.68);
}

void pointer(inout vec4 layer, vec2 pixel, vec3 metal) {
    if (HoverSector.w <= 0.0) {
        return;
    }
    float tip = WheelRadii.y + 11.2;
    vec2 size = vec2(6.7, 3.9);
    vec2 p = localPoint(wheelPos, Dial.xy) - vec2(tip, 0.0);
    if (abs(p.y) > size.y + 2.8 || abs(p.x - size.x * 0.5) > size.x * 0.5 + 2.8) {
        return;
    }
    vec2 shadow = p - localPoint(-LIGHT, Dial.xy);
    over(layer, INK, 0.70 * cutMask(shadow + vec2(1, 0), Dial.xy, size + vec2(1.5, 0.4), true, pixel * 1.4));
    over(layer, INK, cutMask(p + vec2(1.0, 0), Dial.xy, size + vec2(1.55, 0.55), true, pixel));
    vec2 light = localPoint(LIGHT, Dial.xy);
    float foldedFace = smoothstep(-pixel.y * 0.5, pixel.y * 0.5, p.y) * 2.0 - 1.0;
    vec3 blade = mix(metal * 0.68, IVORY, 0.53 + 0.44 * foldedFace * light.y);
    float ridge = band(p.y, 0.31, max(pixel.x, pixel.y));
    blade = mix(blade, vec3(1.0, 0.98, 0.91), ridge);
    over(layer, blade, cutMask(p, Dial.xy, size, true, pixel));
}

const float NEEDLE_FRONT = 14.6;
const float NEEDLE_BACK = 8.6;
const float NEEDLE_WAIST = 3.85;

float needleMask(vec2 p, float size, vec2 axis, vec2 pixel) {
    vec2 frontNormal = normalize(vec2(NEEDLE_WAIST, NEEDLE_FRONT));
    vec2 backNormal = normalize(vec2(NEEDLE_WAIST, NEEDLE_BACK));
    float aa = max(pixel.x, pixel.y) * 0.55;
    float mask = 0.0;
    for (int i = 0; i < 4; i++) {
        vec2 offset = vec2(i < 2 ? -0.25 : 0.25, (i % 2 == 0) ? -0.25 : 0.25);
        vec2 q = p + localPoint(offset * pixel, axis);
        float d = max(
            dot(vec2(q.x - NEEDLE_FRONT * size, abs(q.y)), frontNormal),
            dot(vec2(-q.x - NEEDLE_BACK * size, abs(q.y)), backNormal)
        );
        mask += 0.25 * clamp(0.5 - d / aa, 0.0, 1.0);
    }
    return mask;
}

void compass(inout vec4 layer, vec2 pixel, vec3 metal, float needleScale) {
    vec2 axis = Dial.xy;
    float scale = min(1.0, (WheelRadii.x - 4.0) / NEEDLE_FRONT) * needleScale;
    vec2 p = localPoint(wheelPos, axis) / scale;
    vec2 footprint = pixel / scale;
    vec2 under = p + localPoint(LIGHT * 0.82, axis);
    float shadow = needleMask(under, 1.0, axis, footprint) - needleMask(under, 0.55, axis, footprint);
    over(layer, INK, 0.63 * shadow);

    float shell = needleMask(p, 1.0, axis, footprint);
    float opening = needleMask(p, 0.59, axis, footprint);
    float forward = clamp(0.5 + p.x / dot(abs(axis), footprint), 0.0, 1.0);
    float lower = clamp(0.5 + p.y / dot(abs(tangent(axis)), footprint), 0.0, 1.0);
    float light = facetLight(p, axis, vec2(mix(NEEDLE_BACK, NEEDLE_FRONT, forward), NEEDLE_WAIST), footprint);
    float lit = smoothstep(-0.90, 0.90, light);
    vec2 key = localPoint(LIGHT, axis);
    float keyAbove = 0.5 - 0.5 * key.y;
    vec3 longUpper = mix(metal, IVORY, 0.53 + 0.32 * keyAbove);
    vec3 longLower = metal * (0.78 - 0.27 * keyAbove + 0.06 * key.x);
    vec3 shortUpper = mix(metal * 0.72, IVORY, 0.16 + 0.21 * keyAbove);
    vec3 shortLower = metal * (0.46 - 0.16 * keyAbove);
    vec3 upperFace = mix(shortUpper, longUpper, forward);
    vec3 lowerFace = mix(shortLower, longLower, forward);
    over(layer, mix(upperFace, lowerFace, lower), shell - opening);

    float well = needleMask(p, 0.49, axis, footprint);
    over(layer, mix(INK, metal * 0.65, 1.0 - lit), opening - well);
    float crystal = needleMask(p, 0.255, axis, footprint);
    float reflected = clamp(0.52 + 0.43 * light + 0.18 * dot(localPoint(Dial.zw, axis), vec2(forward * 2.0 - 1.0, lower * 2.0 - 1.0)), 0.0, 1.0);
    vec3 gem = mix(AccentColor * 0.31 + 0.06, mix(AccentColor, IVORY, 0.70), reflected);
    over(layer, gem, crystal);
}

vec3 slotColor(int index) {
    int rgb = int(SlotData[index * 4 + 3]);
    return vec3((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255) / 255.0;
}

float sectorMask(float r, float distanceToAxis, float aa, float halfArc, float inner, float outer) {
    float sides = halfArc >= PI - 0.0001 ? 1.0 : smoothstep(-0.5 * aa, 0.5 * aa, r * (halfArc - distanceToAxis));
    return sides * band(r - (inner + outer) * 0.5, (outer - inner) * 0.5, aa);
}

// Invert screen = basis * local / (1 + dot(perspective, local)).
vec2 facePoint(vec2 screen, mat2 inverseBasis, vec2 perspective) {
    vec2 q = inverseBasis * screen;
    return q / (1.0 - dot(perspective, q));
}

void sockets(inout vec4 layer, vec2 pixel, vec3 metal) {
    int count = int(SlotCount);
    int equipped = int(SlotSelection.y);
    const vec2 axis = vec2(1.0, 0.0);
    float arrivalScale = 0.92 + 0.08 * Transition.z;
    mat2 rotation = mat2(PageTurn.xy, tangent(PageTurn.xy));
    bool mounts = PageTurn.z != 2.0, faces = PageTurn.z != 1.0;
    for (int order = 0; order < count; order++) {
        int i = order;
        if (equipped >= 0 && order >= equipped) {
            i = order == count - 1 ? equipped : order + 1;
        }
        int base = i * 4;
        bool chosen = i == equipped;
        float lift = SlotLift[i];
        float scale = (1.0 + SlotMetrics.y * lift) * arrivalScale;
        vec2 center = vec2(SlotData[base], SlotData[base + 1]);
        if (Transition.z < 1.0) {
            center -= center / max(length(center), 0.001) * (2.65 * (1.0 - Transition.z));
        }
        vec2 delta = wheelPos - center;
        vec2 faceDelta = wheelPos - rotation * center;
        vec2 p = delta / scale;
        vec2 footprint = pixel / scale;
        float radius = SlotData[base + 2];
        float faceScale = chosen ? EquippedScale * arrivalScale : scale;
        if (max(abs(delta.x), abs(delta.y)) > (radius + 5.5) * scale && max(abs(faceDelta.x), abs(faceDelta.y)) > 15.5 * faceScale + 2.0) {
            continue;
        }
        int f = 6 * i;
        mat2 basis = mat2(FaceTransform[f], FaceTransform[f+2], FaceTransform[f+1], FaceTransform[f+3]);
        vec2 perspective = vec2(FaceTransform[f+4], FaceTransform[f+5]);
        mat2 inverseBasis = inverse(basis);
        vec2 face = facePoint(faceDelta, inverseBasis, perspective);
        mat2 jacobian = (1.0 + dot(perspective, face)) * (inverseBasis + outerProduct(face, perspective * inverseBasis));
        vec2 facePixel = abs(jacobian[0]) * pixel.x + abs(jacobian[1]) * pixel.y;
        float height = 0.2 + 2.1 * lift;
        vec2 under = p + LIGHT * (0.7 + height);
        vec2 penumbra = footprint + vec2(0.48 + 0.48 * height);
        vec2 faceUnder = under * scale + (faceDelta - delta);
        float strength = 0.51 + 0.21 * lift;
        float mountShadow = cutMask(under, axis, vec2(radius + 0.4), false, penumbra);
        float faceShadow = faces ? boxMask(facePoint(faceUnder, inverseBasis, perspective) / scale, vec2(9.2), penumbra) : 0.0;
        float outlineMask = cutMask(p, axis, vec2(radius + 0.35), false, footprint);
        float metalMask = cutMask(p, axis, vec2(radius), false, footprint);
        float backingMask = cutMask(p, axis, vec2(radius - (chosen ? 0.82 : 1.35)), false, footprint);
        if (mounts) {
            over(layer, INK * 0.56, max(mountShadow, faceShadow) * strength);
        } else {
            // The combined shadow sits behind the mount. Emit only its exposed excess
            // when the page's moving faces are drawn separately above that mount.
            float uncovered = (1.0 - outlineMask) * (1.0 - metalMask) * (1.0 - backingMask);
            float excess = max(0.0, faceShadow - mountShadow) * strength / (1.0 - mountShadow * strength);
            over(layer, INK * 0.56, excess * uncovered);
        }

        vec3 school = slotColor(i);
        float key = facetLight(p, axis, vec2(radius), footprint);
        vec3 alloy = mix(metal, 0.14 + 0.70 * school, 0.42);
        vec3 edge = mix(alloy * 0.44, mix(alloy, IVORY, 0.51), smoothstep(-0.82, 0.82, key));
        float diagonal = dot(p, vec2(0.82, -0.57));
        float catchLight = (1.0 - smoothstep(0.6, 4.2, abs(diagonal - mix(-15.0, 15.0, lift)))) * (4.0 * lift * (1.0 - lift));
        float glint = 0.56 * catchLight;
        if (mounts) {
            over(layer, INK, outlineMask);
            over(layer, mix(edge, IVORY, glint), metalMask);
            vec3 backing = mix(INK + 0.03, alloy * 0.45, 0.48 + 0.27 * key);
            if (chosen) {
                bool horizontal = abs(p.x) > abs(p.y);
                vec2 facet = horizontal ? p : p.yx;
                float aa = max(footprint.x, footprint.y);
                float split = smoothstep(-0.5 * aa, 0.5 * aa, -facet.y);
                float tip = clamp((abs(facet.x) - 9.0) / max(radius - 9.0, 1.0), 0.0, 1.0);
                float facing = sign(facet.x) * (horizontal ? LIGHT.x : LIGHT.y);
                vec3 pigment = school / max(0.45, max(school.r, max(school.g, school.b)));
                vec3 deep = 0.035 + 0.41 * pigment;
                vec3 lit = mix(0.12 + 0.85 * pigment, IVORY, 0.20);
                backing = mix(deep, lit, clamp(0.15 + 0.58 * split + 0.16 * facing + 0.12 * tip, 0.0, 1.0));
                float reflection = 0.5 + 0.5 * cos(TAU * MotionPhase + dot(p, vec2(0.18, -0.13)));
                float ridge = band(facet.y, 0.26, aa) * (0.30 + 0.25 * reflection) * tip;
                backing = mix(backing, mix(pigment, IVORY, 0.70), ridge);
            }
            over(layer, backing, backingMask);
        }

        if (!faces) {
            continue;
        }
        if (chosen) {
            float cardHeight = 1.0 - 0.18 * cos(TAU * MotionPhase);
            vec2 cast = facePoint(faceDelta + LIGHT * (cardHeight * arrivalScale), inverseBasis, perspective);
            vec2 edge = abs(cast) - vec2(8.7 * faceScale);
            float distance = length(max(edge, 0.0)) + min(max(edge.x, edge.y), 0.0);
            float soft = 0.95 + 0.51 * cardHeight + 0.5 * max(pixel.x, pixel.y);
            over(layer, INK * 0.54, 0.73 * (1.0 - smoothstep(-soft, soft, distance)));
        }
        p = face / faceScale;
        footprint = facePixel / faceScale;
        float join = smoothstep(-footprint.x, footprint.x, abs(p.x) - abs(p.y));
        vec2 faceLight = LIGHT * basis;
        float sideLight = mix(sign(p.y) * faceLight.y, sign(p.x) * faceLight.x, join);
        vec3 frame = mix(alloy * 0.52, mix(alloy, IVORY, 0.60), 0.5 + 0.5 * sideLight);
        frame = mix(frame, IVORY, min(1.0, 0.19 * lift + glint));
        over(layer, INK, boxMask(p, vec2(SlotMetrics.x), footprint));
        over(layer, frame, boxMask(p, vec2(SlotMetrics.w + 1.0), footprint));
        over(layer, vec3(26, 19, 32) / 255.0, boxMask(p, vec2(SlotMetrics.w), footprint));
    }
}

const vec3 PAGE_IVORY = vec3(244, 234, 202);
const float PAGE_RIM_LIGHT[8] = float[8](0.52, 0.75, 0.60, 0.43, 0.21, 0.40, 0.69, 0.80);
const float PAGE_GEM_LIGHT[8] = float[8](0.68, 0.85, 0.43, 0.15, 0.54, 0.32, 0.40, 0.65);
const vec3 PAGE_WELL[8] = vec3[8](
    vec3(34,33,34), vec3(35,34,34), vec3(40,38,38), vec3(48,44,43),
    vec3(64,59,54), vec3(60,53,48), vec3(48,44,42), vec3(40,38,37)
);

// Radius in the eight-sided marquise. Each quadrant has a different shoulder.
float pageHull(vec2 p, out int side) {
    bool left = p.x < 0.0, top = p.y < 0.0;
    vec2 shoulder = top ? vec2(left ? 0.49 : 0.50, 0.72) : (left ? vec2(0.49, 0.72) : vec2(0.48, 0.74));
    vec2 q = abs(p);
    float end = q.x + q.y * (1.0 - shoulder.x) / shoulder.y;
    float flank = q.y + q.x * (1.0 - shoulder.y) / shoulder.x;
    if (top) {
        side = left ? (end > flank ? 0 : 1) : (end > flank ? 3 : 2);
    } else {
        side = left ? (end > flank ? 7 : 6) : (end > flank ? 4 : 5);
    }
    return max(end, flank);
}

float pageSide(vec2 a, vec2 b, vec2 p) {
    return (b.x - a.x) * (p.y - a.y) - (b.y - a.y) * (p.x - a.x);
}

// The tilted ridge ends inside the stone. Two quadrilateral facets span its length.
int pageGemFacet(vec2 p) {
    const vec2 l = vec2(-0.39, 0.055), r = vec2(0.30, -0.14);
    vec2 a = p.x < l.x ? vec2(-0.74, 0.0) : (p.x < r.x ? l : r);
    vec2 b = p.x < l.x ? l : (p.x < r.x ? r : vec2(0.74, 0.0));
    if (pageSide(a, b, p) < 0.0) {
        if (pageSide(l, vec2(-0.49*0.74, -0.72*0.72), p) < 0.0) {
            return 0;
        }
        if (pageSide(r, vec2(0.0, -0.72), p) < 0.0) {
            return 1;
        }
        if (pageSide(r, vec2(0.50*0.74, -0.72*0.72), p) < 0.0) {
            return 2;
        }
        return 3;
    }
    if (pageSide(l, vec2(-0.49*0.74, 0.72*0.72), p) > 0.0) {
        return 7;
    }
    if (pageSide(l, vec2(0.0, 0.72), p) > 0.0) {
        return 6;
    }
    if (pageSide(r, vec2(0.48*0.74, 0.74*0.72), p) > 0.0) {
        return 5;
    }
    return 4;
}

vec4 pageStoneSample(vec2 q, float shadowDrop, float lift, vec3 warm) {
    int side, unused;
    float hull = pageHull(q, side);
    if (hull > 1.0) {
        float shadow = pageHull(q - vec2(0.0, shadowDrop), unused);
        return shadow <= 1.09 ? vec4(24, 27, 29, 1) : vec4(0.0);
    }
    if (pageHull(q / vec2(0.74, 0.72), unused) <= 1.0) {
        int facet = pageGemFacet(q);
        vec3 gem = facet < 4 ? mix(warm, PAGE_IVORY, PAGE_GEM_LIGHT[facet]) : mix(vec3(22, 21, 25), warm, PAGE_GEM_LIGHT[facet]);
        return vec4(mix(PAGE_WELL[facet], gem, lift), 1.0);
    }
    if (hull <= 0.73) {
        return vec4(37, 38, 40, 1);
    }
    vec3 rim = mix(vec3(76, 68, 59), PAGE_IVORY, PAGE_RIM_LIGHT[side] * (0.62 + 0.38 * lift));
    return vec4(rim, 1.0);
}

void pageStone(inout vec4 layer, float radius, float position, float size, float alpha, float lift, vec2 pixel) {
    if (alpha <= 0.0) {
        return;
    }
    float angle = position * 10.4 / radius;
    vec2 axis = vec2(cos(angle), -sin(angle));
    vec2 p = localPoint(wheelPos, axis) - vec2(0.0, radius);
    vec2 halfSize = mix(vec2(3.15, 1.67), vec2(4.40, 3.02), lift);
    vec2 extent = size * halfSize;
    if (any(greaterThan(abs(p), 1.09 * extent + vec2(0.0, 0.22 * size) + max(pixel.x, pixel.y)))) {
        return;
    }

    vec2 q = p / extent;
    vec2 dx = localPoint(vec2(pixel.x, 0.0), axis) / extent;
    vec2 dy = localPoint(vec2(0.0, pixel.y), axis) / extent;
    vec3 warm = mix(255.0 * AccentColor, PAGE_IVORY, 0.17);
    // Stratify both axes so even a nearly horizontal facet crosses the pixel gradually.
    const int yRank[16] = int[16](0,10,14,6, 12,4,2,8, 7,13,11,3, 9,1,5,15);
    vec4 sum = vec4(0.0);
    for (int i = 0; i < 16; i++) {
        vec2 sampleOffset = (vec2(i, yRank[i]) + 0.5) / 16.0 - 0.5;
        sum += pageStoneSample(q + dx * sampleOffset.x + dy * sampleOffset.y, 0.22 / halfSize.y, lift, warm);
    }
    if (sum.a > 0.0) {
        over(layer, sum.rgb / (255.0 * sum.a), alpha * sum.a / 16.0);
    }
}

void pagination(inout vec4 layer, float rim, vec2 pixel) {
    float radius = max(1.0, min(rim + SlotMetrics.z + 5.0, ceil(Viewport.y * 0.5) - 4.5));
    // Only the small band beneath the wheel needs an angular lookup.
    if (abs(wheelPos.x) > 42.0 || wheelPos.y > radius + 5.0 || wheelPos.y < radius - 5.0 - 670.0 / radius) {
        return;
    }
    int visible = min(int(PageInfo.y), 7);
    float lastWindow = PageInfo.y - float(visible);
    float window = clamp(PageWindow, 0.0, lastWindow);
    float first = floor(window + 0.5);
    float midpoint = 0.5 * float(visible - 1) + window - first;
    float index = atan(wheelPos.x, wheelPos.y) * radius / 10.4 + midpoint;
    // At most two sockets can touch one pixel, including its AA footprint.
    int begin = max(0, int(ceil(index - 0.56)));
    int end = min(visible - 1, int(floor(index + 0.56)));
    for (int j = begin; j <= end; j++) {
        float position = float(j) - midpoint;
        float edge = abs(position);
        float extraPages = position < 0.0 ? window : lastWindow - window;
        float hint = smoothstep(0.0, 1.0, extraPages) * smoothstep(2.0, 3.0, edge);
        float alpha = visible == 7 ? 1.0 - smoothstep(3.0, 3.5, edge) : 1.0;
        float size = mix(1.0, 0.64, hint) * mix(0.78, 1.0, alpha);
        pageStone(layer, radius, position, size, alpha, PageLift[j], pixel);
    }
}

// Layer filters operate on premultiplied composites so overlapping cuts fade as one surface.
float discVisibility(float r, float angle, float rim) {
    float opening = Transition.x, closing = Transition.y;
    float side = abs(mod(angle + PI, TAU) - PI) / PI;
    float front = (rim + 24.0) * smoothstep(0.0, 158.0, opening) - 7.0;
    float aperture = smoothstep(r - 7.0, r + 7.0, front);
    float sweep = 1.25 * smoothstep(26.0, 225.0, opening) - 0.14;
    float rimLight = 0.20 * smoothstep(35.0, 130.0, opening) + 0.80 * smoothstep(side - 0.13, side + 0.09, sweep);
    float rimBand = smoothstep(rim - 12.0, rim - 5.0, r);
    float openingMask = aperture * mix(1.0, rimLight, rimBand);
    if (closing <= 0.0) {
        return openingMask;
    }
    float retreat = 1.0 - smoothstep(5.0 + 20.0 * (1.0 - side), 97.0 + 15.0 * (1.0 - side), closing);
    float closingFront = mix(rim + 18.0, -9.0, smoothstep(6.0, 142.0, closing));
    return openingMask * smoothstep(r - 9.0, r + 9.0, closingFront) * mix(1.0, retreat, rimBand);
}

void main() {
    float opening = Transition.x, closing = Transition.y;
    if (opening <= 0.0 || closing >= 150.0) {
        fragColor = vec4(0.0);
        return;
    }
    vec2 screenPixel = max(fwidth(wheelPos), vec2(0.001));
    if (PageTurn.z == 2.0) {
        vec4 faces = vec4(0.0);
        if (length(wheelPos) < WheelRadii.y + 11.0) {
            vec3 metal = mix(vec3(0.74, 0.55, 0.33), 0.22 + 0.64 * AccentColor, 0.21);
            sockets(faces, screenPixel, metal);
        }
        fragColor = vec4(faces.rgb / max(faces.a, 1e-8), faces.a);
        return;
    }
    bool moving = opening < 225.0 || closing > 0.0;
    float discScale = moving ? (0.967 + 0.033 * smoothstep(0.0, 170.0, opening)) * (1.0 - 0.05 * smoothstep(0.0, 144.0, closing)) : 1.0;
    vec2 discPos = wheelPos / discScale;
    vec2 pixel = screenPixel / discScale;
    float r = length(discPos);
    float aa = max(fwidth(r), max(pixel.x, pixel.y));
    float hub = WheelRadii.x, rim = WheelRadii.y;
    vec2 radial = discPos / max(r, 0.001);
    float angle = r > 0.001 ? atan(discPos.y, discPos.x) + PI * 0.5 : 0.0;
    float y = clamp((wheelPos.y + floor(Viewport.y * 0.5)) / Viewport.y, 0.0, 1.0);
    vec3 shade = mix(vec3(23, 16, 33), vec3(16, 9, 26), y) / 255.0;
    float alpha = mix(64.0, 102.0, y) / 255.0;
    if (moving) {
        alpha *= smoothstep(0.0, 155.0, opening) * (1.0 - smoothstep(0.0, 150.0, closing));
    }
    vec4 layer = vec4(shade * alpha, alpha);
    vec3 metal = mix(vec3(0.74, 0.55, 0.33), 0.22 + 0.64 * AccentColor, 0.21);
    if (r < rim + 11.0) {
        vec4 backdrop = layer;
        float outline = rim + 1.8;
        float shadowDist = length(discPos - vec2(0.6, 0.9)) - outline;
        float shadow = (1.0 - smoothstep(0.0, 3.4, shadowDist)) * smoothstep(rim - 0.5, outline, r);
        over(layer, INK, 0.35 * shadow);
        float face = smoothstep(hub - aa, hub + aa, r);
        float sky = smoothstep(-0.58, 0.91, dot(discPos / rim, LIGHT));
        vec3 shadeColor = mix(INK, AccentColor * 0.15, 0.38);
        vec3 skyColor = mix(vec3(0.39, 0.42, 0.48), 0.12 + 0.52 * AccentColor, 0.48);
        vec3 enamel = mix(shadeColor, skyColor, sky * sky);
        float edgeDist = min(abs(r - hub), abs(r - rim));
        enamel *= 0.64 + 0.36 * smoothstep(0.4, 3.2, edgeDist);
        enamel = mix(INK + 0.040 * sky, enamel, face);
        float inlayRadius = rim - RailMetrics.y;
        float track = smoothstep(inlayRadius - aa, inlayRadius + aa, r);
        enamel = mix(enamel, INK + vec3(0.063, 0.055, 0.049) * sky, track);
        float disc = clamp(0.5 - (r - outline) / aa, 0.0, 1.0);
        over(layer, enamel, disc * mix(mix(0.68, 0.84, face), 0.95, track));
        int equipped = int(SlotSelection.y);
        if (equipped >= 0 && r > hub - aa && r < inlayRadius + aa) {
            float arc = abs(mod(angle - float(equipped) * TAU / SlotCount + PI, TAU) - PI);
            float mask = sectorMask(r, arc, aa, PI / SlotCount, hub, inlayRadius);
            float depth = clamp((r - hub) / (inlayRadius - hub), 0.0, 1.0);
            vec3 pigment = slotColor(equipped);
            vec3 glaze = mix(
                INK * 0.65 + pigment * 0.04, vec3(0.052) + pigment * 0.29,
                0.15 + 0.66 * depth + 0.16 * sky
            );
            over(layer, glaze, mask * 0.84);
        }
        float lip = 0.0;
        vec3 highlight = IVORY;
        if (HoverSector.w > 0.0 && SlotSelection.x >= 0.0) {
            vec3 hoverColor = slotColor(int(SlotSelection.x));
            highlight = mix(hoverColor, IVORY, 0.70);
            float arc = abs(mod(angle - HoverSector.z + 0.5 * PI, TAU) - PI);
            float hover = sectorMask(r, arc, aa, HoverSector.w, HoverSector.x, HoverSector.y);
            lip = hover * (1.0 - 0.5 * smoothstep(0.0, HoverSector.w, arc)) * (0.58 + 0.42 * SlotLift[int(SlotSelection.x)]);
            float nearEdge = exp(-max(HoverSector.y - r - 0.6, 0.0) * 0.19);
            over(layer, mix(hoverColor, IVORY, 0.16), 0.22 * hover + 0.43 * lip * nearEdge);
        }
        dividers(layer, r, angle, aa, metal);
        if (r < hub) {
            over(layer, vec3(0.0), 0.7 * (1.0 - r / hub));
        }
        metalRail(layer, r - (hub - 2.45), 0.51, -radial, aa, metal);
        metalRail(layer, r - hub, RailMetrics.x, radial, aa, metal);
        float inlay = r - inlayRadius;
        over(layer, INK, 0.86 * band(inlay, RailMetrics.z, aa));
        vec3 inlayMetal = mix(metal, 0.13 + 0.73 * AccentColor, 0.66);
        metalRail(layer, inlay, 0.58, -radial, aa, inlayMetal);
        if (r > rim - 7.5) {
            ruler(layer, r, rim, angle, aa, metal);
        }
        metalRail(layer, r - (rim - 1.05), 0.57, -radial, aa, metal);
        metalRail(layer, r - (rim + 1.20), 0.78, radial, aa, metal);
        over(layer, highlight, lip * band(r - (HoverSector.y - 0.7), 0.84, aa));
        if (r > rim - 7.5) {
            bezelMark(layer, discPos, angle, rim, pixel, metal);
        }
        if (moving) {
            layer = mix(backdrop, layer, discVisibility(r, angle, rim));
        }
    }
    float screenRadius = r * discScale;
    if (screenRadius < rim + 11.0 && Transition.z > 0.0) {
        vec4 disc = layer;
        sockets(layer, screenPixel, metal);
        if (Transition.z < 1.0) {
            layer = mix(disc, layer, Transition.z);
        }
    }
    if (screenRadius < min(hub, NEEDLE_FRONT + 3.0)) {
        float scale = moving ? (0.81 + 0.19 * smoothstep(0.0, 97.0, opening)) * (1.0 - 0.13 * smoothstep(42.0, 148.0, closing)) : 1.0;
        vec4 disc = layer;
        compass(layer, screenPixel, metal, scale);
        if (moving) {
            layer = mix(disc, layer, smoothstep(0.0, 65.0, opening) * (1.0 - smoothstep(49.0, 150.0, closing)));
        }
    }
    if (screenRadius > rim + 8.0 && screenRadius < rim + SlotMetrics.z) {
        vec4 disc = layer;
        pointer(layer, screenPixel, metal);
        if (moving) {
            layer = mix(disc, layer, smoothstep(80.0, 181.0, opening) * (1.0 - smoothstep(0.0, 66.0, closing)));
        }
    }
    if (PageInfo.y > 1.0) {
        vec4 before = layer;
        pagination(layer, rim, screenPixel);
        if (moving) {
            layer = mix(before, layer, smoothstep(95.0, 205.0, opening) * (1.0 - smoothstep(0.0, 78.0, closing)));
        }
    }
    fragColor = vec4(layer.rgb / max(layer.a, 1e-8), layer.a);
}
