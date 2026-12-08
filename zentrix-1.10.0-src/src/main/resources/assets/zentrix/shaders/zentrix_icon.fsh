#version 330

#moj_import <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;

in vec4 vertexColor;
in vec2 texCoord;

out vec4 fragColor;

void main() {
    /* В атласе лежит расстояние до края фигуры: 0.5 — ровно кромка.
       fwidth даёт ширину антиалиасинга в один экранный пиксель — поэтому
       иконка остаётся гладкой и на 12 px, и на 40 px. */
    float dist = texture(Sampler0, texCoord).r;
    float w = max(fwidth(dist), 0.0015);
    float alpha = smoothstep(0.5 - w, 0.5 + w, dist);

    vec4 color = vertexColor * ColorModulator;
    if (color.a <= 0.0 || alpha <= 0.002) {
        discard;
    }

    /* Монохром: интерфейс чёрно-белый независимо от того, что пришло в вершине. */
    float luma = dot(color.rgb, vec3(0.2126, 0.7152, 0.0722));

    /* Мягкий dither по кромке, чтобы мелкие иконки не «звенели». */
    float d = fract(sin(dot(gl_FragCoord.xy, vec2(12.9898, 78.233))) * 43758.5453);

    fragColor = vec4(vec3(luma), color.a * alpha * (0.985 + d * 0.015));
}
