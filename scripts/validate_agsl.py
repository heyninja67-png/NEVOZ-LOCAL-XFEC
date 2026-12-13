#!/usr/bin/env python3
"""Valida a sintaxe/tipos do shader AGSL do Liquid Glass traduzindo-o para GLSL e rodando o glslangValidator.

Não substitui o compilador do Skia no aparelho, mas pega erros de digitação, tipos e nomes reservados
antes de gerar o APK. Em aparelhos o app cai para desfoque simples se o AGSL falhar.
"""
import re
import subprocess
import sys
import tempfile
from pathlib import Path

SOURCE = Path("engine-integration/java/com/nevoz/app/GlassFx.java")
RESERVED = ("half2", "half3", "half4", "float2", "float3", "float4", "shader")


def extract() -> str:
    text = SOURCE.read_text(encoding="utf-8")
    match = re.search(r"AGSL =\n(.*?);\n\n\s+private final RenderNode", text, re.S)
    if not match:
        raise SystemExit("Constante AGSL não encontrada em GlassFx.java")
    pieces = re.findall(r'"((?:[^"\\]|\\.)*)"', match.group(1))
    return "".join(pieces).encode().decode("unicode_escape")


def main() -> int:
    agsl = extract()
    # Nomes de tipos AGSL não podem ser usados como variáveis.
    for name in RESERVED:
        for use in re.finditer(r"\b(?:float|half|int)\s+" + name + r"\b|\b(?:float2|float3|half3)\s+" + name + r"\b", agsl):
            raise SystemExit(f"Uso inválido do nome reservado '{name}': {use.group(0)}")
    body = agsl.replace("uniform shader content;\n", "").replace("half4 main(float2 coord)", "vec4 glassMain(vec2 coord)")
    uniforms = re.findall(r"uniform (?:float|float2|float3) (\w+);", body)
    body = re.sub(r"uniform (?:float|float2|float3) \w+;\n", "", body).replace("content.eval(", "contentEval(")
    types = {"iResolution": "vec2", "iCorner": "float", "iLens": "float", "iRim": "float", "iSat": "float", "iTint": "vec3"}
    block = "".join(f"  {types[u]} {u};\n" for u in uniforms)
    glsl = (
        "#version 450\n#define float2 vec2\n#define float3 vec3\n#define half float\n"
        "#define half3 vec3\n#define half4 vec4\n"
        "layout(binding=0) uniform sampler2D contentTex;\n"
        "layout(std140, binding=1) uniform U {\n" + block + "};\n"
        "vec4 contentEval(vec2 c){ return texture(contentTex, c / iResolution); }\n"
        "layout(location=0) out vec4 outColor;\n" + body +
        "\nvoid main(){ outColor = glassMain(gl_FragCoord.xy); }\n"
    )
    with tempfile.TemporaryDirectory() as tmp:
        path = Path(tmp) / "glass.frag"
        path.write_text(glsl)
        result = subprocess.run(["glslangValidator", "-S", "frag", str(path)], capture_output=True, text=True)
    print(result.stdout + result.stderr)
    if result.returncode != 0:
        return 1
    print("Shader AGSL do Liquid Glass: sintaxe e tipos válidos.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
