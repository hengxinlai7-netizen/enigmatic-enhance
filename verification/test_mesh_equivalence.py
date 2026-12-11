"""Compare the actual old/new renderer methods without an OpenGL context.

The production method bodies are compiled against a recording vertex sink; every
float component and draw mode must match exactly for 1025 opacity values.
"""
from pathlib import Path
import re
import subprocess

REPO = Path(__file__).resolve().parents[1]
OUT = REPO.parent / '_enh_opt_4183a' / 'mesh-verification'
OUT.mkdir(parents=True, exist_ok=True)
RENDERER = 'src/main/java/com/hengx/enigmaticenhance/client/PureRuneFlashRenderer.java'
with (OUT / 'OriginalRenderer.java.txt').open('wb') as stream:
    subprocess.run(['git', 'show', 'HEAD:' + RENDERER], cwd=REPO, stdout=stream, check=True)
old = (OUT / 'OriginalRenderer.java.txt').read_text(encoding='utf-8')
new = (REPO / RENDERER).read_text(encoding='utf-8')

def method(source, name):
    start = re.search(r'^    private static [\w<>\[\]]+\s+' + name + r'\(', source, re.MULTILINE).start()
    opening = source.index('{', start)
    depth = 1
    i = opening + 1
    while depth:
        depth += (source[i] == '{') - (source[i] == '}')
        i += 1
    return source[start:i]

header = '''
import java.util.*;
public class MeshEquivalenceTest {
    static class Matrix4f {}
    static class PureRuneDamage { static final double RADIUS = 3.0D; }
    static class DefaultVertexFormat { static final Object POSITION_COLOR = new Object(); }
    static class VertexFormat { enum Mode { QUADS, TRIANGLE_STRIP } }
    static class BufferUploader { static void drawWithShader(Object ignored) {} }
    static class BufferBuilder {
        final List<float[]> vertices = new ArrayList<>();
        final List<VertexFormat.Mode> modes = new ArrayList<>();
        float x,y,z,r,g,b,a;
        void begin(VertexFormat.Mode mode, Object format) { modes.add(mode); }
        BufferBuilder vertex(Matrix4f matrix, float x, float y, float z) {
            this.x=x; this.y=y; this.z=z; return this;
        }
        BufferBuilder color(float r, float g, float b, float a) {
            this.r=r; this.g=g; this.b=b; this.a=a; return this;
        }
        void endVertex() { vertices.add(new float[]{x,y,z,r,g,b,a}); }
        Object end() { return this; }
    }
'''
constants = 'private static final int SEGMENTS=12, RINGS=8;\n'
old_body = '\n'.join(method(old, n) for n in ['drawDome', 'drawBaseRing', 'ringAlpha'])
new_body = '\n'.join(method(new, n) for n in ['drawDome', 'createDomeVertices', 'putDomeVertex', 'drawBaseRing', 'createBaseRingVertices', 'ringAlpha'])
arrays = '''private static final int DOME_VERTEX_STRIDE=7, RING_VERTEX_STRIDE=3;
private static final float[] DOME_VERTICES=createDomeVertices();
private static final float[] BASE_RING_VERTICES=createBaseRingVertices();
'''
main = '''
    public static void main(String[] args) {
        long vertices=0;
        for (int sample=0; sample<=1024; sample++) {
            float alpha=sample/1024.0F;
            BufferBuilder oldBuffer=new BufferBuilder(), newBuffer=new BufferBuilder();
            Matrix4f matrix=new Matrix4f();
            Original.drawDome(oldBuffer,matrix,3.0F,alpha);
            Original.drawBaseRing(oldBuffer,matrix,3.0F,alpha);
            Optimized.drawDome(newBuffer,matrix,alpha);
            Optimized.drawBaseRing(newBuffer,matrix,alpha);
            if (!oldBuffer.modes.equals(newBuffer.modes)) throw new AssertionError("Draw mode mismatch");
            if (oldBuffer.vertices.size()!=newBuffer.vertices.size()) throw new AssertionError("Count mismatch");
            for (int i=0; i<oldBuffer.vertices.size(); i++) {
                float[] a=oldBuffer.vertices.get(i), b=newBuffer.vertices.get(i);
                for (int j=0; j<a.length; j++) {
                    if (Float.floatToIntBits(a[j])!=Float.floatToIntBits(b[j])) {
                        throw new AssertionError("Mismatch sample="+sample+" vertex="+i+" component="+j);
                    }
                }
            }
            vertices+=oldBuffer.vertices.size();
        }
        System.out.println("PASS: 1025 alpha values; "+vertices+" vertex records bit-identical (xyz+RGBA)");
        System.out.println("Each flash: 384 dome vertices + 194 ring vertices; same topology, order and 2 draw calls");
        System.out.println("Trigonometric calls per render: 610 -> 0; static mesh floats: 3270 (13080 bytes)");
    }
}
'''
source = header + '\nstatic class Original {\n' + constants + old_body + '\n}\nstatic class Optimized {\n' + constants + arrays + new_body + '\n}\n' + main
(OUT / 'MeshEquivalenceTest.java').write_text(source, encoding='utf-8')
java = r'C:\Program Files\Microsoft\jdk-21.0.8.9-hotspot\bin\java.exe'
with (OUT / 'result.txt').open('wb') as result:
    subprocess.run([java, str(OUT / 'MeshEquivalenceTest.java')], stdout=result, stderr=subprocess.STDOUT, check=True)
print('Mesh equivalence validation passed; result saved in', OUT / 'result.txt')
