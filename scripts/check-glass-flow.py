"""Run production geometry without requiring the Android runtime."""
from pathlib import Path
import tempfile
import subprocess

root = Path(__file__).resolve().parents[1]
src = root / 'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui'
with tempfile.TemporaryDirectory() as work:
    main = Path(work) / 'Check.java'
    main.write_text("""
package app.nebulagram.ui;
public class Check {
    static void expect(boolean b) { if (!b) throw new AssertionError(); }
    public static void main(String[] args) {
        NebulaFlow.Neck neck = new NebulaFlow.Neck();
        int masks=0;
        for(int d=1;d<=4;d++) {
            for(int[][] pair : new int[][][] {
                {{176,0},{176}}, {{400,0},{416}}, {{607,0},{416}}, {{670,0},{800}},
                {{580,1300},{800}}, {{390,-1500},{0}}, {{710,-1200},{176}}, {{10,0},{0}}}) {
                int[] input=pair[0];
                expect(NebulaFlow.snap(input[0]*d,input[1]*d,176*d,800*d,d,true)==pair[1][0]*d);
                expect(NebulaFlow.snap(input[0]*d,input[1]*d,176*d,800*d,d,false)>0);
            }
            for(int h : new int[]{76,220,560}) for(int side : new int[]{-1,1}) {
                float last=0;
                for(int i=0;i<=100;i++) {
                    float t=i*.01f, p=NebulaFlow.response(t,0), smooth=NebulaFlow.response(t,1);
                    expect(p>=0 && p<1.02f && smooth>=last && smooth<=1);
                    last=smooth;
                    float x=side*110*d, y=side*h*.5f*d;
                    if(neck.trace(x*(1-p),y*(1-p),(10+100*p)*d,(10+(h/2f-10)*p)*d,
                            (10+20*p)*d,x,y,22*d,p)) {
                        expect(neck.left<neck.right && neck.top<neck.bottom);
                        for (int j=0;j<neck.COUNT;j++) {
                            expect(Float.isFinite(neck.xs[j]) && Float.isFinite(neck.ys[j]));
                        }
                        masks++;
                    }
                }
            }
        }
        expect(masks>100);
        System.out.println("Snap, throw, motion and "+masks+" liquid silhouettes passed");
    }
}
""", encoding='utf-8')
    subprocess.run(['javac', '-encoding','UTF-8','-d',work,str(src / 'NebulaFlow.java'),str(main)],check=True)
    subprocess.run(['java','-cp',work,'app.nebulagram.ui.Check'],check=True)
