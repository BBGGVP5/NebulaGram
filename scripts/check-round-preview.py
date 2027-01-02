"""Run Android round-video preview and camera outline code against a recording canvas."""
from pathlib import Path
import subprocess
import sys
import tempfile

base = Path(sys.argv[1]) / 'TMessagesProj/src/main/java/org/telegram'
rounds = base / 'utils/roundvideo'
cell = (base / 'ui/Cells/ChatMessageCell.java').read_text(encoding='utf-8')
renderer = (rounds / 'RoundVideoRenderer.java').read_text(encoding='utf-8')
chat = (base / 'ui/ChatActivity.java').read_text(encoding='utf-8')


def method(source, signature, indent=4):
    start = source.index(signature)
    end = source.index('\n' + ' ' * indent + '}', start)
    return source[start:end + indent + 2]


assert '(!drawingMenuPreview || drawNebulaPlayingRound(canvas))' in cell
assert '(!drawingMenuPreview || imageDrawn)' in cell
progress = method(cell, 'public void drawRoundProgress(Canvas canvas)')
assert progress.index('saveProgressClip(') < progress.index('shaped.getTrack(')
assert progress.rindex('drawRoundProgressArc(') < progress.index('restoreToCount(roundClip)')
assert 'cell.drawMenuPreview(canvas);' in chat

test = '''
package org.telegram.utils.roundvideo;
import android.graphics.Path;

class RoundVideoTimeline {
    static void centredSquare(int w,int h,RoundVideoState.Layer main) { main.srcRight=main.srcBottom=1; }
}

public class RoundPreview {
    static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    static class Canvas {
        int depth; boolean circle, legacy;
        float x,y,sx,sy;
        Path excluded;
        int save() { return ++depth; }
        void restoreToCount(int save) { check(save==depth); depth--; }
        void translate(float l,float t) { x=l;y=t; }
        void scale(float w,float h) { sx=w;sy=h; }
        void clipPath(Path p) { circle=p.oval; }
        void clipPath(Path p,int op) { check(op==android.graphics.Region.Op.DIFFERENCE); legacy=true; excluded=p; }
        void clipOutPath(Path p) { excluded=p; }
    }
    static class View {
        int draws, width=480; boolean fail;
        int getWidth(){return width;} int getHeight(){return 480;}
        void draw(Canvas c) {
            check(c.depth==1 && c.x==12 && c.y==54 && c.sx==.5f && c.sy==.5f);
            draws++;
            if(fail) throw new IllegalStateException();
        }
    }
    static class Message {
        boolean shaped,spoiler,isMediaSpoilersRevealed,blur;
        boolean needDrawBluredPreview(){return blur;}
        boolean hasMediaSpoilers(){return spoiler;}
        boolean hasRoundVideoDisplay(){return shaped;}
    }
    static class Photo {
        float getImageX(){return 12;} float getImageY(){return 54;}
        float getImageWidth(){return 240;} float getImageHeight(){return 240;}
    }
    final Photo photoImage=new Photo();
    final Message currentMessageObject=new Message();
    final RoundPreview delegate=this;
    View player;
    View nebulaRoundPreviewPlayer(){return player;}
    private Path nebulaPreviewCircle;
''' + method(cell, 'private boolean drawNebulaPlayingRound(') + '''
''' + renderer[renderer.index('private final RoundVideoState state'):renderer.index('private final InsetContour shadow')] + '''
''' + '\n'.join(method(renderer, name) for name in (
    'public int saveProgressClip(', 'public void layerPath(', 'private void ensurePaths(', 'static void toPath(')) + '''
    void preview() {
        Canvas c=new Canvas();
        check(!drawNebulaPlayingRound(c));
        player=new View();
        currentMessageObject.spoiler=true;
        check(!drawNebulaPlayingRound(c));
        currentMessageObject.isMediaSpoilersRevealed=true;
        currentMessageObject.blur=true;
        check(!drawNebulaPlayingRound(c) && player.draws==0);
        currentMessageObject.blur=false;
        check(drawNebulaPlayingRound(c) && c.circle && c.depth==0 && player.draws==1);
        c=new Canvas();
        currentMessageObject.shaped=true;
        check(drawNebulaPlayingRound(c) && !c.circle && c.depth==0 && player.draws==2);
        player.width=0;
        check(!drawNebulaPlayingRound(c) && c.depth==0);
        player.width=480;
        player.fail=true;
        try { drawNebulaPlayingRound(c); throw new AssertionError(); }
        catch(IllegalStateException expected){ check(c.depth==0); }
    }
    void clip(int sdk,int window,int shape) {
        android.os.Build.VERSION.SDK_INT=sdk;
        Canvas c=new Canvas();
        state.setDefault(480,480);
        check(saveProgressClip(c,12,54,240)==-1 && c.depth==0);
        state.clearDraws();
        state.layers[1].srcBottom=state.layers[1].srcRight=1;
        RoundVideoState.Layer pip=state.layers[window], main=state.layers[1-window];
        main.size=1; main.window=0; main.cx=main.cy=.5f;
        pip.window=1; pip.size=.35f; pip.cx=.8f; pip.cy=.2f;
        for(int i=0;i<RoundVideoShapes.COUNT;i++){
            main.shape[i]=state.shape[i]=(i==shape?1:0);
            pip.shape[i]=(i==RoundVideoShapes.CIRCLE?1:0);
        }
        state.addDraw(1-window,1);
        state.addDraw(window,1);
        for(float left:new float[]{12,18,18}) {
            int save=saveProgressClip(c,left,54,240);
            check(save>0 && c.excluded==layerPaths[window] && c.legacy==(sdk<26));
            check(Math.abs(c.excluded.left-(left+150))<.1f && Math.abs(c.excluded.top-60)<.1f);
            c.restoreToCount(save);
        }
        pip.window=0;
        check(saveProgressClip(c,12,54,240)==-1 && c.depth==0);
    }
    public static void main(String[] args) {
        RoundPreview test=new RoundPreview();
        test.preview();
        for(int sdk:new int[]{24,25,26,33,37})for(int i=0;i<2;i++)
            for(int shape=0;shape<RoundVideoShapes.COUNT;shape++)test.clip(sdk,i,shape);
        System.out.println("Round preview, media privacy, fallback, dual camera swaps and progress clipping passed");
    }
}
'''

with tempfile.TemporaryDirectory() as temp:
    work = Path(temp)
    for name, source in {
        'RoundPreview': test,
        'Build': 'package android.os; public class Build { public static class VERSION { public static int SDK_INT; }}',
        'Region': 'package android.graphics; public class Region {public static class Op {public static int DIFFERENCE=1;}}',
        'Path': '''package android.graphics;
public class Path {
    public boolean oval; public float left,top;
    public enum Direction { CW }
    public void addOval(float l,float t,float r,float b,Direction d){oval=true;}
    public void rewind(){oval=false;left=top=Float.MAX_VALUE;}
    public void moveTo(float x,float y){lineTo(x,y);}
    public void lineTo(float x,float y){left=Math.min(left,x);top=Math.min(top,y);}
    public void quadTo(float a,float b,float x,float y){}
    public void close(){}
}'''
    }.items():
        (work / (name + '.java')).write_text(source, encoding='utf-8')
    subprocess.run(['javac', '-encoding', 'UTF-8', '-d', str(work), str(rounds / 'RoundVideoShapes.java'),
                    str(rounds / 'RoundVideoState.java'), *map(str, work.glob('*.java'))], check=True)
    subprocess.run(['java', '-cp', str(work), 'org.telegram.utils.roundvideo.RoundPreview'], check=True)
