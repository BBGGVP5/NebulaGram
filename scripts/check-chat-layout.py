"""Run actual overlay geometry with deterministic view/recorded-drawable models.

Draw calls retain mutable drawable references until the frame is checked,
matching the lifetime hazard of Android RenderNode commands. This is not a
device rasterization, input-method, or gesture test.
"""
from pathlib import Path
import subprocess
import sys

root = Path(__file__).resolve().parent.parent
work = root / 'build/chat-fixes/composer-check'
native_tree = Path(sys.argv[1]) if len(sys.argv) > 1 else root / 'build/android-validation'
if not native_tree.exists():
    native_tree = root / 'vendor/telegram-android'
native = (native_tree / 'TMessagesProj/src/main/java/org/telegram/ui/Components/ChatActivityEnterView.java').read_text(encoding='utf-8')
start = native.index('    protected void isRecordingStateChanged()')
brace = native.index('{', start)
depth, end = 1, brace + 1
while depth:
    depth += (native[end] == '{') - (native[end] == '}')
    end += 1
recording_hook = native[start:end]
start = native.index('    public boolean drawMessageEditText(')
brace = native.index('{', start)
depth, end = 1, brace + 1
while depth:
    depth += (native[end] == '{') - (native[end] == '}')
    end += 1
editor_draw = native[start:end]


appearance = (root / 'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui/NebulaAppearance.java').read_text(encoding='utf-8')
effective = '\n'.join(appearance[appearance.index('public static boolean ' + name + '('):].split('    }',1)[0] + '}'
                      for name in ('iosComposer','prefersSplitComposer','chatHeader'))
stubs = {
'app/nebulagram/ui/NebulaHeaderMotion.java': 'package app.nebulagram.ui; public class NebulaHeaderMotion {public static boolean motion=true; public static boolean enabled(){return motion;}}',
'app/nebulagram/ui/NebulaExpressive.java': 'package app.nebulagram.ui; public class NebulaExpressive {public static boolean material;public static boolean enabled(){return material;}}',
'app/nebulagram/ui/NebulaTheme.java': 'package app.nebulagram.ui; public class NebulaTheme {public static boolean enabled=true;public static boolean materialYouEnabled(){return enabled;}}',

'org/telegram/messenger/Utilities.java': 'package org.telegram.messenger;public class Utilities {public interface Callback0Return<T> {T run();}}',
'android/content/Context.java': 'package android.content; public class Context {}',
'android/graphics/Canvas.java': 'package android.graphics; public class Canvas {public static final int ALL_SAVE_FLAG=31;public int layers;public void saveLayerAlpha(float l,float t,float r,float b,int alpha,int flags){layers++;}public void save(){}public void restore(){}public void drawRect(Rect r,Paint p){}public void drawRect(RectF r,Paint p){}}',
'android/graphics/ColorFilter.java': 'package android.graphics; public class ColorFilter {}',
'android/graphics/PixelFormat.java': 'package android.graphics; public class PixelFormat {public static int TRANSLUCENT=0;}',
'android/graphics/RectF.java': 'package android.graphics; public class RectF {public float left,top,right,bottom;public void set(float l,float t,float r,float b){left=l;top=t;right=r;bottom=b;}public float height(){return bottom-top;}}',
'android/graphics/Rect.java': '''package android.graphics; public class Rect {
public int left,top,right,bottom; public Rect(){} public Rect(Rect r){set(r);} public Rect(int l,int t,int r,int b){set(l,t,r,b);}
public void set(Rect r){set(r.left,r.top,r.right,r.bottom);} public void set(int l,int t,int r,int b){left=l;top=t;right=r;bottom=b;}
public void setEmpty(){set(0,0,0,0);} public int width(){return right-left;} public int height(){return bottom-top;} public boolean isEmpty(){return width()<=0||height()<=0;}
}''',
'android/graphics/drawable/Drawable.java': '''package android.graphics.drawable; import android.graphics.*; public abstract class Drawable {
Rect bounds=new Rect(); public Rect getBounds(){return bounds;} public void setBounds(Rect r){bounds.set(r);}
public abstract void draw(Canvas c); public void setAlpha(int a){} public void setColorFilter(ColorFilter c){} public int getOpacity(){return 0;}
public int getIntrinsicWidth(){return 0;} public int getIntrinsicHeight(){return 0;}
}''',
'android/view/MotionEvent.java': 'package android.view; public class MotionEvent {}',
'android/view/Gravity.java': 'package android.view; public class Gravity {public static int RIGHT=5,LEFT=3,HORIZONTAL_GRAVITY_MASK=7; public static int getAbsoluteGravity(int g,int d){return g;}}',
'android/view/View.java': '''package android.view; public class View {
public static final int VISIBLE=0,INVISIBLE=4,GONE=8; int visibility=0; public ViewGroup parent; int l,t,r,b;
float alpha=1,sx=1,sy=1,tx,ty; Object params=new android.widget.FrameLayout.LayoutParams();
public long time; public int frames; public long getDrawingTime(){return time;} public void invalidate(){frames++;}
public View(){} public View(android.content.Context c){} public Object getParent(){return parent;}
public Object getLayoutParams(){return params;} public void setLayoutParams(Object p){params=p;}
public void forceLayout(){} public void requestLayout(){} public void layout(int l,int t,int r,int b){this.l=l;this.t=t;this.r=r;this.b=b;}
public int getWidth(){return r-l;} public int getHeight(){return b-t;} public int getMeasuredWidth(){return getWidth();} public int getMeasuredHeight(){return getHeight();}
public int getLeft(){return l;} public int getRight(){return r;} public int getTop(){return t;} public int getBottom(){return b;}
public float getX(){return l+tx;} public float getY(){return t+ty;} public int getScrollX(){return 0;} public int getScrollY(){return 0;}
public int getPaddingTop(){return 0;} public int getPaddingLeft(){return 0;} public int getPaddingRight(){return 0;} public int getLayoutDirection(){return 0;}
public void setAlpha(float a){alpha=a;} public float getAlpha(){return alpha;} public void setScaleX(float s){sx=s;} public void setScaleY(float s){sy=s;}
public float getScaleX(){return sx;} public float getScaleY(){return sy;} public void setTranslationX(float x){tx=x;} public float getTranslationX(){return tx;} public void setTranslationY(float y){ty=y;}
public int getVisibility(){return visibility;} public void setVisibility(int v){visibility=v;} public boolean dispatchTouchEvent(MotionEvent e){return true;}
}''',
'android/view/ViewGroup.java': '''package android.view; public class ViewGroup extends View {
public static class MarginLayoutParams {public int width,height,leftMargin,rightMargin,topMargin;} public void addView(View v){v.parent=this;}
}''',
'android/widget/FrameLayout.java': 'package android.widget; public class FrameLayout extends android.view.ViewGroup {public static class LayoutParams extends MarginLayoutParams {public int gravity=3;}}',
'org/telegram/ui/Components/ChatReplyContainer.java': 'package org.telegram.ui.Components; public class ChatReplyContainer extends android.widget.FrameLayout {}',
'android/widget/EditText.java': 'package android.widget; public class EditText extends android.view.View {}',
'android/widget/ImageView.java': 'package android.widget; public class ImageView extends android.view.View {public ImageView(android.content.Context c){super(c);}}',
'org/telegram/messenger/AndroidUtilities.java': 'package org.telegram.messenger; public class AndroidUtilities {public static android.graphics.RectF rectTmp=new android.graphics.RectF();public static float density=1; public static int dp(float v){return (int)Math.ceil(v*density);}}',
'app/nebulagram/ui/NebulaHeaderCounter.java': 'package app.nebulagram.ui; public class NebulaHeaderCounter {public static int backWidth(){return org.telegram.messenger.AndroidUtilities.dp(58);}}',
'app/nebulagram/ui/NebulaAppearance.java': 'package app.nebulagram.ui; public class NebulaAppearance {public static boolean enabled=true,homeGlass,chatsTitle; static NebulaAppearance preferences(){return new NebulaAppearance();} boolean getBoolean(String name,boolean fallback){return enabled;} ' + effective + '  public static boolean adaptiveHeader(){return true;} public static boolean liquidAnimations(){return true;} public static boolean centeredHeader(){return true;} public static boolean folderTitle(){return enabled;} public static boolean homeGlassHeader(){return homeGlass;} public static boolean homeChatsTitle(){return chatsTitle;}}',
'app/nebulagram/ui/NebulaComposer.java': 'package app.nebulagram.ui; public class NebulaComposer {public static boolean field=true; public static boolean fieldSurface(){return field;}}',
'app/nebulagram/ui/NebulaText.java': 'package app.nebulagram.ui; public class NebulaText {public static String text(String ru,String en){return ru;}}',
'org/telegram/ui/ActionBar/ActionBar.java': 'package org.telegram.ui.ActionBar; public class ActionBar {public SimpleTextView title=new SimpleTextView();public SimpleTextView getTitleTextView(){return title;} public SimpleTextView getTitleTextView2(){return null;} public void setTitleAnimated(CharSequence text,boolean bottom,long duration,Object interpolator){title.setText(text);} public void setTitle(CharSequence text,android.graphics.drawable.Drawable icon){title.setText(text);}public void setNebulaTitle(CharSequence text,android.graphics.drawable.Drawable icon,boolean animated){setTitle(text,icon);}public void requestLayout(){} public boolean floating,hidden,savedClassic;public void setNebulaClassicSavedHeader(boolean v){savedClassic=v;}public void setNebulaFloatingChatHeader(boolean a,boolean b,boolean c){floating=a;hidden=b;}}',
'org/telegram/ui/ActionBar/ActionBarMenuItem.java': 'package org.telegram.ui.ActionBar; public class ActionBarMenuItem {public void setIcon(android.graphics.drawable.Drawable d){}}',
'org/telegram/ui/Components/AvatarDrawable.java': 'package org.telegram.ui.Components; public class AvatarDrawable extends android.graphics.drawable.Drawable {public static int AVATAR_TYPE_SAVED=1;public void setAvatarType(int i){} public void draw(android.graphics.Canvas c){}}',
'org/telegram/ui/Components/ChatActivityEnterView.java': '''package org.telegram.ui.Components;
import android.graphics.Canvas;import org.telegram.messenger.AndroidUtilities;import org.telegram.messenger.Utilities;import static org.telegram.messenger.AndroidUtilities.dp;
public class ChatActivityEnterView extends android.widget.FrameLayout {
public boolean inRecorder;
public boolean isRecordingAudioVideo(){return inRecorder;}
 public int rowHeight;
 public int getNebulaInputRowHeight(){return rowHeight;}
 public android.view.View attachButton;public app.nebulagram.ui.NebulaComposerStyle nebulaComposerStyle;
 static class Editor extends android.widget.EditText {boolean scrolling;public boolean canScrollVertically(int direction){return scrolling;}}
 public Editor messageEditText=new Editor();
 static class Animated {float set(boolean value){return value?1:0;}}
 static class Matrix {void reset(){}void postScale(float x,float y){}void postTranslate(float x,float y){}void postRotate(float r){}}
 static class Gradient {void setLocalMatrix(Matrix m){}}
 Animated topGradientAlpha=new Animated(),bottomGradientAlpha=new Animated();float animatedTop;
 Matrix clipMatrix=new Matrix();Gradient clipGradient=new Gradient();android.graphics.Paint gradientPaint=new android.graphics.Paint();
 public void setEditorScrolling(boolean value){messageEditText.scrolling=value;}
 public void recordingStateChanged(){isRecordingStateChanged();}
''' + recording_hook + editor_draw + '}',
'org/telegram/ui/Components/blur3/BlurredBackgroundDrawableViewFactory.java': 'package org.telegram.ui.Components.blur3; public class BlurredBackgroundDrawableViewFactory {public org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable create(android.view.View view, org.telegram.ui.Components.blur3.drawable.color.BlurredBackgroundColorProvider provider) {return new org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable();}}',
'org/telegram/ui/Components/blur3/drawable/color/BlurredBackgroundColorProvider.java': 'package org.telegram.ui.Components.blur3.drawable.color; public class BlurredBackgroundColorProvider {}',
'org/telegram/ui/Components/blur3/drawable/BlurredBackgroundDrawable.java': '''package org.telegram.ui.Components.blur3.drawable; import android.graphics.*; public class BlurredBackgroundDrawable {public void nebulaTouch(android.view.View v,float x,float y,boolean d,boolean start){}
public Rect bounds=new Rect(); public int padding,alpha=255; public static java.util.List<BlurredBackgroundDrawable> nodes=new java.util.ArrayList<>(); public static java.util.List<Rect> surfaces=new java.util.ArrayList<>(); public static java.util.List<Integer> alphas=new java.util.ArrayList<>();
public int getAlpha(){return alpha;} public void setAlpha(int a){alpha=a;} public void setPadding(int p){padding=p;} public void setRadius(int r){} public void setNebulaInputSurface(){}
public Rect getBounds(){return bounds;} public Rect getPaddedBounds(){return new Rect(bounds.left+padding,bounds.top+padding,bounds.right-padding,bounds.bottom-padding);}
public void setBounds(Rect r){bounds.set(r);} public void setBounds(int l,int t,int r,int b){bounds.set(l,t,r,b);} public void draw(Canvas c){nodes.add(this);surfaces.add(getPaddedBounds());alphas.add(alpha);}
}''',

'android/text/Spanned.java': 'package android.text; public interface Spanned extends CharSequence {<T>T[] getSpans(int start,int end,Class<T> type);int getSpanStart(Object span);int getSpanEnd(Object span);}',
'org/telegram/ui/Components/AnimatedEmojiSpan.java': 'package org.telegram.ui.Components; public class AnimatedEmojiSpan {public long id;public AnimatedEmojiSpan(long id){this.id=id;}public long getDocumentId(){return id;}}',
'android/text/TextUtils.java': 'package android.text; public class TextUtils {public static boolean isEmpty(CharSequence s){return s==null||s.length()==0;} public static boolean equals(CharSequence a,CharSequence b){return a==b || a!=null&&b!=null&&a.toString().equals(b.toString());}}',
 'android/view/ViewPropertyAnimator.java': 'package android.view; public class ViewPropertyAnimator {public ViewPropertyAnimator setListener(Object o){return this;} public void cancel(){}}',
'org/telegram/ui/Components/CubicBezierInterpolator.java': 'package org.telegram.ui.Components; public class CubicBezierInterpolator {public static Object EASE_OUT_QUINT=new Object();}',
'app/nebulagram/ui/NebulaFolderTitleView.java': 'package app.nebulagram.ui; public class NebulaFolderTitleView extends org.telegram.ui.ActionBar.SimpleTextView {public boolean showStatus;public void setTitle(CharSequence text,int cache,boolean status,boolean animated){setText(text);setEmojiCacheType(cache);showStatus=status;}}',
'android/graphics/Paint.java': 'package android.graphics; public class Paint {public void setAlpha(int alpha){}public Object getFontMetricsInt(){return null;}}',
'org/telegram/ui/ActionBar/SimpleTextView.java': 'package org.telegram.ui.ActionBar; public class SimpleTextView extends android.view.View {public CharSequence text;public int cache;public boolean isAttachedToWindow(){return false;} public android.view.ViewPropertyAnimator animate(){return new android.view.ViewPropertyAnimator();}public void setText(CharSequence t){text=t;}public CharSequence getText(){return text;}public android.graphics.drawable.Drawable getRightDrawable(){return null;}public android.graphics.Paint getPaint(){return new android.graphics.Paint();}public void setEmojiCacheType(int type){cache=type;}}',
'org/telegram/messenger/MessagesController.java': 'package org.telegram.messenger; public class MessagesController {public java.util.ArrayList<DialogFilter> filters=new java.util.ArrayList<>();public java.util.ArrayList<DialogFilter> getDialogFilters(){return filters;}public static class DialogFilter {public CharSequence name;public Object entities;public boolean title_noanimate,standard;public boolean isDefault(){return standard;}}}',
'org/telegram/messenger/MessageObject.java': 'package org.telegram.messenger;public class MessageObject {public static CharSequence replaceAnimatedEmoji(CharSequence text,Object entities,Object metrics){return text;}}',
'org/telegram/messenger/Emoji.java': 'package org.telegram.messenger;public class Emoji {public static CharSequence replaceEmoji(CharSequence text,Object metrics,boolean reuse){return text;}}',
'org/telegram/ui/Components/AnimatedEmojiDrawable.java': 'package org.telegram.ui.Components;public class AnimatedEmojiDrawable {public static int CACHE_TYPE_NOANIMATE_FOLDER=1,CACHE_TYPE_MESSAGES=2;}',
'app/nebulagram/ui/FieldRimProbe.java': '''package app.nebulagram.ui;
import android.graphics.Rect;
public final class FieldRimProbe {
    public Rect bounds, replyBounds;
    public int count, opacity, replyCount, replyOpacity, replyHeight;
    public float joined;
    public FieldRimProbe(NebulaComposerStyle style) {
        style.setFieldRim((canvas, parent, rect, alpha, joinedTop) -> {
            count++;
            bounds = new Rect(rect);
            opacity = alpha;
            joined = joinedTop;
        });
        style.setReplyRim((canvas, parent, rect, alpha, visibleHeight) -> {
            replyCount++;
            replyBounds = new Rect(rect);
            replyOpacity = alpha;
            replyHeight = visibleHeight;
        });
    }
}''',
'CheckChatLayout.java': '''import android.view.*; import android.widget.*; import android.graphics.*;
import app.nebulagram.ui.*; import org.telegram.messenger.AndroidUtilities; import org.telegram.ui.Components.*;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
public class CheckChatLayout {
static class EmojiTitle implements android.text.Spanned {
 final AnimatedEmojiSpan span; final int start;
 EmojiTitle(long id,int start){span=new AnimatedEmojiSpan(id);this.start=start;}
 public int length(){return 2;} public char charAt(int i){return "**".charAt(i);}
 public CharSequence subSequence(int a,int b){return "**".subSequence(a,b);}
 public String toString(){return "**";}
 @SuppressWarnings("unchecked") public <T>T[] getSpans(int a,int b,Class<T> type){return (T[])new AnimatedEmojiSpan[]{span};}
 public int getSpanStart(Object s){return start;} public int getSpanEnd(Object s){return start+1;}
}
static int dp(float v){return AndroidUtilities.dp(v);} static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
static <T extends View> T add(ViewGroup parent,T view,int l,int t,int r,int b){parent.addView(view);view.layout(l,t,r,b);return view;}
public static void main(String[] args){
for(int step:new int[]{8,11,16,33}){
 View host=new View(),label=new View();host.layout(0,0,390,56);
 int a=NebulaChatStyle.headerWidth(390,38), b=NebulaChatStyle.headerWidth(390,87);
 int max=NebulaChatStyle.headerWidth(390,999);
 check(a<b&&b<max&&a>=136,"short statuses must resize the title capsule");
 NebulaHeaderSpring spring=new NebulaHeaderSpring(host);
 check(spring.set(a,label)==a&&host.frames==0,"first draw");
 check(spring.set(b,label)==a,"no jump to target");
 int overshoot=0, width=0;
 for(host.time=step;host.time<700;host.time+=step){
  width=spring.set(b,label);
  check(width==spring.set(b,label),"double draw");
  overshoot=Math.max(overshoot,width-b);
 }
 check(overshoot>0&&overshoot<6&&width==b,"damped spring settles");
 int frames=host.frames;spring.set(b,label);check(host.frames==frames,"resting glass keeps invalidating");
 spring.set(max,label);host.time+=50;int middle=spring.set(max,label);
 check(middle>b&&middle<max&&spring.set(a,label)==middle,"retarget jumps");
 for(int n=0;n<100;n++){
  host.time+=step;width=spring.set(n<20&&n%4==0?a:max,label);
  check(width>=76&&width<=max,"spring overlaps navigation");
 }
 check(width==max,"rapid updates never settled");
 host.layout(0,0,310,56);check(spring.set(a,label)==a,"stale size after rotation");
 NebulaHeaderMotion.motion=false;check(spring.set(b,label)==b,"reduced motion");
 NebulaHeaderMotion.motion=true;spring.reset();check(spring.set(a,label)==a,"reused header");
}
check(NebulaDialogsTitle.sameTitle(new EmojiTitle(1,0),new EmojiTitle(1,0)),"Same custom emoji should not restart animation");
check(!NebulaDialogsTitle.sameTitle(new EmojiTitle(1,0),new EmojiTitle(2,0)),"Different emoji with same fallback must change title");
check(!NebulaDialogsTitle.sameTitle(new EmojiTitle(1,0),new EmojiTitle(1,1)),"Emoji position must invalidate title");
check(!NebulaDialogsTitle.sameTitle(new EmojiTitle(1,0),"**"),"Removing custom emoji must invalidate title");

for(boolean adaptive:new boolean[]{false,true})for(boolean material:new boolean[]{false,true})for(boolean normal:new boolean[]{false,true})for(boolean saved:new boolean[]{false,true}) {
 app.nebulagram.ui.NebulaTheme.enabled=material; NebulaAppearance.enabled=adaptive;
 org.telegram.ui.ActionBar.ActionBar bar=new org.telegram.ui.ActionBar.ActionBar();
 NebulaChatStyle.header(bar,normal,saved);
 check(bar.savedClassic==(normal&&saved&&!adaptive),"Saved Messages keeps the classic layout only without the adaptive header");
 check(bar.floating==(normal&&(!saved||adaptive)),"The adaptive header covers Saved Messages too");
 check(bar.hidden==(normal&&adaptive),"The avatar opens the menu in every adaptive chat");
}
for(boolean saved:new boolean[]{false,true})for(boolean preference:new boolean[]{false,true}) {
 NebulaAppearance.enabled=preference;
 org.telegram.ui.ActionBar.ActionBar bar=new org.telegram.ui.ActionBar.ActionBar();
 for(boolean expressive:new boolean[]{false,true,false}){
  app.nebulagram.ui.NebulaExpressive.material=expressive;
  NebulaChatStyle.header(bar,true,saved);
  check(NebulaAppearance.prefersSplitComposer()==preference,"switching styles changed stored layout");
  check(NebulaAppearance.iosComposer()==(!expressive&&preference),"Material composer was split");
  check(NebulaAppearance.chatHeader()==(!expressive&&preference),"Material avatar opens menu");
  check(bar.savedClassic==(expressive||saved&&!preference)&&bar.hidden==(!expressive&&preference),"leading avatar and overflow");
  check(bar.floating==(!expressive&&(!saved||preference)),"floating header not restored");
 }
}
NebulaAppearance.enabled=true;
app.nebulagram.ui.NebulaTheme.enabled=true;
int cases=0;for(boolean bot:new boolean[]{false,true})for(float density:new float[]{1,2.25f,3})for(int width:new int[]{320,360,448,800})for(int height:new int[]{44,92,140}){
AndroidUtilities.density=density; NebulaAppearance.enabled=true; int w=dp(width),d=dp(44),margin=dp(7),h=dp(height);
FrameLayout root=new FrameLayout();root.layout(0,0,w,dp(900));
FrameLayout island=add(root,new FrameLayout(),0,dp(600),w,dp(800));island.setTranslationY(-dp(100));
ChatActivityEnterView host=add(island,new ChatActivityEnterView(),margin,0,w-margin,h);
FrameLayout field=add(host,new FrameLayout(),0,height==92?h-d:0,host.getWidth(),h);
FrameLayout parent=add(field,new FrameLayout(),0,0,host.getWidth()-d,field.getHeight());
EditText editor=add(parent,new EditText(),dp(50),0,parent.getWidth()-dp(50),d);
FrameLayout.LayoutParams params=(FrameLayout.LayoutParams)editor.getLayoutParams();params.leftMargin=dp(50);params.rightMargin=dp(50);
NebulaComposerStyle style=new NebulaComposerStyle();style.createSurfaces(new org.telegram.ui.Components.blur3.BlurredBackgroundDrawableViewFactory(),root,null);
NebulaAttachmentButton attach=add(parent,new NebulaAttachmentButton(new android.content.Context(),style),parent.getWidth()-d,parent.getHeight()-d,parent.getWidth(),parent.getHeight());
((FrameLayout.LayoutParams)attach.getLayoutParams()).gravity=Gravity.RIGHT;
attach.setAlpha(0);attach.setScaleX(.5f);attach.setTranslationX(dp(20));
View emoji=add(parent,new View(),0,parent.getHeight()-d,d,parent.getHeight());
View ai=add(field,new View(),0,dp(1),d,dp(1)+d);View expand=add(field,new View(),field.getWidth()-d,dp(1),field.getWidth(),dp(1)+d);
for(View button:new View[]{ai,expand}){((FrameLayout.LayoutParams)button.getLayoutParams()).topMargin=dp(1);button.setVisibility(height==140?View.VISIBLE:View.GONE);button.setAlpha(.5f);button.setScaleX(.8f);button.setScaleY(.8f);button.setTranslationY(dp(12));}
FrameLayout top=add(host,new FrameLayout(),0,0,host.getWidth(),dp(48));
host.rowHeight=field.getHeight();
org.telegram.ui.Components.ChatReplyContainer preview=add(top,new org.telegram.ui.Components.ChatReplyContainer(),0,0,host.getWidth()-dp(52),dp(48)); View close=add(top,new View(),host.getWidth()-d,0,host.getWidth(),dp(46));
top.setVisibility(height==92?View.VISIBLE:View.GONE);style.setPreview(preview,close);
View editRow=add(top,new View(),0,0,host.getWidth()-dp(48),dp(48));
FrameLayout.LayoutParams editParams=(FrameLayout.LayoutParams)editRow.getLayoutParams();editParams.width=-1;editParams.rightMargin=dp(48);style.setEditPreview(editRow);

View botMenu=null;
if(bot){botMenu=add(parent,new View(),dp(8),parent.getHeight()-dp(38),dp(48),parent.getHeight()-dp(6));params.leftMargin=dp(97);style.setBotMenu(botMenu);}
style.prepare(host,editor,host.getWidth(),true);style.layout(emoji,attach,null,ai,expand);
check(editParams.leftMargin==dp(50)&&editParams.rightMargin==dp(50),"media edit row outside composer pill");
if(bot)check(botMenu.getLeft()>=dp(50)&&botMenu.getRight()<params.leftMargin,"bot menu covers attachment or text");
attach.setAlpha(0);attach.setScaleX(.5f);attach.setTranslationX(dp(20));
check(attach.getLeft()==0&&attach.getAlpha()==1&&attach.getScaleX()==1&&attach.getTranslationX()==0,"attachment lost during typing");
check(params.leftMargin==dp(bot?97:50)+dp(bot?20:14),"input left padding missing");
check(params.rightMargin>=dp(56),"text overlaps emoji after typing");
{View toggle=add(parent,new View(),parent.getWidth()-dp(38),parent.getHeight()-d,parent.getWidth()-dp(2),parent.getHeight());((FrameLayout.LayoutParams)toggle.getLayoutParams()).gravity=Gravity.RIGHT;NebulaComposerStyle.registerFormatToggle(toggle);style.restoreInsets();params.rightMargin=dp(2);((FrameLayout.LayoutParams)toggle.getLayoutParams()).rightMargin=dp(2);style.prepare(host,editor,host.getWidth(),true);style.layout(emoji,attach,null,ai,expand);int toggleRight=((FrameLayout.LayoutParams)toggle.getLayoutParams()).rightMargin;check(toggleRight>=dp(6)+emoji.getMeasuredWidth()-dp(2),"format toggle covers the emoji button");check(params.rightMargin>=toggleRight+dp(34),"text runs under the format toggle");toggle.setVisibility(View.GONE);style.restoreInsets();params.rightMargin=dp(50);style.prepare(host,editor,host.getWidth(),true);style.layout(emoji,attach,null,ai,expand);}
BlurredBackgroundDrawable bg=new BlurredBackgroundDrawable();bg.padding=margin;bg.setBounds(0,dp(500)-margin,w,dp(500)+h+margin);Rect original=new Rect(bg.getBounds());
bg.nodes.clear();bg.surfaces.clear();bg.alphas.clear();
FieldRimProbe rim=new FieldRimProbe(style);
check(style.draw(new Canvas(),bg,root),"fell back to joined background");
check(new java.util.HashSet<>(bg.nodes).size()==bg.nodes.size(),"multiple surfaces share a mutable RenderNode");
for(int i=0;i<bg.nodes.size();i++){
Rect recorded=bg.surfaces.get(i),current=bg.nodes.get(i).getPaddedBounds();
check(recorded.left==current.left&&recorded.right==current.right&&recorded.top==current.top&&recorded.bottom==current.bottom,"recorded node bounds changed before frame playback");
check(bg.alphas.get(i)==bg.nodes.get(i).getAlpha(),"recorded node alpha changed before frame playback");
}
check(bg.surfaces.size()==(height==140?5:height==92?4:3),"wrong surface count");
Rect left=bg.surfaces.get(0),pill=bg.surfaces.get(1),right=bg.surfaces.get(2);
check(left.width()==d&&left.height()==d&&right.width()==d&&right.height()==d,"record/attachment not circles");
check(left.left==margin&&right.right==w-margin,"parent/host offset mismatch");
check(pill.left-left.right==dp(6)&&right.left-pill.right==dp(6),"island gap mismatch");
check(pill.top==dp(500)&&pill.bottom==dp(500)+h,"IME or multiline/forward height lost");
check(rim.count==1 && rim.opacity==255 && rim.bounds.left==pill.left && rim.bounds.right==pill.right
    && rim.bounds.top==pill.bottom-host.rowHeight && rim.bounds.bottom==pill.bottom,"frost must follow the editor, not the reply or side controls");
boolean hasReply=height==92;
check(rim.replyCount==(hasReply?1:0) && rim.joined==(hasReply?1f:0f),"only a visible native reply may join the upper rim");
if(hasReply) {
 check(rim.replyBounds.left==pill.left&&rim.replyBounds.right==pill.right&&rim.replyBounds.top==pill.top
       &&rim.replyBounds.bottom==pill.bottom&&rim.replyHeight==h-host.rowHeight&&rim.replyOpacity==255,
       "reply frost must use the shared glass, not the close capsule or a second seam");
 preview.setAlpha(0f); editRow.setAlpha(0f);
 style.draw(new Canvas(),bg,root);
 check(rim.joined==0f&&rim.replyCount==1,"transparent previews cannot leave ghost frost");
 preview.setAlpha(1f);editRow.setAlpha(1f);rim.count=1;
}
check(bg.getBounds().left==original.left&&bg.getBounds().bottom==original.bottom,"blur bounds not restored");
// Voice, round video and recorded previews keep the editor and reply columns.
int editLeft=params.leftMargin, editRight=params.rightMargin;
FrameLayout.LayoutParams replyParams=(FrameLayout.LayoutParams)preview.getLayoutParams();
View recordingPanel=add(host,new View(),0,0,host.getWidth(),d);
View recordedPanel=add(host,new View(),0,0,host.getWidth(),d);
for(boolean previewMode:new boolean[]{false,true}) {
 recordingPanel.setVisibility(previewMode?View.GONE:View.VISIBLE);
 recordedPanel.setVisibility(previewMode?View.VISIBLE:View.GONE);
 style.setRecordingPanels(recordingPanel,recordedPanel,true);
 host.nebulaComposerStyle=style;final int[] editorDraws={0};
 check(!host.drawMessageEditText(new Canvas(),()->{editorDraws[0]++;return true;})&&editorDraws[0]==0,"cursor/hint must not appear beside live recording or delete/preview island, without requesting extra animation frames");
 attach.refreshStyle();
 check(attach.getAlpha()==0&&!attach.dispatchTouchEvent(new android.view.MotionEvent()),"attachment must not overlap or receive touches beneath recording/delete island");
 recordingPanel.setAlpha(.2f);attach.setAlpha(1);
 check(attach.getAlpha()==0,"restoring native icons must not reveal paperclip during delete fade");
 check(!host.drawMessageEditText(new Canvas(),()->{editorDraws[0]++;return true;})&&editorDraws[0]==0,"editor stays hidden through the delete fade");
 recordingPanel.setAlpha(1);
 style.restoreInsets();style.prepare(host,editor,host.getWidth(),true);
 check(params.leftMargin==editLeft&&params.rightMargin==editRight,"editor moved during recording");
 check(replyParams.leftMargin==dp(50)&&replyParams.rightMargin==dp(50),"reply reflowed during recording");
 check(((FrameLayout.LayoutParams)close.getLayoutParams()).width==d,"dismiss target changed during recording");
 bg.nodes.clear();bg.surfaces.clear();check(style.draw(new Canvas(),bg,root),"recording falls back to joined pill");
 check(bg.surfaces.size()==(height==92?4:3)&&new java.util.HashSet<>(bg.nodes).size()==bg.nodes.size(),"recording nodes must be distinct");
 check(rim.count==(previewMode?3:2) && rim.opacity==255,"recording/draft frost missing or duplicated");
 Rect frost=height==92?rim.replyBounds:rim.bounds;
 check(frost.left==pill.left && frost.right==pill.right && frost.top==pill.top && frost.bottom==pill.bottom,
    "recording frost moved away from the editor capsule");
 check(rim.replyCount==(height==92?(previewMode?3:2):0),"visible reply rim is independent of the recorder");
 Rect circle=bg.surfaces.get(0),main=bg.surfaces.get(1);
 check(circle.width()==d&&circle.height()==d,"dot/delete material must be circular");
 check(circle.left==left.left,"recording/delete circle must stay at the normal attachment position");
 check(main.left==pill.left,"main capsule must not shift when deleting or cancelling recording");
 check(main.left-circle.right==dp(6)&&main.right==pill.right,"recording must not grow onto send");
 Rect send=bg.surfaces.get(2),effect=style.effectBounds(bg.getPaddedBounds());
 check(send.left==right.left&&send.right==right.right&&send.bottom==right.bottom,"recording action moved");
 check(effect.left==pill.left&&effect.right==pill.right&&effect.top==pill.bottom-host.rowHeight&&effect.bottom==pill.bottom,"glow crossed reply or action");
 if(height==92)check(bg.surfaces.get(3).width()==dp(32),"recording hid the reply close surface");
 check(circle.bottom==dp(500)+h&&main.top==dp(500),"recording IME translation");
}
recordingPanel.setVisibility(View.GONE);recordedPanel.setVisibility(View.GONE);
host.attachButton=attach;host.recordingStateChanged();
final int[] editorDraws={0};check(!host.drawMessageEditText(new Canvas(),()->{editorDraws[0]++;return false;})&&editorDraws[0]==1,"editor must restore its native draw result after cancellation");
host.setEditorScrolling(true);Canvas editorCanvas=new Canvas();
check(host.drawMessageEditText(editorCanvas,()->{editorDraws[0]++;return true;})&&editorDraws[0]==2&&editorCanvas.layers==1,"normal multiline gradient rendering must remain native");host.setEditorScrolling(false);
check(attach.getAlpha()==1&&attach.dispatchTouchEvent(new android.view.MotionEvent()),"attachment must restore after recording/preview ends");
style.setRecordingPanels(recordingPanel,recordedPanel,false);
style.restoreInsets();style.prepare(host,editor,host.getWidth(),false);
recordingPanel.setVisibility(View.VISIBLE);
check(host.drawMessageEditText(new Canvas(),()->{editorDraws[0]++;return true;})&&editorDraws[0]==3,"unsupported recording contexts retain the native editor");
style.setRecordingPanels(recordingPanel,recordedPanel,true);NebulaAppearance.enabled=false;
check(host.drawMessageEditText(new Canvas(),()->{editorDraws[0]++;return true;})&&editorDraws[0]==4,"disabling islands retains native editor transitions");
// Classic and Material share a single background even while their editor is hidden.
for(int phase=0; phase<4; phase++) {
 recordingPanel.setVisibility(phase==0?View.VISIBLE:View.GONE);
 recordedPanel.setVisibility(phase==1?View.VISIBLE:View.GONE);
 host.inRecorder=phase==2;
 editor.setAlpha(0f);
 int before=rim.count;
 boolean drawn=style.draw(new Canvas(),bg,root);
 check(drawn==(phase<3) && rim.count==before+(phase<3?1:0),"joined input recording or preview lost frost");
 if(drawn) check(rim.bounds.left==original.left+dp(7) && rim.bounds.right==original.right-dp(7)
        && rim.opacity==255,"joined recording rim misaligned");
}
editor.setAlpha(1f);
NebulaAppearance.enabled=true;recordingPanel.setVisibility(View.GONE);style.setRecordingPanels(recordingPanel,recordedPanel,false);
attach.setAlpha(0); // Restore the native typing state used by the fallback test.
check(!style.draw(new Canvas(),bg,root),"unsupported contexts must use native fallback");
style.prepare(host,editor,host.getWidth(),true);bg.surfaces.clear();bg.alphas.clear();style.draw(new Canvas(),bg,root);
if(height==92)check(bg.surfaces.get(3).width()==dp(32),"reply cancel not separate");
if(height==140){
check(ai.getVisibility()==View.VISIBLE&&expand.getVisibility()==View.VISIBLE,"AI/expand hidden");
for(int i=3;i<=4;i++){
Rect circle=bg.surfaces.get(i);check(circle.width()==Math.round(dp(32)*.8f)&&circle.height()==circle.width(),"utility circle lost native scale");
check(bg.alphas.get(i)==128,"utility circle lost native fade");
float centerX=i==3?margin+d/2f:w-margin-d/2f;
check(Math.abs((circle.left+circle.right)/2f-centerX)<=1,"AI/expand not above side buttons");
check(Math.abs((circle.top+circle.bottom)/2f-(dp(500)+dp(1)-dp(8)+dp(12)+d/2f))<=1,"AI/expand translation lost");
}
check(bg.getAlpha()==255,"utility fade leaked into input");
int stableTop=ai.getTop();for(int repeat=0;repeat<20;repeat++)style.layout(emoji,attach,null,ai,expand);
check(ai.getTop()==stableTop&&expand.getTop()==stableTop,"accessory gap accumulates across layouts");
ai.setVisibility(View.GONE);expand.setAlpha(0);bg.surfaces.clear();bg.alphas.clear();
style.draw(new Canvas(),bg,root);check(bg.surfaces.size()==3,"hidden AI/expand left background");
}
// Вариант «Кнопки»: та же раскладка, но поле остаётся без подложки.
int beforeButtons=rim.count;
bg.surfaces.clear();NebulaComposer.field=false;style.draw(new Canvas(),bg,root);
check(rim.count==beforeButtons,"buttons-only mode cannot draw a floating frost rim");
int withoutField=bg.surfaces.size();
bg.surfaces.clear();NebulaComposer.field=true;style.draw(new Canvas(),bg,root);
check(bg.surfaces.size()==withoutField+1,"Buttons style must drop exactly the field surface");
check(rim.count==beforeButtons+1,"switching back must restore frost once");
style.setPullProgress(.6f);style.draw(new Canvas(),bg,root);style.setPullProgress(0f);
check(rim.count==beforeButtons+1,"frost leaked over the pull hint");
// The iOS composer must follow the actual animated action, even when the IME is translated.
View iosSend=add(field,new View(),field.getWidth()-d,0,field.getWidth(),d), timer=new View();
timer.setVisibility(View.GONE);
style.bindActions(true,iosSend,timer,null);
style.restoreInsets();style.prepare(host,editor,host.getWidth(),true);
style.layout(emoji,attach,null,ai,expand);
check(style.iosPanel()&&params.rightMargin>=dp(58),"iOS text inset");
for(float fraction:new float[]{0f,.25f,.75f,1f,.5f,0f}){
 iosSend.setAlpha(fraction);bg.surfaces.clear();bg.nodes.clear();
 check(style.draw(new Canvas(),bg,root),"lost input during send");
 Rect panel=bg.surfaces.get(1);
 check(panel.right==pill.right+Math.round((right.right-pill.right)*fraction),"animated right edge");
 check(panel.left==pill.left&&panel.bottom==pill.bottom,"editor drift");
 check(rim.bounds.right==panel.right,"frost detached on send");
 if(fraction<1)check(bg.surfaces.get(2).left>=panel.right-1,"overlap during send");
 if(fraction==1)check(bg.surfaces.size()==(height==92?3:2),"ghost control behind plane");
}
timer.setVisibility(View.VISIBLE);timer.setAlpha(1);style.setCooldownProgress(1f);
bg.surfaces.clear();style.draw(new Canvas(),bg,root);
check(bg.surfaces.get(1).right==right.right,"slow mode ring outside field");
style.setCooldownProgress(0f);timer.setVisibility(View.GONE);
if(height==44){
 recordingPanel.setVisibility(View.VISIBLE);recordingPanel.setAlpha(1f);style.setRecordingPanels(recordingPanel,recordedPanel,true);
 bg.surfaces.clear();style.draw(new Canvas(),bg,root);
 check(bg.surfaces.size()==1&&bg.surfaces.get(0).left==left.left&&bg.surfaces.get(0).right==right.right,"voice recording must join both ends");
 recordingPanel.setVisibility(View.GONE);style.setRecordingPanels(recordingPanel,recordedPanel,false);
}
style.bindActions(false,null,null,null);
int shortHeader=NebulaChatStyle.headerWidth(w,dp(120));int longHeader=NebulaChatStyle.headerWidth(w,dp(1000));
check(shortHeader<=longHeader&&longHeader==w-dp(58)-dp(70),"dynamic header width");
check((w-shortHeader)/2>=dp(64)-1,"header collides with back/avatar");
style.restoreInsets();app.nebulagram.ui.NebulaExpressive.material=true;
style.prepare(host,editor,host.getWidth(),true);check(!style.isActive()&&!style.ownsRecordingIsland(),"Material restored an island");
app.nebulagram.ui.NebulaExpressive.material=false;
style.restoreInsets();NebulaAppearance.enabled=false;style.prepare(host,editor,host.getWidth(),true);style.layout(emoji,attach,null,ai,expand);
check(ai.getTop()==dp(1)&&expand.getTop()==dp(1),"accessory position not restored");
check(editParams.leftMargin==0&&editParams.rightMargin==dp(48),"media edit native margins not restored");
check(attach.getAlpha()==0&&attach.getScaleX()==.5f&&attach.getTranslationX()==dp(20),"native attachment style not restored");
check(params.leftMargin==dp(bot?97:50)&&params.rightMargin==dp(50),"input insets not restored");cases++;}
org.telegram.ui.ActionBar.ActionBar bar1=new org.telegram.ui.ActionBar.ActionBar(),bar2=new org.telegram.ui.ActionBar.ActionBar();
NebulaFolderTitleView collapsed1=new NebulaFolderTitleView(),collapsed2=new NebulaFolderTitleView();
org.telegram.messenger.MessagesController controller=new org.telegram.messenger.MessagesController();
for(int i=0;i<8;i++){org.telegram.messenger.MessagesController.DialogFilter filter=new org.telegram.messenger.MessagesController.DialogFilter();filter.standard=i==0;filter.name="Folder "+i+" 🇫🇮 😀";filter.title_noanimate=i%2==0;controller.filters.add(filter);}
NebulaAppearance.enabled=true;NebulaDialogsTitle.bind(bar1,collapsed1);NebulaDialogsTitle.bind(bar2,collapsed2);NebulaDialogsTitle.apply(bar2,controller,6,null);
for(int i:new int[]{0,1,2,3,4,5,6,7,6,4,2,0,-1,15}){NebulaDialogsTitle.apply(bar1,controller,i,null);
CharSequence expected=i>0&&i<8?controller.filters.get(i).name:"NebulaGram";
check(collapsed1.getText()==expected&&bar1.title.getText()==expected,"folder text/spans lost between collapsed and expanded header");
check(collapsed1.showStatus==(i<=0||i>=8),"premium status leaked into folder title");
check(collapsed2.getText()==controller.filters.get(6).name,"folder leaked into another ActionBar");
if(i>0&&i<8)check(collapsed1.cache==(controller.filters.get(i).title_noanimate?1:2),"folder animation preference lost");}
for(boolean glass:new boolean[]{false,true})for(boolean chats:new boolean[]{false,true}){
NebulaAppearance.homeGlass=glass;NebulaAppearance.chatsTitle=chats;NebulaDialogsTitle.apply(bar1,controller,0,null);
check(bar1.title.getText().equals(chats?"Чаты":"NebulaGram"),"Home label preference must be independent of glass");
NebulaDialogsTitle.apply(bar1,controller,6,null);
check(chats?bar1.title.getText().equals("Чаты"):bar1.title.getText()==controller.filters.get(6).name,"Chats preference must take precedence; disabling it retains the folder title");
}
NebulaAppearance.chatsTitle=false;NebulaDialogsTitle.apply(bar1,controller,0,null);
check(bar1.title.getText().equals("NebulaGram"),"Disabling Chats did not restore branding");
NebulaDialogsTitle.apply(bar1,controller,6,null);
check(bar1.title.getText()==controller.filters.get(6).name,"glass home title replaced a folder name");
System.out.println("14 folder bindings passed across two headers");
System.out.println(cases+" layout cases passed: 3 densities, 4 widths, empty/forward/multiline, bots; frost follows the centre only; independent recorded drawables; attachment retained; AI/expand fade/scale/translation; native state restored");}}
'''
}
for name, body in stubs.items():
    target = work / name
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text(body, encoding='utf-8')
sources = [str(work / name) for name in stubs]
overlay = root / 'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui'
sources += [str(overlay / name) for name in ['NebulaComposerStyle.java','NebulaAttachmentButton.java','NebulaChatStyle.java','NebulaHeaderSpring.java','NebulaDialogsTitle.java']]
out = work / 'classes'
out.mkdir(exist_ok=True)
subprocess.run(['javac','-encoding','UTF-8','-d',str(out),*sources],check=True)
subprocess.run(['java','-cp',str(out),'CheckChatLayout'],check=True)
