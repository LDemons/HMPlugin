#version 330
#extension GL_ARB_separate_shader_objects : require

// text.vsh de Minecraft 26.3 con un cambio: el texto de la barra de jefe del recordatorio de eventos
// (EventManager.reminder) se mueve arriba a la izquierda. Ese texto lleva el color (253, G, B):
// G = linea (bits 0-4) + estilo (bits 5-6: 0 descripcion, 1 titulo, 2 fondo, 3 linea roja), B = opacidad (fade in).
// Si Mojang cambia este archivo hay que volver a copiarlo del jar del cliente y repetir el cambio.

#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
#include <minecraft:fog.glsl>
#include <minecraft:sample_lightmap.glsl>
#endif

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
layout(location = 3) in ivec2 UV2;
#endif

#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
uniform sampler2D Sampler2;
layout(location = 0) out float sphericalVertexDistance;
layout(location = 1) out float cylindricalVertexDistance;
#endif

layout(location = 2) out vec4 vertexColor;
layout(location = 3) out vec2 texCoord0;

void main() {
    vec4 pos = ModelViewMat * vec4(Position, 1.0);

#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
    sphericalVertexDistance = fog_spherical_distance(Position);
    cylindricalVertexDistance = fog_cylindrical_distance(Position);
    vertexColor = Color * sample_lightmap(Sampler2, UV2);
#else
    vertexColor = Color;
#endif

#ifdef IS_GUI
    ivec3 c = ivec3(round(Color.rgb * 255.0));
    if (c.r == 253 && c.g < 128) {
        // El texto mide 0 (cada linea vuelve atras con espacios negativos): empieza en el centro de la pantalla.
        // La barra i tiene su texto en y = 3 + 19 i; el mod deja la altura dentro de la letra (de -6 a 12: las
        // letras con tilde y la ñ empiezan 3 mas arriba y el fondo 1).
        pos.x += 4.0 - floor(1.0 / ProjMat[0][0]);
        // 16 en vez de 4: deja libre la primera linea del F3 (fps)
        pos.y = 16.0 + float(c.g & 31) * 10.0 + mod(pos.y + 3.0, 19.0) - 6.0;
        int style = c.g >> 5;
        float a = float(c.b) / 255.0 * Color.a;
        if (style == 0) vertexColor = vec4(0.85, 0.85, 0.85, a);
        else if (style == 1) vertexColor = vec4(1.0, 0.33, 0.33, a);
        else if (style == 2) vertexColor = vec4(0.0, 0.0, 0.0, a * 0.5);
        else vertexColor = vec4(0.67, 0.0, 0.0, a);
    }
#endif

    gl_Position = ProjMat * pos;
    texCoord0 = UV0;
}
