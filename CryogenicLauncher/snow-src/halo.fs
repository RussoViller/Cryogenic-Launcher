// O clarão em volta do botão e o anel que escapa quando ele é clicado.
void material(inout MaterialInputs material) {
    prepareMaterial(material);
    highp vec2 p = variable_obj.xy; highp vec2 q = vec2(max(abs(p.x) - 0.147, 0.0), p.y); float d = length(q) - 0.078;
    float edge = 1.0 - smoothstep(0.075, 0.150, d); float g = exp(-max(d, 0.0) / 0.030) * smoothstep(-0.020, 0.0, d) * edge;
    float a = g * materialParams.power;
    float w = materialParams.wave; if (w > 0.0) { float x = (d - w * 0.135) / (0.006 + 0.010 * w); a += exp(-x * x) * (1.0 - w) * (1.0 - w) * 0.85 * edge; }
    a = clamp(a, 0.0, 1.0);
    material.baseColor = vec4(materialParams.color * a, a * 0.72);
}
