void materialVertex(inout MaterialVertexInputs material) {
    highp mat4 m = getWorldFromModelMatrix(); highp mat3 r = mat3(normalize(m[0].xyz), normalize(m[1].xyz), normalize(m[2].xyz));
    material.obj = getPosition();
    material.nrm = getCustom0();
    material.eye = vec4((getUserWorldFromWorldMatrix() * vec4(getWorldCameraPosition(), 1.0)).xyz - (getUserWorldFromWorldMatrix() * material.worldPosition).xyz, 0.0);
    material.eye.xyz = material.eye.xyz * r;                              // para o espaço do botão
    material.lit = vec4(normalize(vec3(-0.42, 0.80, 0.62)) * r, 0.0);    // a luz fica parada na sala: o reflexo passeia quando ele vira
}
