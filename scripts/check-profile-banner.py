"""Execute production profile rendering state and typecheck it against the real SDK."""
from pathlib import Path
import os
import re
import subprocess
import sys
import tempfile
from check_profile_banner_order import check as check_native_order, check_animation

root = Path(__file__).resolve().parents[1]
ui = root / 'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui'
tree = Path(sys.argv[1]) if len(sys.argv) > 1 else root / 'vendor/telegram-android'

native = (tree / 'TMessagesProj/src/main/java/org/telegram/ui/ProfileActivity.java').read_text(encoding='utf-8')
profile_ui = tree / 'TMessagesProj/src/main/java/org/telegram/ui'
bio = (profile_ui / 'Cells/AboutLinkCell.java').read_text(encoding='utf-8')
assert 'nebulaMoreFade.draw(canvas, nebulaFadeRect, GradientClip.RIGHT, viewAlpha)' in bio
assert 'showMoreBackgroundDrawable.setAlpha(nebulaSectionSurface ? 0' in bio
assert 'nebulaSurfaceColor' not in bio and 'if (!nebulaSectionSurface && viewAlpha > 0)' in bio
gifts = (profile_ui / 'Gifts/ProfileGiftsContainer.java').read_text(encoding='utf-8')
for binding in ('setProfileGlass(giftGlass)', 'setProfileGlass(null)', 'new ButtonWithCounterView(context, !nebulaGiftGlass,'):
    assert binding in gifts, binding
card = (profile_ui / 'Gifts/GiftSheet.java').read_text(encoding='utf-8')
assert 'profileGlass != null && backdrop == null && strokeColors == null' in card
assert '1f - liftedOnGlassProgress' in card
assert 'tabsFactory.setLiquidGlassEffectAllowed(true)' in (profile_ui / 'Components/ProfileButtonsGlass.java').read_text(encoding='utf-8')
check_native_order(native)
check_animation(native)
start = native.index('        avatarContainer2 = new FrameLayout(context) {')
end = native.index('        fallbackImage =', start)
header = native[start:end]
assert 'nebulaForegroundDrawn = false;' in header
assert 'extraHeight + searchTransitionOffset) * (1f - mediaHeaderAnimationProgress)' in header
assert 'avatarsViewPager.getCurrentItemView()' in header and 'nebulaHero.clear(actionsView)' in header
assert native.index('avatarContainer2.addView(overlaysView)') < native.index('avatarContainer2.addView(actionsView,')
assert native.index('avatarContainer2.addView(overlaysView)') < native.index('avatarContainer2.addView(musicView,')
actions = (tree / 'TMessagesProj/src/main/java/org/telegram/ui/Components/ProfileActionsView.java').read_text(encoding='utf-8')
assert 'if (glassFactory != null && !hasCustomActionSurface(canvas))' in actions
assert 'drawActionEmoji' not in actions, 'profile actions must retain native icon rendering'
assert actions.index('if (hasCustomActionSurface(canvas)) {') < actions.index('int newAlpha = (int) (action.getAlpha() * alphaFraction1 * wasAlpha)')
assert 'final int drawableSize = actionIconSize();' in actions
assert 'top = dpf2(round ? 7 : 13);' in actions and 'ypadding = dpf2(round ? 4 : 7);' in actions
assert actions.count('measureActions(round);') == 2 and actions.count('float left = actionRow.left(column++);') == 2
assert actions.count('reserveActionDiameter(Math.min(width - 2 * dp(1), targetHeight - caption))') == 2
assert 'org.telegram.messenger.LocaleController.isRTL' in actions
assert 'a.rect.contains(x, y)' in actions and 'info.setBoundsInParent(parentBounds)' in actions
assert 'out.add(getOrCreate(KEY_SEARCH_CHAT))' in actions and 'out.add(getOrCreate(KEY_MORE))' in actions
assert 'allAvailableActions.contains(KEY_MORE)' in actions and 'KEY_EDIT_USERNAME' in actions and 'itemOptions.translate(x - dp(8)' in native
assert 'captionWidth = -1;' in actions.split('public void setText(CharSequence cs)', 1)[1]
measurement = actions.split('    private float measureCaption(', 1)[1].split('\n    }',1)[0]
assert 'targetHeight + top + ypadding' in actions
# Both the main layout and the animated call use the same round-only 2dp shift.
# Their complete original touch/accessibility rectangles keep their width and height.
lowered = 'final float rowTop = top + (round ? dpf2(2) : 0f);'
assert actions.count(lowered) == 2
for rect, height in (('action', 'height'), ('callAction', 'targetHeight')):
    marker = rf'{re.escape(lowered)}\s*{rect}\.rect\.set\(left, rowTop, left \+ width, rowTop \+ {height}\);'
    assert len(re.findall(marker, actions)) == 1, (rect, 'the visual shift must not resize the native target')
assert 'avatarImage.getImageReceiver().setFileLoadingPriority(FileLoader.PRIORITY_NORMAL_UP)' in native
rest = native.split('final int previousHeader = getHeaderExtraHeight();', 1)[1].split('diffCallback.fillPositions(diffCallback.newPositionToItem)', 1)[0]
assert 'savedScrollPosition == 0' in rest and 'RecyclerView.SCROLL_STATE_IDLE' in rest
assert 'Math.abs(savedScrollOffset - previousHeader) <= dp(2)' in rest
assert 'savedScrollOffset = currentHeader;' in rest

# These Telegram signatures are used both for execution with instrumented Android
# primitives and a second compilation against android.jar (no Android stubs).
contracts = {
 'org/telegram/messenger/AndroidUtilities.java': 'package org.telegram.messenger;public class AndroidUtilities {public static int statusBarHeight=24;public static float density=1f;public static int dp(float x){return (int)Math.ceil(x*density);}public static float dpf2(float x){return x*density;}}',
 'org/telegram/ui/ActionBar/Theme.java': """package org.telegram.ui.ActionBar;public class Theme {
 public interface ResourcesProvider {} public static int page=0xff112233;
 public static int key_windowBackgroundWhiteBlueText=1,key_windowBackgroundWhite=2,key_windowBackgroundWhiteBlackText=3,key_windowBackgroundGray=4;
 public static int getColor(int k){return getColor(k,null);}public static int getColor(int k,ResourcesProvider p){return k==4?page:k==3?0xffffffff:0xff223344;}
 public static int multAlpha(int c,float a){return (c&0xffffff)|(Math.round((c>>>24)*a)<<24);}}""",
 'org/telegram/ui/ActionBar/SimpleTextView.java': """package org.telegram.ui.ActionBar;public class SimpleTextView extends android.view.View {
 private final android.graphics.Paint paint=new android.graphics.Paint();public SimpleTextView(android.content.Context c){super(c);}
 public android.graphics.Paint getTextPaint(){return paint;}}""",
 'org/telegram/ui/Components/BackupImageView.java': """package org.telegram.ui.Components;public class BackupImageView extends android.view.View {
 public final org.telegram.messenger.ImageReceiver receiver=new org.telegram.messenger.ImageReceiver();
 public BackupImageView(android.content.Context c){super(c);}public org.telegram.messenger.ImageReceiver getImageReceiver(){return receiver;}}""",
 'org/telegram/ui/Components/AnimatedFileDrawable.java':"""package org.telegram.ui.Components; public class AnimatedFileDrawable {
 public android.graphics.Bitmap pending; public boolean running=true; public int ticks;
 public boolean isRunning(){return running;} public void updateCurrentFrame(long now,boolean bg){ticks++;if(pending!=null){frame=pending;pending=null;}}
 public android.graphics.Bitmap frame;public int angle;public int getOrientation(){return angle;}public android.graphics.Bitmap getAnimatedBitmap(){return frame;}}""",
 'org/telegram/messenger/ImageReceiver.java': """package org.telegram.messenger;public class ImageReceiver {
 public boolean visible=true;public boolean getVisible(){return visible;}
 public org.telegram.ui.Components.AnimatedFileDrawable animation;public org.telegram.ui.Components.AnimatedFileDrawable getAnimation(){return animation;}
 public float x=11,y=12,w=90,h=100,alpha=.7f,lastDrawAlpha;public final int[] radii={9,8,7,6};public boolean loaded=true,throwDraw;public int draws,failAtDraw=-1;
 public float getImageX(){return x;}public float getImageY(){return y;}public float getImageWidth(){return w;}public float getImageHeight(){return h;}
 public float getAlpha(){return alpha;}public int[] getRoundRadius(){return radii;}public boolean hasImageLoaded(){return loaded;}
 public void setAlpha(float a){alpha=a;}public void setRoundRadius(int[] r){System.arraycopy(r,0,radii,0,4);}
 public final android.graphics.RectF region=new android.graphics.RectF();public android.graphics.RectF getDrawRegion(){return region;}
 public void setImageCoords(float xx,float yy,float ww,float hh){x=xx;y=yy;w=ww;h=hh;}
 public void setImageCoords(android.graphics.RectF r){setImageCoords(r.left,r.top,r.width(),r.height());}
 public boolean drawNebulaImage(android.graphics.Canvas c){draws++;lastDrawAlpha=alpha;if(throwDraw||draws==failAtDraw)throw new IllegalStateException("test draw failure");return loaded;}}""",
 'org/telegram/ui/Components/ProfileActionsView.java': """package org.telegram.ui.Components;public class ProfileActionsView extends android.view.View {
  public static final int MODE_MY_PROFILE=6, MODE_BOT=2;public int mode=1;
 public int color;public boolean byId;public ProfileActionsView(android.content.Context c,int h){super(c);}
 public void setActionsColor(int c,boolean b){color=c;byId=b;}public float getRoundRadius(){return 16;}
 protected int actionTextColor(int color){return color;}protected int actionIconColor(int color,int key){return color;}protected void onAttachedToWindow(){}protected boolean hasCustomActionSurface(android.graphics.Canvas c){return false;}
 protected void drawActionSurface(android.graphics.Canvas c,android.graphics.RectF r,int key,float radius,float alpha){}
 protected float nebulaActionPressure; protected void drawActionIconBackground(android.graphics.Canvas c,android.graphics.Rect b,int key,int lines,float alpha){}
 protected float actionTextY(float y,int lines){return y;}protected float actionIconTop(float top,android.graphics.RectF r){return top;}
 protected void reserveActionDiameter(float room){} protected int actionIconSize(){return 24;}
 protected CharSequence actionLabel(CharSequence t){return t;}protected boolean actionLabelRegular(){return false;}}""",
 'app/nebulagram/ui/NebulaAppearance.java': """package app.nebulagram.ui;public class NebulaAppearance {
 public static boolean style=true,banner=true;public static boolean profileStyle(){return style;}public static boolean profilePhotoBanner(){return banner;}
 public static boolean glassHighlights(){return true;}}""",
 'app/nebulagram/ui/NebulaTheme.java': """package app.nebulagram.ui;public class NebulaTheme {
 public static NebulaTheme of(android.content.Context c){return new NebulaTheme();}public boolean isDynamic(){return false;}public int surfaceContainer(){return 0xff112233;}}""",
 'app/nebulagram/ui/NebulaMenuStyle.java': 'package app.nebulagram.ui;public class NebulaMenuStyle {public static boolean enabled(){return true;}}',
 'app/nebulagram/ui/NebulaMessagePreferences.java': 'package app.nebulagram.ui;public class NebulaMessagePreferences {public static boolean ios=false,wide=false;public static boolean enabled(String key,boolean fallback){return "profile_ios".equals(key)?ios:"profile_wide_actions".equals(key)?wide:fallback;}}',
 'org/telegram/messenger/LocaleController.java': """package org.telegram.messenger;public class LocaleController {
 public static LocaleController getInstance(){return new LocaleController();}
 public java.util.Locale getCurrentLocale(){return java.util.Locale.ROOT;}}""",
 'org/telegram/utils/glass/source/GlassSource.java': 'package org.telegram.utils.glass.source;public interface GlassSource {}',
 'app/nebulagram/ui/NebulaProfileControl.java':'package app.nebulagram.ui;interface NebulaProfileControl {static boolean enabled(){return NebulaProfileArt.iosProfile();}}',
 'app/nebulagram/ui/NebulaProfileGlass.java': """package app.nebulagram.ui;class NebulaProfileGlass {
 static boolean enabled=true;static int captures,ends,draws;static CanvasSize last;static android.graphics.Canvas lastCanvas;
 static class CanvasSize {int w,h;CanvasSize(int w,int h){this.w=w;this.h=h;}}
 final org.telegram.utils.glass.source.GlassSource source=new org.telegram.utils.glass.source.GlassSource(){};
 org.telegram.utils.glass.source.GlassSource headerSource(){return NebulaProfileArt.iosProfile()?source:null;}
 static boolean supported(){return enabled;}NebulaProfileGlass(org.telegram.ui.ActionBar.Theme.ResourcesProvider p){}
 android.graphics.Canvas begin(int w,int h){captures++;last=new CanvasSize(w,h);return lastCanvas=new android.graphics.Canvas();}
 void end(){ends++;}void draw(android.graphics.Canvas c,android.graphics.RectF r,int key,float radius,float alpha,float x,float y){draws++;}}""",
 'androidx/core/graphics/ColorUtils.java': """package androidx.core.graphics;public class ColorUtils {
 public static int blendARGB(int a,int b,float f){return a;}public static double calculateContrast(int a,int b){return 5;}
 public static double calculateLuminance(int a){return .6;}public static int setAlphaComponent(int c,int a){return (c&0xffffff)|(a<<24);}}""",
}
android = {
 'android/content/Context.java':'package android.content;public class Context {}',
 'android/view/View.java':"""package android.view;public class View {
 public static int VISIBLE=0;public float x,y;public int height=30,visibility=VISIBLE;
 public View(android.content.Context c){}public android.content.Context getContext(){return null;}
 public float getX(){return x;}public float getY(){return y;}public int getHeight(){return height;}public int getVisibility(){return visibility;}
 protected void onDetachedFromWindow(){}}""",
 'android/view/ViewGroup.java':"""package android.view;public class ViewGroup extends View {
 public java.util.List<View> children=new java.util.ArrayList<>();public ViewGroup(android.content.Context c){super(c);}
 public int getChildCount(){return children.size();}public View getChildAt(int i){return children.get(i);}}""",
 'android/graphics/Shader.java':'package android.graphics;public class Shader {public enum TileMode {CLAMP}public void setLocalMatrix(Matrix m){}}',
 'android/graphics/LinearGradient.java':"""package android.graphics;public class LinearGradient extends Shader {
 public static int created;public final int[] colors;public final float y1;
 public LinearGradient(float x0,float y0,float x1,float y1,int start,int end,TileMode mode){this(x0,y0,x1,y1,new int[]{start,end},null,mode);}
 public LinearGradient(float x0,float y0,float x1,float y1,int[] colors,float[] locations,TileMode mode){created++;this.colors=colors;this.y1=y1;}}""",
 'android/graphics/Matrix.java':'package android.graphics;public class Matrix {public void setScale(float x,float y){}public void postTranslate(float x,float y){}}',
 'android/graphics/Color.java':'package android.graphics;public class Color {public static int BLACK=0xff000000,WHITE=0xffffffff;public static int alpha(int c){return c>>>24;}}',
 'android/graphics/RectF.java':"""package android.graphics;public class RectF {
 public float left,top,right,bottom;public void set(float l,float t,float r,float b){left=l;top=t;right=r;bottom=b;}
 public void set(Rect r){set(r.left,r.top,r.right,r.bottom);}public void set(RectF r){set(r.left,r.top,r.right,r.bottom);}
 public float width(){return right-left;}public float height(){return bottom-top;}}""",
 'android/graphics/Rect.java':'package android.graphics;public class Rect {public int left,top,right,bottom;public int width(){return right-left;}public int height(){return bottom-top;}}',
 'android/graphics/Path.java':"""package android.graphics;public class Path {
 public enum Direction {CW}public void rewind(){}public void addRect(RectF r,Direction d){}public void addRoundRect(RectF r,float[] radii,Direction d){}}""",
 'android/graphics/Paint.java':"""package android.graphics;public class Paint {
 public static int ANTI_ALIAS_FLAG=1;public enum Style {FILL,STROKE}public Shader shader;public int alpha=255,color;
 public Paint(){}public Paint(int f){}public void setStyle(Style s){}public void setColor(int c){color=c;}public int getColor(){return color;}
 float width;public float getStrokeWidth(){return width;}public void setStrokeWidth(float w){width=w;}public Shader getShader(){return shader;}public void setShader(Shader s){shader=s;}public void setAlpha(int a){alpha=a;}}""",
 'android/graphics/Canvas.java':"""package android.graphics;public class Canvas {
 public boolean hardware=true;public int saves,layers,layerAlpha;public float x,y,r;public java.util.List<Op> ops=new java.util.ArrayList<>();
 public static class Op {public float bottom;public int alpha;public Shader shader;Op(float b,Paint p){bottom=b;alpha=p.alpha;shader=p.shader;}}
 public boolean isHardwareAccelerated(){return hardware;}public int save(){return ++saves;}public void restoreToCount(int n){saves=n-1;}
 public int saveLayerAlpha(RectF bounds,int alpha){layers++;layerAlpha=alpha;return save();}
 public void drawRoundRect(float l,float t,float r,float b,float x,float y,Paint p){ops.add(new Op(b,p));}
 public void clipPath(Path p){}public void drawRect(RectF r,Paint p){ops.add(new Op(r.bottom,p));}
 public void drawRect(float l,float t,float r,float b,Paint p){ops.add(new Op(b,p));}
 public void drawPath(Path x,Paint p){ops.add(new Op(0,p));}public void drawCircle(float x,float y,float r,Paint p){if(ops.isEmpty()){this.x=x;this.y=y;this.r=r;}ops.add(new Op(y+r,p));}public void drawRoundRect(RectF r,float x,float y,Paint p){ops.add(new Op(r.bottom,p));}}""",
 'android/graphics/ColorFilter.java':'package android.graphics;public class ColorFilter {}',
 'android/graphics/PixelFormat.java':'package android.graphics;public class PixelFormat {public static int TRANSLUCENT=-3;}',
 'android/graphics/drawable/Drawable.java':"""package android.graphics.drawable;public abstract class Drawable {
 public android.graphics.Rect getBounds(){return new android.graphics.Rect();}public void invalidateSelf(){}
 public abstract void draw(android.graphics.Canvas c);public abstract void setAlpha(int a);public abstract void setColorFilter(android.graphics.ColorFilter f);public abstract int getOpacity();}""",
}
android['android/graphics/Bitmap.java']='package android.graphics;public class Bitmap {public int getWidth(){return 640;}public int getHeight(){return 360;}public boolean isRecycled(){return false;}}'
for name,methods in {
 'Bitmap':'''public int pixel;public enum Config{ARGB_8888}public static Bitmap createBitmap(int w,int h,Config c){return new Bitmap();}
 public boolean hasAlpha(){return true;}public void eraseColor(int c){pixel=c;}''',
 'Rect':'public void set(int l,int t,int r,int b){left=l;top=t;right=r;bottom=b;}',
 'Paint':'public static final int FILTER_BITMAP_FLAG=2;',
 'RectF':'public float centerX(){return (left+right)/2;}public float centerY(){return (top+bottom)/2;}',
 'Canvas':'''public Bitmap frame; public float angle,w,h;public void clipRect(RectF r){}public void translate(float x,float y){}public void rotate(float a){angle=a;}
 private Bitmap target;public void setBitmap(Bitmap b){target=b;}public void drawBitmap(Bitmap b,Rect src,Rect dst,Paint paint){target.pixel=b.pixel;}
 public void drawBitmap(Bitmap b,Rect src,RectF dst,Paint paint){frame=b;w=dst.width();h=dst.height();}'''
}.items():
 key='android/graphics/'+name+'.java'
 android[key]=android[key].replace('{','{'+methods,1)
# Execute the real row math without the unrelated call-button visibility code.
row_positions = (native[native.index('private int getActionsExtraHeight()'):native.index('private int getHeaderExtraHeight()')]
                 + native[native.index('private int nebulaPillsAboveActions()'):native.index('if (callToActionItem != null', native.index('private void updateActionsPosition()'))] + '}'
                 + native[native.index('private void updateMusicPosition()'):native.index('private MessagesController.PeerColor peerColor;', native.index('private void updateMusicPosition()'))])
check = r"""package app.nebulagram.ui;
import android.graphics.*;import android.view.*;import org.telegram.ui.Components.*;import org.telegram.ui.ActionBar.*;
import org.telegram.messenger.ImageReceiver;
import org.telegram.messenger.AndroidUtilities;
class ProfileCheck {
 static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
 static void restored(ImageReceiver r){check(r.x==11&&r.y==12&&r.w==90&&r.h==100&&r.alpha==.7f,"receiver state leaked from banner drawing");
  check(java.util.Arrays.equals(r.radii,new int[]{9,8,7,6}),"avatar radius/base shape changed");}
 static class Caption {
  int lines,width,layouts;float height;
  void setMaxWidth(int width){this.width=width;layouts++;}
  int getLineCount(){return lines;}float getHeight(){return height;}
 }
 static class Action {
  Caption text = new Caption(); int captionWidth=-1; float textScale;
 }
 static int targetHeight;
 static int dp(float v){return AndroidUtilities.dp(v);}
 static float measureCaption(""" + measurement + r"""
 }
 static class Rows {
  static class ActionBar {
   static int getCurrentActionBarHeight(){return dp(56);}
   boolean getOccupyStatusBar(){return true;}
  }
  static class Row {
   boolean isOpeningLayout; float clipHeight,y,h;
   int getHeight(){return dp(120);} float getY(){return 0;} float getScaleY(){return 1;}
   void setAlpha(float a){} int getMeasuredWidth(){return dp(390);}
   void updatePosition(float pos,float height){y=pos;h=height;}
  }
  final ActionBar actionBar=new ActionBar();
  final Row actionsView=new Row(), musicView=new Row(), listView=new Row(), avatarContainer=new Row();
  final Object onlineTextView=new Object(), imageUpdater=null;
  boolean hasMusic,hasBalance,isInLandscapeMode,openAnimationInProgress,myProfile;
  int playProfileAnimation=2,userId=1;
  float extraHeight,avatarAnimationProgress=1f;
  """ + row_positions + r"""
  void run() {
   for(int flags=0; flags<32; flags++){
    myProfile=(flags&1)!=0;hasBalance=(flags&2)!=0;hasMusic=(flags&4)!=0;
    openAnimationInProgress=(flags&8)!=0;isInLandscapeMode=(flags&16)!=0;
    int group=getActionsExtraHeight(), row=getActionsExtraHeight(false);
    for(int i=0;i<=group+dp(20);i++){
     extraHeight=i;
     updateActionsPosition();
     updateMusicPosition();
     boolean upper=!isInLandscapeMode&&(hasMusic||hasBalance);
     float bottom=openAnimationInProgress?listView.getMeasuredWidth()+group:dp(56)+AndroidUtilities.statusBarHeight+i;
     if(upper){
      check(actionsView.y+actionsView.h==bottom,"actions drift from bottom");
      check(musicView.y+NebulaProfileArt.pillsHeight()<=actionsView.y,"pills overlap actions");
      if(!openAnimationInProgress && i<=row)check(musicView.h==0,"pills visible after collapse");
     }else{
      check(actionsView.y+actionsView.h==bottom-(group-row),"legacy actions shifted");
     }
    }
   }
  }
 }
 static void roundButtons(){
  NebulaMessagePreferences.ios=true;
  int tested=0;
  for(float d:new float[]{1f,1.25f,1.5f,1.75f,2f,2.625f,3.5f}){
   AndroidUtilities.density=d;
   new Rows().run();
   int height=NebulaProfileArt.actionsHeight();
   check(height==AndroidUtilities.dp(98),"changed header height");
   NebulaProfileArt.Actions row=new NebulaProfileArt.Actions(null,height,null);
   check("Звонок".contentEquals(row.actionLabel("Звонок")),"iOS action label casing");
    check(row.actionIconSize()==dp(25),"round glyph size");
    int ownHeight=NebulaProfileArt.actionsHeight(true);
    check(ownHeight==dp(106),"own buttons collide with music");
    NebulaProfileArt.ActionRow slots=new NebulaProfileArt.ActionRow();
    slots.measure(dp(320),0,16*d,true,false);
    check(Float.isFinite(slots.width()) && Float.isFinite(slots.left(0)),"empty row");
    NebulaMessagePreferences.wide=true;
    slots.measure(dp(402),3,16*d,true,false);
    check(slots.width()>dp(110)&&Math.abs(slots.left(0)-16*d)<.01f,"wide buttons must still use the full row");
    NebulaMessagePreferences.wide=false;
    for(int page:new int[]{0,0xff121212,0xff763291,0xffeeeeee}){
     Canvas card=new Canvas();RectF bounds=new RectF();bounds.set(0,0,dp(360),dp(160));
     new NebulaProfileArt.Surface(null,null,()->page).draw(card,bounds,dp(24),dp(24),1f,true);
     check(card.ops.size()==1 && card.ops.get(0).shader==null,"profile section must be one even fill");
    }
    for(int mode=0;mode<=6;mode++)for(boolean rtl:new boolean[]{false,true}){
     boolean owner=mode==6;
     row.mode=mode;
     check(row.actionIconSize()==dp(25),"glyph diameter");
     int h=owner?ownHeight:height;
     targetHeight=(int)(h-4*d-7*d);
     for(int width:new int[]{240,320,360,390,411,460,720,844})for(int count:new int[]{2,3,4,5,6})for(int lines:new int[]{1,2,3}){
      if(owner && count>3 || !owner && width<320)continue;
      int w=dp(width);
      slots.measure(w,count,16*d,true,rtl);
      float cellWidth=slots.width();
      check(cellWidth>=dp(48) && targetHeight>=dp(48),"touch targets");
      check(Math.abs(slots.left(0)+slots.left(count-1)+cellWidth-w)<.001f,"row centering");
      check(cellWidth<=dp(74),"iOS column width");
      if(width>=460 && count<=5){
       int pitch=count<=2?96:count<=4?84:75;
       check(Math.abs(Math.abs(slots.left(1)-slots.left(0))-pitch*d)<.01f,"iOS button gap");
      }
      Action a=new Action();a.text.lines=lines;a.text.height=dp(18+14*(lines-1));
      float caption=measureCaption(a,cellWidth,true);
      check(measureCaption(a,cellWidth,true)==caption && a.text.layouts==1,"caption reflowed at rest");
      check(a.textScale>=.74f && a.text.width<cellWidth,"label readability");
      row.reserveActionDiameter(Math.min(cellWidth-2*dp(1),targetHeight-caption));
      for(int i=0;i<count;i++){
       RectF cell=new RectF();float x=slots.left(i);
       // Match the native row after its 2 dp position-only correction.
       cell.set(x,9*d,x+cellWidth,h-2*d);
       int size=row.actionIconSize();
       float top=row.actionIconTop(0,cell),cx=x+cellWidth/2;
       Rect b=new Rect();b.left=(int)(cx-size/2f);b.right=(int)(cx+size/2f);b.top=(int)top;b.bottom=(int)(top+size);
       Canvas c=new Canvas();
       row.drawActionIconBackground(c,b,i,lines,1f);
       check(c.ops.size()==3 && c.ops.get(0).shader==null && c.r>0 && Math.abs(c.x-cx)<=1,"misaligned glass circle");
       check(c.ops.get(1).shader!=null && c.ops.get(2).shader!=null && c.ops.get(2).bottom<c.ops.get(0).bottom,"lens must stay inset");
       if(i==0){
        int shaders=LinearGradient.created;
        Canvas pressed=new Canvas();
        row.drawActionIconBackground(pressed,b,i,lines,.5f);
        check(shaders==LinearGradient.created && pressed.ops.get(2).alpha==128,"lens cache/alpha");
        Canvas fallback=new Canvas();fallback.hardware=false;
        row.drawActionIconBackground(fallback,b,i,lines,1f);
        check(fallback.ops.size()==1 && fallback.ops.get(0).shader==null,"software fallback");
       }
       check(c.x-c.r>=cell.left-.001f && c.x+c.r<=cell.right+.001f && c.y-c.r>=cell.top-.01f,"clipped circle");
       check((int)cell.right-(int)cell.left>=dp(48) && (int)cell.bottom-(int)cell.top>=dp(48),"virtual node size");
       if(i>0)check((slots.left(i)-slots.left(i-1))*(rtl?-1:1)>cellWidth,"direction or overlap");
       float originalDiameter=Math.min(dp(60),Math.max(dp(48),(int)Math.min(cellWidth-2*dp(1),targetHeight-caption)));
       float label=row.actionTextY(-1,lines);
       check(Math.abs(label-(cell.top+originalDiameter+dp(lines>1?1:3)))<.01f,"caption moved with paint-only radius");
       check(c.y+c.r<=label+.01f && label+a.text.height*a.textScale<=cell.bottom+.01f,"caption clipping");
       float fitted=Math.min(Math.min(c.y-cell.top,cell.top+originalDiameter-c.y),cellWidth*.5f-dp(1));
       float padding=fitted-Math.max(b.width(),b.height())*.5f;
       check(c.r<=fitted+.01f && c.r>=fitted-3*d-.51f,"painted circle inside the action");
       check(c.r>=Math.min(fitted,fitted-padding+3*d)-.01f,"preserve glyph clearance");
       if(width>=390 && count<=3 && (lines==1 || owner && lines<=2)){
        check(Math.abs(c.r*2-54*d)<=1.5f,"own and peer round actions share the unified 54dp size");
       }
       if(width==460 && count==4 && d==1.25f && lines==1){
        check(Math.abs(c.x-(130+105*(rtl?3-i:i)))<=1 && Math.abs(c.r*2-67.5f)<=1.5f,"compact channel profile at 575 px");
       }
       tested++;
      }
     }
    }
   }
  AndroidUtilities.density=1;NebulaMessagePreferences.ios=false;
  NebulaProfileArt.Actions normal=new NebulaProfileArt.Actions(null,74,null);
  check(normal.actionIconSize()==24 && normal.actionTextY(10,1)==10 && normal.actionIconTop(11,new RectF())==11,"native/Material controls changed");
  System.out.println(tested+" round-action positions passed: 7 modes, dense rows, RTL, touch, glyph and caption bounds");
 }
 public static void main(String[] args){
  roundButtons();
  ViewGroup avatar=new ViewGroup(null);avatar.y=120;BackupImageView small=new BackupImageView(null);avatar.children.add(small);
  BackupImageView gallery=new BackupImageView(null);SimpleTextView title=new SimpleTextView(null);View subtitle=new View(null);
  NebulaProfileArt.Actions buttons=new NebulaProfileArt.Actions(null,74,null);buttons.y=350;buttons.setActionsColor(0xff778899,true);
  NebulaProfileArt.Hero hero=new NebulaProfileArt.Hero();
  int cases=0;
  for(float end:new float[]{449.5f,474.5f,704.25f})for(int direction=0;direction<2;direction++)for(int phase=0;phase<=100;phase++){
   float expanded=(direction==0?phase:100-phase)/100f;Canvas canvas=new Canvas();int s=small.receiver.draws,g=gallery.receiver.draws;
   hero.draw(canvas,393,avatar,title,subtitle,buttons,gallery,end,1,expanded,0,1,null);
   check(canvas.ops.size()==2&&canvas.ops.get(0).alpha==110&&canvas.ops.get(1).alpha==51,
     "decorative photo fades before the native alpha-zero gallery handoff");
   check(buttons.hasCustomActionSurface(canvas),"glass missing during expansion");
   check(NebulaProfileArt.bannerSource(buttons)==null,"normal Telegram profile received the iOS backdrop");
   check(NebulaProfileGlass.last.h==(int)Math.ceil(end),"capture does not include complete header/music row");
   hero.drawForeground(canvas);Canvas.Op fade=canvas.ops.get(canvas.ops.size()-1);
   check(fade.alpha==255&&fade.bottom==end+1,"fade disappears on expansion or exposes fractional seam");
   LinearGradient gradient=(LinearGradient)fade.shader;
   check(gradient.colors[gradient.colors.length-1]==Theme.page&&gradient.y1==end,"fade does not end at exact page colour/header bottom");
   if(expanded>0)check(gallery.receiver.draws>g,"gallery enters too late during expansion");
   else check(gallery.receiver.draws==g,"collapsed capture unexpectedly uses gallery");
   if(expanded<1)check(small.receiver.draws>s,"collapsed source disappears before expansion completes");
   else check(small.receiver.draws==s,"fully expanded capture retains collapsed image");
   Canvas captured=NebulaProfileGlass.lastCanvas;
   check(captured.saves==0&&captured.ops.size()==3,"capture repeats treatment/fade or leaks a layer");
   if(expanded>0&&expanded<1){
    check(small.receiver.lastDrawAlpha==1f&&Math.abs(gallery.receiver.lastDrawAlpha-expanded)<.00001f,"source blend does not follow native expansion continuously");
    check(captured.layers==1&&captured.layerAlpha==Math.round(255*.78f),"crossfade changes group opacity");
   }else{
    check(captured.layers==0,"endpoint retains an unnecessary offscreen layer");
    check((expanded==0?small:gallery).receiver.lastDrawAlpha==.78f,"endpoint opacity changes");
   }
   restored(small.receiver);restored(gallery.receiver);cases++;
  }
  int created=LinearGradient.created;
  for(int i=0;i<100;i++){Canvas canvas=new Canvas();hero.draw(canvas,393,avatar,title,subtitle,buttons,gallery,704.25f,1,1,0,1,null);hero.drawForeground(canvas);}
  check(LinearGradient.created==created,"unchanged profile rebuilds shaders every frame");
  Canvas resized=new Canvas();hero.draw(resized,500,avatar,title,subtitle,buttons,gallery,704.25f,1,1,0,1,null);
  check(LinearGradient.created==created+1,"profile width change must refresh diagonal tint");
  Theme.page=0xffeeeeee;resized=new Canvas();hero.draw(resized,500,avatar,title,subtitle,buttons,gallery,704.25f,1,1,0,1,null);hero.drawForeground(resized);
  check(((LinearGradient)resized.ops.get(resized.ops.size()-1).shader).colors[4]==Theme.page,"live light-theme change retains the old lower edge colour");
  for(int mode:new int[]{0,2,3,4}){
   Canvas canvas=new Canvas();NebulaAppearance.banner=mode!=0;NebulaAppearance.style=true;small.receiver.loaded=mode!=2;gallery.receiver.loaded=false;
   hero.draw(canvas,393,avatar,title,subtitle,buttons,gallery,474.5f,mode==3?0:1,1,mode==4?1:0,1,null);
   hero.drawForeground(canvas);check(canvas.ops.isEmpty(),"disabled/missing/collapsed/media state retains stale banner");
   check(buttons.color==0xff778899&&buttons.byId,"native peer colour not restored without banner");cases++;
  }
  NebulaAppearance.banner=true;NebulaAppearance.style=true;small.receiver.loaded=true;gallery.receiver.loaded=true;
  for(int missing=0;missing<2;missing++)for(float expanded:new float[]{0,.49f,.5f,.51f,1}){
   small.receiver.loaded=missing!=0;gallery.receiver.loaded=missing!=1;
   int s=small.receiver.draws,g=gallery.receiver.draws;
   Canvas canvas=new Canvas();hero.draw(canvas,393,avatar,title,subtitle,buttons,gallery,474.5f,1,expanded,0,1,null);
   check((missing==0?small:gallery).receiver.draws==(missing==0?s:g),"unloaded photo participates in capture");
   check((missing==0?gallery:small).receiver.lastDrawAlpha==.78f&&NebulaProfileGlass.lastCanvas.layers==0,"available photo fallback changes opacity or keeps a blend layer");
   restored(small.receiver);restored(gallery.receiver);cases++;
  }
  small.receiver.loaded=true;gallery.receiver.loaded=true;
  NebulaMessagePreferences.ios=true;
  hero.page(()->0xff772244);
  for(boolean styled:new boolean[]{true,false}){
   NebulaAppearance.style=styled;
   for(int step=0;step<4;step++){
    NebulaAppearance.banner=step!=2;
    small.receiver.loaded=step!=0;gallery.receiver.loaded=false;
    Canvas decorated=new Canvas();int previous=small.receiver.draws;
    hero.draw(decorated,393,avatar,title,subtitle,buttons,gallery,474.5f,1,0,0,1,null);
    hero.drawForeground(decorated);
    boolean visible=step==1||step==3;
    check((NebulaProfileArt.bannerSource(buttons)!=null)==(styled&&visible),"header did not follow banner visibility");
    if(styled&&visible){
     int draws=NebulaProfileGlass.draws;
     RectF slot=new RectF();slot.set(0,0,74,86);buttons.actionIconTop(0,slot);
     Rect icon=new Rect();icon.left=22;icon.right=52;icon.top=15;icon.bottom=45;
     Canvas control=new Canvas();buttons.drawActionIconBackground(control,icon,1,1,1f);
     check(control.ops.isEmpty()&&NebulaProfileGlass.draws==draws+1,"second lens on banner control");
    }
    check(!decorated.ops.isEmpty()==visible&&(small.receiver.draws>previous)==visible&&buttons.byId!=visible,
     "colored profile banner on load, disable or re-enable, style="+styled+" step="+step);cases++;
   }
  }
  hero.page(null);
  NebulaAppearance.style=true;gallery.receiver.loaded=true;
  NebulaMessagePreferences.ios=false;
  AnimatedFileDrawable movie=small.receiver.animation=new AnimatedFileDrawable();
  int draws=small.receiver.draws;
  for(int angle:new int[]{0,90,180,270}){
   movie.frame=new Bitmap();movie.angle=angle;Canvas live=new Canvas();
   movie.pending=new Bitmap();movie.pending.pixel=871;int before=movie.ticks;
   movie.running=false;
   hero.draw(new Canvas(),393,avatar,title,subtitle,buttons,small,474.5f,1,0,0,1,null);
   movie.running=true;small.receiver.visible=false;
   hero.draw(new Canvas(),393,avatar,title,subtitle,buttons,small,474.5f,1,0,0,1,null);
   check(movie.ticks==before,"hidden or paused movie advanced");small.receiver.visible=true;
   hero.draw(live,393,avatar,title,subtitle,buttons,small,474.5f,1,0,0,1,null);
   check(movie.ticks==before+1&&live.frame.pixel==871,"stale backdrop or second tick for glass");
   check(live.frame!=null&&live.frame!=movie.frame&&NebulaProfileGlass.lastCanvas.frame==live.frame,"decoder buffer leaked or glass out of sync");
   int previous=movie.frame.pixel;
   movie.frame.pixel=angle+1;
   check(live.frame.pixel==previous,"decoder overwrote pending banner");
   Canvas next=new Canvas();hero.draw(next,393,avatar,title,subtitle,buttons,small,474.5f,1,0,0,1,null);
   check(next.frame.pixel==angle+1&&live.frame.pixel==previous,"reused buffer lost update or damaged previous frame");
   check(live.saves==0&&live.angle==angle&&small.receiver.draws==draws,"decoder advanced or transform leaked");
   boolean swap=angle%180!=0;
   check((swap?live.h:live.w)>=392.99f&&(swap?live.w:live.h)>=474.49f,"uncovered banner");cases++;
  }
  small.receiver.animation=null;
  Canvas same=new Canvas();int before=small.receiver.draws;
  hero.draw(same,393,avatar,title,subtitle,buttons,small,474.5f,1,.5f,0,1,null);
  check(small.receiver.draws-before==2&&NebulaProfileGlass.lastCanvas.layers==0,"identical sources are painted twice in the capture");cases++;
  for(int fallback=0;fallback<2;fallback++){
   Canvas canvas=new Canvas();canvas.hardware=fallback!=0;NebulaProfileGlass.enabled=fallback!=1;
   hero.draw(canvas,393,avatar,title,subtitle,buttons,gallery,474.5f,1,1,0,1,null);
   check(buttons.hasCustomActionSurface(canvas),"software/reduced mode retains the uniform action surface");
   check(NebulaProfileArt.bannerSource(buttons)==null,"software fallback published a stale banner");
   buttons.drawActionSurface(canvas,new RectF(),0,18,1);check(!canvas.ops.isEmpty()&&canvas.ops.get(canvas.ops.size()-1).shader==null,"fallback buttons must use uniform paint, without glossy gradient");cases++;
  }
  NebulaProfileGlass.enabled=true;
  Canvas canvas=new Canvas();hero.draw(canvas,393,avatar,title,subtitle,buttons,gallery,474.5f,1,1,0,1,null);
  hero.clear(buttons);canvas.ops.clear();hero.drawForeground(canvas);
  check(NebulaProfileArt.bannerSource(buttons)==null,"landscape header reused portrait source");
  check(canvas.ops.isEmpty()&&buttons.color==0xff778899,"landscape reset retains portrait material");
  canvas=new Canvas();hero.draw(canvas,393,avatar,title,subtitle,buttons,gallery,474.5f,1,1,0,1,null);
  buttons.onDetachedFromWindow();check(buttons.color==0xff778899&&buttons.byId,"detach leaves captured glass or neutral colour behind");
  for(float expanded:new float[]{0,.5f,1}){
   ImageReceiver receiver=expanded==0?small.receiver:gallery.receiver;receiver.throwDraw=true;
   canvas=new Canvas();int captures=NebulaProfileGlass.captures,ends=NebulaProfileGlass.ends;
   try{hero.draw(canvas,393,avatar,title,subtitle,buttons,gallery,474.5f,1,expanded,0,1,null);throw new AssertionError("draw did not throw");}
   catch(IllegalStateException expected){}
   receiver.throwDraw=false;restored(small.receiver);restored(gallery.receiver);check(canvas.saves==0,"canvas save leaked on failure");
   check(NebulaProfileGlass.captures-captures==NebulaProfileGlass.ends-ends,"glass recording not closed on failure");cases++;
   if(expanded>0)check(NebulaProfileGlass.lastCanvas.saves==0,"capture layer leaked on draw failure");
  }
  gallery.receiver.failAtDraw=gallery.receiver.draws+2;
  canvas=new Canvas();int captures=NebulaProfileGlass.captures,ends=NebulaProfileGlass.ends;
  try{hero.draw(canvas,393,avatar,title,subtitle,buttons,gallery,474.5f,1,.5f,0,1,null);throw new AssertionError("capture did not throw");}
  catch(IllegalStateException expected){}
  gallery.receiver.failAtDraw=-1;restored(small.receiver);restored(gallery.receiver);
  check(canvas.saves==0&&NebulaProfileGlass.lastCanvas.saves==0,"main/capture layer leaked on capture failure");
  check(NebulaProfileGlass.captures==captures+1&&NebulaProfileGlass.ends==ends+1,"failed capture recording was not closed");cases++;
  System.out.println(cases+" production banner state cases: music boundary, expansion, gallery, theme, fallback, shader reuse and exception restoration passed");
 }
}
"""
with tempfile.TemporaryDirectory(prefix='nebula-profile-banner-') as folder:
 work=Path(folder)
 for name,content in {**contracts,**android,'app/nebulagram/ui/ProfileCheck.java':check}.items():
  dest=work/name;dest.parent.mkdir(parents=True,exist_ok=True);dest.write_text(content,encoding='utf-8')
 subprocess.run(['javac','-encoding','UTF-8','-d',str(work/'classes'),*[str(work/name) for name in {**contracts,**android,'app/nebulagram/ui/ProfileCheck.java':check}],str(ui/'NebulaProfileArt.java'),str(ui/'NebulaProfileLens.java'),str(ui/'NebulaContrast.java')],check=True)
 subprocess.run(['java','-cp',str(work/'classes'),'app.nebulagram.ui.ProfileCheck'],check=True)
 sdk=Path(os.environ.get('ANDROID_HOME') or os.environ.get('ANDROID_SDK_ROOT') or str(Path.home()/'AppData/Local/Android/Sdk'))
 platforms=sorted((p for p in (sdk/'platforms').glob('android-*/android.jar') if re.fullmatch(r'android-\d+(?:\.\d+)*',p.parent.name)),key=lambda p:tuple(map(int,p.parent.name.removeprefix('android-').split('.'))))
 if not platforms:raise SystemExit('Android SDK platform required for profile API check')
 subprocess.run(['javac','-encoding','UTF-8','-cp',str(platforms[-1]),'-d',str(work/'sdk-classes'),*[str(work/name) for name in contracts],str(ui/'NebulaProfileArt.java'),str(ui/'NebulaProfileLens.java'),str(ui/'NebulaContrast.java')],check=True)
 print('Production profile hero/action hook typechecked against '+platforms[-1].parent.name)
