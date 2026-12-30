"""Execute the shader's scalar displacement envelope; GPU rendering still needs a device."""
from pathlib import Path
import re
import subprocess
import sys
import tempfile

tree = Path(sys.argv[1])
shader = (tree/'TMessagesProj/src/main/res/raw/liquid_glass_shader.agsl').read_text(encoding='utf-8')
start = shader.index('float nebulaLensOffset(')
end = shader.index('\n}', start) + 2
helper = re.sub(r'(\d+\.\d+)', r'\1f', shader[start:end])
arrow = (tree/'TMessagesProj/src/main/res/raw/liquid_glass_arrow_shader.agsl').read_text(encoding='utf-8')
for program in [shader, arrow]:
    assert shader[start:end] in program
    assert 'uv -= n * nebulaLensOffset(edge, band, refract_intensity, refract_index);' in program
    assert program.count('img.eval(') == 1
    assert 'if (sd > -band)' in program and 'nebulaLighting * adaptive' in program
    assert 'outColor.rgb' in program and 'float4(sampleColor)' in program
# Compile the cross-fade from the arrow shader and sample the two sides of its ridge.
tip = arrow.split('float tipWeight = ', 1)[1].split(';', 1)[0].replace('dot(q, axis)', 'depth')
assert 'n = mix(n, axis, tipWeight);' in arrow
source = '''class GlassEdgeCheck {
 static float clamp(float x,float lo,float hi){return Math.max(lo,Math.min(hi,x));}
 static float max(float a,float b){return Math.max(a,b);}
 static float smoothstep(float a,float b,float x){float t=clamp((x-a)/(b-a),0,1);return t*t*(3-2*t);}
 static HELPER
 static float axial(float span,float sideways,float band,float depth){return TIP;}
 static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
 public static void main(String[] args){
  int cases=0;
  for(float band:new float[]{1,5,11,22,33}){
   check(axial(band,0,band,band)==1,"split arrow tip");
   check(axial(band,band,band,band)==0,"changed shoulder");
   check(axial(band,0,band,-band)==0,"changed body");
   check(1-axial(band,band*.001f,band,0)<.00001f,"seam on arrow axis");
  }
  for(float band:new float[]{1,5,11,22,33})for(int setting=0;setting<=150;setting++)for(float index:new float[]{1,1.2f,1.5f,2}){
   float power=setting*.005f,previous=0;
   check(nebulaLensOffset(0,band,power,index)==0,"outer boundary");
   check(nebulaLensOffset(1,band,power,index)==0,"inner boundary");
   for(int step=0;step<=1000;step++){
    float value=nebulaLensOffset(step*.001f,band,power,index);
    check(Float.isFinite(value)&&value>=0&&value<=band*.46f+.0001f,"unbounded displacement");
    check(Math.abs(value-previous)<band*.004f,"edge jump");
    check(value-previous > -band*.001f,"inverted background");
    if(setting==0||index==1)check(value==0,"zero still distorts");
    if(setting==68&&index==1.5f&&step==180)check(value>band*.34f,"flat lens at default setting");
    previous=value;cases++;
   }
  }
  System.out.println(cases+" glass edge samples: finite, bounded, smooth boundaries and zero bypass passed (scalar math, not GPU rendering)");
 }
}'''.replace('HELPER', helper).replace('TIP', re.sub(r'(\d+\.\d+)', r'\1f', tip))
with tempfile.TemporaryDirectory(prefix='nebula-glass-edge-') as temp:
    p = Path(temp)
    (p/'GlassEdgeCheck.java').write_text(source, encoding='utf-8')
    subprocess.run(['javac', '-d', str(p), str(p/'GlassEdgeCheck.java')], check=True)
    subprocess.run(['java', '-cp', str(p), 'GlassEdgeCheck'], check=True)
