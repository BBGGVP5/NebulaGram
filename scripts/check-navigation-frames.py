"""Execute programmatic push and pop drawing separately from predictive back."""
from pathlib import Path
import subprocess
import sys
import tempfile

ui = Path(sys.argv[1]) / 'TMessagesProj/src/main/java/org/telegram/ui'
layout = (ui / 'ActionBar/ActionBarLayout.java').read_text(encoding='utf-8')
begin = layout.index('if (nebulaNavigation != null && (child == containerView')
end = layout.index('if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !isSheet', begin)
assert 'nebulaOpening = open;' in layout
assert 'setInnerTranslationX(open ?' not in layout
code = """
class Base {
    static class View { float x; float getX() { return x; } }
    static class Canvas {
        int clears, draws, dims, restores;
        float dimEdge;
        void drawColor(int color) { assert color >>> 24 == 255; clears++; }
        void drawRect(float l, float t, float r, float b, Paint p) {
            assert l == 8 && t == 0 && b == 2400 && p.alpha >= 0 && p.alpha <= 72;
            dims++; dimEdge = r;
        }
        void restoreToCount(int count) { assert count == 1; restores++; }
    }
    static class Theme { static int key_windowBackgroundWhite; static int getColor(int key){ return 0xfe101010; } }
    static class Color { static int argb(int a,int r,int g,int b) { return a; } }
    static class Paint { int alpha; void setColor(int c) { alpha = c; } }
    static class MathUtils { static float clamp(float x,float l,float h){return Math.max(l, Math.min(h, x));} }
    boolean drawChild(Canvas c, View v, long time) { c.draws++; return true; }
}
class Navigation extends Base {
    View containerView = new View(), containerViewBack = new View();
    Paint scrimPaint = new Paint();
    Object nebulaNavigation = new Object();
    boolean nebulaOpening, isSheet, isLayersLayout;
    int getPaddingLeft() {return 8;}
    int getHeight() {return 2400;}
    boolean drawChild(Canvas canvas, View child, long drawingTime) {
        int width=1080, restoreCount2=1;
        """ + layout[begin:end] + """
        return false;
    }
    void run(boolean open) {
        nebulaOpening = open;
        View active = open ? containerView : containerViewBack;
        View behind = open ? containerViewBack : containerView;
        for (int i=0; i<=180; i++) {
            Canvas c = new Canvas();
            int edge = open ? 1080-i*6 : i*6;
            active.x = 8+edge;
            behind.x = 8-(1080-edge)*.28f;
            assert drawChild(c,behind,i) && c.draws==1 && c.clears==1;
            assert c.dims==(edge==0?0:1) && (edge==0 || c.dimEdge==active.x);
            assert drawChild(c,active,i) && c.draws==2 && c.clears==1 && c.restores==2;
            assert c.dims==(edge==0?0:1);
        }
    }
    public static void main(String[] args) {
        Navigation n = new Navigation();
        n.run(true); n.run(false);
        assert !n.drawChild(new Canvas(), new View(), 0);
        n.nebulaNavigation=null;
        assert !n.drawChild(new Canvas(),n.containerViewBack,0);
    }
}
"""
with tempfile.TemporaryDirectory() as tmp:
    Path(tmp, "Navigation.java").write_text(code, encoding="utf-8")
    subprocess.run(["javac", "-encoding", "UTF-8", "Navigation.java"], cwd=tmp, check=True)
    subprocess.run(["java", "-ea", "Navigation"], cwd=tmp, check=True)
print("362 push/pop frames, underlay, scrim, inactive and unrelated children passed")
