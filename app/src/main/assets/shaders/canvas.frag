precision highp float;
uniform sampler2D uTexSampler;
uniform vec2 uContentSize;
uniform vec2 uOffset;
uniform vec3 uBackground;
varying vec2 vTexCoord;
void main() {
    vec2 uv = (vTexCoord - vec2(0.5) - uOffset) / uContentSize + vec2(0.5);
    if (uv.x < 0.0 || uv.x > 1.0 || uv.y < 0.0 || uv.y > 1.0) {
        gl_FragColor = vec4(uBackground, 1.0);
    } else {
        gl_FragColor = vec4(texture2D(uTexSampler, uv).rgb, 1.0);
    }
}
