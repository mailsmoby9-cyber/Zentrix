#version 330

#moj_import <minecraft:dynamictransforms.glsl>

in vec4 vertexColor;

out vec4 fragColor;

/* Байер 4x4 — чтобы тёмные градиенты HUD не полосились на 8-битном буфере. */
const float BAYER[16] = float[16](
     0.0,  8.0,  2.0, 10.0,
    12.0,  4.0, 14.0,  6.0,
     3.0, 11.0,  1.0,  9.0,
    15.0,  7.0, 13.0,  5.0
);

void main() {
    vec4 color = vertexColor;
    if (color.a <= 0.0) {
        discard;
    }
    color *= ColorModulator;

    /* Принудительный монохром: даже если откуда-то прилетел цветной вершинный
       цвет, интерфейс останется чёрно-белым. */
    float luma = dot(color.rgb, vec3(0.2126, 0.7152, 0.0722));
    color.rgb = vec3(luma);

    /* Dither на видимых глазу тёмных участках, где иначе видна «лестница». */
    ivec2 p = ivec2(mod(gl_FragCoord.xy, 4.0));
    float d = (BAYER[p.x + p.y * 4] / 16.0 - 0.5);
    color.rgb += d * (1.0 / 255.0) * (1.0 - clamp(luma, 0.0, 1.0));

    fragColor = vec4(clamp(color.rgb, 0.0, 1.0), color.a);
}
