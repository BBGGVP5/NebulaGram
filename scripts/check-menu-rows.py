'''Run the popup slot and highlight logic with a deterministic clock.'''
from pathlib import Path
import tempfile, subprocess

root = Path(__file__).resolve().parents[1]
ui = root / 'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui'
files = {
'android/content/Context.java': 'package android.content; public class Context {}',
'android/os/SystemClock.java': 'package android.os; public class SystemClock {public static long now; public static long uptimeMillis(){return now;}}',
'android/graphics/Color.java': '''package android.graphics;
public class Color {public static int red(int c){return 0;} public static int green(int c){return 0;} public static int blue(int c){return 0;}}''',
'android/graphics/Paint.java': '''package android.graphics;
public class Paint {public static final int ANTI_ALIAS_FLAG=1;public int alpha;public Paint(int f){}public void setAlpha(int a){alpha=a;}public void setColor(int c){}}''',
'android/graphics/Canvas.java': '''package android.graphics;
public class Canvas {public float y;public int alpha;
 public void drawRoundRect(float l,float t,float r,float b,float x,float yy,Paint p){
  if(l!=10||r!=250||Math.abs(b-t-44)>.01||x!=20||yy!=20)throw new AssertionError("selection bounds");
  y=t;alpha=p.alpha;
 }
}''',
'android/animation/AnimatorSet.java': '''package android.animation;
public class AnimatorSet {public ValueAnimator frame;public void playTogether(ValueAnimator f){frame=f;}}''',
'android/animation/ValueAnimator.java': '''package android.animation;
public class ValueAnimator {
 public interface Listener{void onUpdate(ValueAnimator a);}Listener l;float t;
 public static ValueAnimator ofFloat(float a,float b){return new ValueAnimator();}
 public void setDuration(long duration){}public void setInterpolator(Object i){}
 public void addUpdateListener(Listener l){this.l=l;}public Object getAnimatedValue(){return t;}
 public void advance(float value){t=value;l.onUpdate(this);}
}''',
'android/view/animation/LinearInterpolator.java': 'package android.view.animation; public class LinearInterpolator {}',
'android/view/View.java': '''package android.view;
public class View {
 public static final int VISIBLE=0,GONE=8;public int y,pt,pb;public boolean down,disabled;
 public Object getBackground(){return null;}public int getVisibility(){return VISIBLE;}
 public float scale=1,opacity=1,px,py;
 public float getScaleX(){return scale;}public void setScaleX(float x){scale=x;}public void setScaleY(float y){}
 public float getAlpha(){return opacity;}public void setAlpha(float a){opacity=a;}
 public void setPivotX(float x){px=x;}public void setPivotY(float y){py=y;}
 public boolean isAttachedToWindow(){return true;}public void getLocationOnScreen(int[] xy){xy[0]=0;xy[1]=0;}
 public int getHeight(){return 44+pt+pb;}public int getWidth(){return 260;}
 public float getY(){return y;}public int getPaddingTop(){return pt;}public int getPaddingBottom(){return pb;}
 public int getPaddingLeft(){return 0;}public int getPaddingRight(){return 0;}
 public void setPadding(int l,int t,int r,int b){pt=t;pb=b;}
 public boolean isEnabled(){return !disabled;}public boolean isPressed(){return down;}
 public boolean isFocused(){return false;}public boolean isHovered(){return false;}public boolean isInTouchMode(){return true;}
}''',
'android/widget/LinearLayout.java': '''package android.widget;
import android.view.View;
public class LinearLayout extends View {
 public View[] rows;public int ticks;
 public LinearLayout(android.content.Context c){}
 public int getChildCount(){return rows.length;}public View getChildAt(int i){return rows[i];}
 public void postInvalidateOnAnimation(){ticks++;}
 protected void dispatchDraw(android.graphics.Canvas c){}protected void onMeasure(int w,int h){}protected void onDetachedFromWindow(){}
}''',
'org/telegram/messenger/AndroidUtilities.java': '''package org.telegram.messenger;
public class AndroidUtilities {public static int dp(int d){return d;} public static float dpf2(float d){return d;}}''',
'org/telegram/ui/ActionBar/ActionBarMenuSubItem.java': '''package org.telegram.ui.ActionBar;
public class ActionBarMenuSubItem extends android.view.View {}''',
'NebulaMenuStyle.java': '''package app.nebulagram.ui;
public class NebulaMenuStyle {static boolean motion=true,enabled=true;
 static boolean animated(){return motion;} static boolean enabled(){return enabled;} static int drawnTint(android.view.View v,Object o){return 0;}}''',
'RowCheck.java': '''package app.nebulagram.ui;
import android.graphics.Canvas;
import android.os.SystemClock;
import org.telegram.ui.ActionBar.ActionBarMenuSubItem;
public class RowCheck extends NebulaMenuRows {
 final Canvas c=new Canvas();
 RowCheck(){super(null);rows=new ActionBarMenuSubItem[5];for(int i=0;i<5;i++){rows[i]=new ActionBarMenuSubItem();rows[i].y=10+44*i;}}
 void tick(int time,int selected){
  for(int i=0;i<5;i++)rows[i].down=i==selected;
  c.alpha=0; SystemClock.now=time;dispatchDraw(c);
 }
 static void check(boolean b){if(!b)throw new AssertionError("row selection");}
 public static void main(String[] args) {
  NebulaMenuGroup group=new NebulaMenuGroup(null);
  for(int i=0;i<=100;i++){
   group.anchor(group,300,-30);group.transition(true).frame.advance(i/100f);
   float scale=group.getScaleX(),alpha=group.getAlpha();
   check(group.px==260&&group.py==0&&scale>=.67&&scale<1.04);
   android.animation.ValueAnimator close=group.transition(false).frame;
   close.advance(0);check(group.getScaleX()==scale&&group.getAlpha()==alpha);
   close.advance(1);check(group.getAlpha()==0);
  }
  RowCheck menu=new RowCheck();
  menu.onMeasure(0,0);check(menu.pt==10&&menu.pb==10);
  menu.rows[0].pt=5;menu.rows[0].y=5;menu.onMeasure(0,0);check(menu.pt==5);
  menu.tick(0,0);menu.tick(200,0);check(menu.c.y==10&&menu.c.alpha==26);
  menu.tick(220,4);menu.tick(260,4);float before=menu.c.y;check(before>10&&before<186);
  menu.tick(260,1);check(menu.c.y==before);
  menu.tick(420,1);check(menu.c.y==54);
  menu.rows[1].disabled=true;menu.tick(430,1);menu.tick(600,1);check(menu.c.alpha==0);
  int pending=menu.ticks;
  for(int t=601;t<10601;t++)menu.tick(t,-1);
  check(menu.ticks==pending);
  NebulaMenuStyle.motion=false;menu.tick(10602,4);check(menu.c.y==186&&menu.c.alpha==26&&menu.ticks==pending);
  menu.onDetachedFromWindow();menu.tick(10603,-1);check(menu.c.alpha==0);
  NebulaMenuStyle.enabled=false;menu.tick(10604,0);check(menu.c.alpha==0);
  System.out.println("101 interrupted menu transitions, selection, retargeting, insets, disabled rows, detach and 10,000 idle frames passed");
 }
}'''
}
with tempfile.TemporaryDirectory(prefix='nebula-menu-row-') as tmp:
    path = Path(tmp)
    for name, source in files.items():
        dest = path / name
        dest.parent.mkdir(parents=True, exist_ok=True)
        dest.write_text(source, encoding='utf-8')
    subprocess.run(['javac', '-encoding', 'UTF-8', '-d', tmp, *map(str, path.rglob('*.java')), str(ui/'NebulaMenuGroup.java'), str(ui/'NebulaMenuRows.java')], check=True)
    subprocess.run(['java', '-cp', tmp, 'app.nebulagram.ui.RowCheck'], check=True)
