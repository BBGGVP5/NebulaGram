"""Exercise native emoji cache actualization, animated candidate priority and replay."""
from pathlib import Path
import os,subprocess,tempfile
root=Path(__file__).resolve().parents[1]
ui=root/'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui'
sources = {'android/content/Context.java': 'package android.content;public class Context {}',
 'android/graphics/Rect.java': 'package android.graphics;public class Rect {}',
 'android/os/Build.java': 'package android.os;public class Build {public static class VERSION {public static int '
                          'SDK_INT=37;}}',
 'android/util/TypedValue.java': 'package android.util;public class TypedValue {public static final int '
                                 'COMPLEX_UNIT_DIP=1;}',
 'android/view/Gravity.java': 'package android.view;public class Gravity {public static final int CENTER=17;}',
 'android/view/animation/LinearInterpolator.java': 'package android.view.animation;public class LinearInterpolator {}',
 'android/view/ViewTreeObserver.java': 'package android.view;import java.util.*;public class ViewTreeObserver {\n'
                                       'public interface OnScrollChangedListener {void onScrollChanged();}public final '
                                       'ArrayList<OnScrollChangedListener> observers=new ArrayList<>();\n'
                                       'public void addOnScrollChangedListener(OnScrollChangedListener '
                                       'x){observers.add(x);}public void '
                                       'removeOnScrollChangedListener(OnScrollChangedListener '
                                       'x){observers.remove(x);}\n'
                                       'public boolean isAlive(){return true;}public void scroll(){for(var x:new '
                                       'ArrayList<>(observers))x.onScrollChanged();}}',
 'android/view/View.java': 'package android.view;import java.util.*;public class View {\n'
                           'public static final int VISIBLE=0,INVISIBLE=4,GONE=8,IMPORTANT_FOR_ACCESSIBILITY_NO=2;\n'
                           'public boolean focus=true,viewport=true;public int visibility=0;public float '
                           'rotation,translation,scaleX=1,scaleY=1;\n'
                           'public final ViewTreeObserver tree=new ViewTreeObserver();public static final '
                           'ArrayList<Runnable> posts=new ArrayList<>();\n'
                           'public View(android.content.Context c){}public void setWillNotDraw(boolean b){}public int '
                           'invalidations;public void invalidate(){invalidations++;}public int getWidth(){return '
                           '112;}public int getHeight(){return 112;}protected void onDraw(android.graphics.Canvas '
                           'c){}public void draw(android.graphics.Canvas c){onDraw(c);}protected void onLayout(boolean '
                           'c,int l,int t,int r,int b){}public void layout(int l,int t,int r,int '
                           'b){onLayout(false,l,t,r,b);}public void setVisibility(int '
                           'n){visibility=n;onVisibilityChanged(this,n);}public int getVisibility(){return '
                           'visibility;}\n'
                           'public boolean isShown(){return visibility==0;}public boolean hasWindowFocus(){return '
                           'focus;}public boolean getGlobalVisibleRect(android.graphics.Rect r){return viewport;}\n'
                           'public void setImportantForAccessibility(int x){}public void setTranslationY(float '
                           'x){translation=x;}public void setRotation(float x){rotation=x;}\n'
                           'public void setScaleX(float x){scaleX=x;}public void setScaleY(float x){scaleY=x;}public '
                           'boolean post(Runnable r){posts.add(r);return true;}\n'
                           'public static void flush(){while(!posts.isEmpty())posts.remove(0).run();}public '
                           'ViewTreeObserver getViewTreeObserver(){return tree;}\n'
                           'public void onWindowFocusChanged(boolean x){focus=x;}protected void '
                           'onVisibilityChanged(View v,int n){}protected void onSizeChanged(int w,int h,int ow,int '
                           'oh){}\n'
                           'protected void onAttachedToWindow(){}protected void onDetachedFromWindow(){}public void '
                           'attach(){onAttachedToWindow();}public void detach(){onDetachedFromWindow();}\n'
                           '}',
 'android/widget/FrameLayout.java': 'package android.widget;import java.util.*;public class FrameLayout extends '
                                    'android.view.ViewGroup {\n'
                                    'public FrameLayout(android.content.Context c){super(c);}public void '
                                    'addView(android.view.View v,LayoutParams p){children.add(v);}\n'
                                    'public static class LayoutParams {public LayoutParams(int w,int h){}}}',
 'android/widget/TextView.java': 'package android.widget;public class TextView extends android.view.View {\n'
                                 'public TextView(android.content.Context c){super(c);}public void setGravity(int '
                                 'x){}public void setTextSize(int u,float x){}public void setTextColor(int c){}public '
                                 'void setIncludeFontPadding(boolean b){}\n'
                                 'public void setText(CharSequence t){}public Paint getPaint(){return new '
                                 'Paint();}public static class Paint {public Object getFontMetricsInt(){return '
                                 'null;}}}',
 'android/animation/ValueAnimator.java': 'package android.animation;import java.util.*;public class ValueAnimator {\n'
                                         'public static final int INFINITE=-1;public static boolean '
                                         'enabled=true;public static final ArrayList<ValueAnimator> running=new '
                                         'ArrayList<>();\n'
                                         'public interface Update {void update(ValueAnimator v);}public Update '
                                         'update;public float value;public static ValueAnimator ofFloat(float a,float '
                                         'b){return new ValueAnimator();}\n'
                                         'public static boolean areAnimatorsEnabled(){return enabled;}public void '
                                         'setDuration(long d){}public void setRepeatCount(int n){}public void '
                                         'setInterpolator(Object i){}\n'
                                         'public void addUpdateListener(Update u){update=u;}public void '
                                         'start(){running.add(this);}public void cancel(){running.remove(this);}public '
                                         'Object getAnimatedValue(){return value;}\n'
                                         'public void advance(float v){value=v;update.update(this);}}\n',
 'org/telegram/messenger/AndroidUtilities.java': 'package org.telegram.messenger;public class AndroidUtilities {public '
                                                 'static float dpf2(float v){return v;}public static int dp(int '
                                                 'v){return v;}public static int dp(float v){return Math.round(v);}}',
 'org/telegram/messenger/Emoji.java': 'package org.telegram.messenger;public class Emoji {\n'
                                      ' public static String requested;public static EmojiDrawable last;\n'
                                      ' public static class EmojiDrawable extends android.graphics.drawable.Drawable '
                                      '{public boolean fullSize=true,loaded;public void preload(){loaded=true;}}\n'
                                      ' public static android.graphics.drawable.Drawable getEmojiBigDrawable(String '
                                      'v){requested=v;if(v.equals("⚙️"))return null;return last=new EmojiDrawable();}}',
 'org/telegram/tgnet/TLRPC.java': 'package org.telegram.tgnet;import java.util.*;public class TLRPC {\n'
                                  ' public static class Document {public long id=10,size=100;public String '
                                  'mime_type="application/x-tgsticker",alt;}\n'
                                  ' public static class TL_messages_stickerSet {public ArrayList<Document> '
                                  'documents=new ArrayList<>();public ArrayList<org.telegram.tlgen.TLGen_StickerPack> packs=new '
                                  'ArrayList<>();}\n'
                                  ' public static class TL_inputStickerSetShortName {public String short_name;}}',
 'org/telegram/messenger/MediaDataController.java': 'package org.telegram.messenger;import '
                                                    'org.telegram.tgnet.TLRPC;public class MediaDataController {\n'
                                                    ' public static final int TYPE_EMOJI=4;public static '
                                                    'TLRPC.Document doc;public static TLRPC.TL_messages_stickerSet '
                                                    'pageSet;public static boolean loading;public static int '
                                                    'requests;\n'
                                                    ' public static final MediaDataController instance=new '
                                                    'MediaDataController();public static MediaDataController '
                                                    'getInstance(int a){return instance;}\n'
                                                    ' public TLRPC.Document getEmojiAnimatedSticker(String e){return '
                                                    'doc;}public void checkStickers(int t){}\n'
                                                    ' public TLRPC.TL_messages_stickerSet '
                                                    'getStickerSetByEmojiOrName(String name){return pageSet;}public '
                                                    'void loadStickersByEmojiOrName(String name,boolean emoji,boolean '
                                                    'cache){if(!cache||emoji)throw new AssertionError("native cache '
                                                    'actualization '
                                                    'required");if(pageSet==null&&!loading){requests++;loading=true;}}public '
                                                    'TLRPC.TL_messages_stickerSet getStickerSetByName(String '
                                                    'name){if(!name.equals("RestrictedEmoji"))throw new '
                                                    'AssertionError("wrong native page emoji set");return pageSet;}\n'
                                                    ' public TLRPC.TL_messages_stickerSet '
                                                    'getStickerSet(TLRPC.TL_inputStickerSetShortName set,Integer '
                                                    'hash,boolean '
                                                    'cache){if(pageSet==null&&!loading){requests++;loading=true;}return '
                                                    'pageSet;}}',
 'org/telegram/messenger/NotificationCenter.java': 'package org.telegram.messenger;import java.util.*;public class '
                                                   'NotificationCenter {\n'
                                                   'public static final int '
                                                   'stickersDidLoad=1,emojiLoaded=2,groupStickersDidLoad=3,diceStickersDidLoad=4;public '
                                                   'static final NotificationCenter instance=new '
                                                   'NotificationCenter();public ArrayList<NotificationCenterDelegate> '
                                                   'observers=new ArrayList<>();\n'
                                                   'public interface NotificationCenterDelegate {void '
                                                   'didReceivedNotification(int id,int a,Object...args);}public static '
                                                   'NotificationCenter getInstance(int a){return instance;}public '
                                                   'static final NotificationCenter global=new '
                                                   'NotificationCenter();public static NotificationCenter '
                                                   'getGlobalInstance(){return global;}\n'
                                                   'public void addObserver(NotificationCenterDelegate d,int '
                                                   'n){observers.add(d);}public void '
                                                   'removeObserver(NotificationCenterDelegate d,int '
                                                   'n){observers.remove(d);}\n'
                                                   'public void fire(){for(var d:new '
                                                   'ArrayList<>(observers))d.didReceivedNotification(stickersDidLoad,0);}}\n',
 'org/telegram/messenger/ImageReceiver.java': 'package org.telegram.messenger;import java.util.*;public class '
                                              'ImageReceiver {\n'
                                              'public static ArrayList<ImageReceiver> all=new '
                                              'ArrayList<>();public boolean '
                                              'attached,started,allow,allowLottie;public int '
                                              'repeat,binding,layer;public long boundId;public '
                                              'ImageReceiverDelegate delegate;public '
                                              'org.telegram.ui.Components.RLottieDrawable lottie;public Decoder '
                                              'video;\n'
                                              'public interface ImageReceiverDelegate {void '
                                              'didSetImage(ImageReceiver r,boolean set,boolean thumb,boolean '
                                              'cache);default void onAnimationReady(ImageReceiver r){}}\n'
                                              'public static class Decoder {public boolean bitmap;public int '
                                              'current=123,resets;public boolean hasBitmap(){return '
                                              'bitmap;}public void seekTo(long ms,boolean remove,boolean '
                                              'force){current=(int)ms;resets++;}}\n'
                                              'public ImageReceiver(android.view.View v){all.add(this);}public '
                                              'org.telegram.ui.Components.RLottieDrawable '
                                              'getLottieAnimation(){return lottie;}public Decoder '
                                              'getAnimation(){return video;}\n'
                                              'public void setImage(ImageLocation l,String f,Object tl,Object '
                                              'tf,Object t,long s,Object ext,Object p,int '
                                              'type){if(!attached)throw new AssertionError("bind while '
                                              'detached");binding++;boundId=((org.telegram.tgnet.TLRPC.Document)p).id;}\n'
                                              'public void setDelegate(ImageReceiverDelegate '
                                              'd){delegate=d;}public void setCurrentAccount(int a){}public void '
                                              'setUniqKeyPrefix(String s){}public void '
                                              'setAllowLoadingOnAttachedOnly(boolean b){}public void '
                                              'setAspectFit(boolean b){}\n'
                                              'public void setAutoRepeat(int n){repeat=n;}public void '
                                              'setAutoRepeatCount(int n){}public void '
                                              'setAllowDecodeSingleFrame(boolean b){}public void setLayerNum(int '
                                              'n){layer=n;}\n'
                                              'public void stopHeavyOperations(int '
                                              'level){if(attached&&layer<level)stopAnimation();}\n'
                                              'public void onAttachedToWindow(){attached=true;}public void '
                                              'onDetachedFromWindow(){attached=false;lottie=null;video=null;}\n'
                                              'public void setAllowStartAnimation(boolean b){allow=b;}public void '
                                              'setAllowStartLottieAnimation(boolean b){allowLottie=b;}public void '
                                              'startAnimation(){if(lottie==null)started=true;}public void '
                                              'stopAnimation(){started=false;}\n'
                                              'public void setImageCoords(int x,int y,int w,int h){}public void '
                                              'draw(android.graphics.Canvas '
                                              'c){if((lottie!=null&&lottie.bitmap||video!=null&&video.bitmap)&&delegate!=null)delegate.onAnimationReady(this);}\n'
                                              'public void '
                                              'thumbnail(){if(delegate!=null)delegate.didSetImage(this,true,true,false);}\n'
                                              'public void decode(boolean isVideo,boolean '
                                              'ready){if(isVideo){video=new '
                                              'Decoder();video.bitmap=ready;lottie=null;}else{lottie=new '
                                              'org.telegram.ui.Components.RLottieDrawable();lottie.owner=this;lottie.bitmap=ready;video=null;}if(delegate!=null)delegate.didSetImage(this,true,false,false);}\n'
                                              '}',
 'app/nebulagram/ui/NebulaGlass.java': 'package app.nebulagram.ui;public class NebulaGlass {public static boolean '
                                       'reduce;public static boolean reduced(){return reduce;}}',
 'CheckEmoji.java': 'import app.nebulagram.ui.*;import android.view.View;import '
                    'android.animation.ValueAnimator;import org.telegram.messenger.*;\n'
                    'public class CheckEmoji {\n'
                    'static void check(boolean x,String m){if(!x)throw new AssertionError(m);}static '
                    'ImageReceiver receiver(){return ImageReceiver.all.get(ImageReceiver.all.size()-1);}\n'
                    'public static void main(String[] args){\n'
                    'var emoji=new NebulaAnimatedEmoji(new '
                    'android.content.Context(),0,"🛡️",112);emoji.attach();View.flush();\n'
                    'var '
                    'shield=(android.widget.ImageView)emoji.children.get(0);check(shield.drawable==Emoji.last&&Emoji.last.loaded&&!Emoji.last.fullSize,"native '
                    'Telegram emoji artwork must be preloaded and use view bounds");\n'
                    'check(emoji.children.size()==1&&ValueAnimator.running.isEmpty(),"no system font fallback or '
                    'synthetic rocking animation");\n'
                    'check(NotificationCenter.global.observers.contains(emoji),"observe native emoji asset '
                    'loading");\n'
                    'int '
                    'paints=shield.invalidations;emoji.didReceivedNotification(NotificationCenter.emojiLoaded,-1);check(shield.invalidations==paints+1,"native '
                    'emoji load invalidates fallback");\n'
                    'MediaDataController.doc=new '
                    'org.telegram.tgnet.TLRPC.Document();NotificationCenter.instance.fire();var '
                    'first=receiver();\n'
                    'first.thumbnail();View.flush();check(shield.getVisibility()==View.VISIBLE,"thumbnail cannot '
                    'hide fallback");\n'
                    'first.decode(false,false);View.flush();check(shield.getVisibility()==View.VISIBLE,"decoder '
                    'without first bitmap must not blank icon");\n'
                    'first.lottie.bitmap=true;emoji.draw(new '
                    'android.graphics.Canvas());View.flush();check(shield.getVisibility()==View.GONE&&first.started,"first '
                    'frame replaces fallback");\n'
                    'check(ValueAnimator.running.isEmpty()&&first.repeat==1,"fallback stops while server emoji '
                    'loops");\n'
                    'emoji.onWindowFocusChanged(false);check(!first.started&&!first.allow,"lost focus stops '
                    'receiver");emoji.onWindowFocusChanged(true);check(first.started,"focus resumes receiver");\n'
                    'first.lottie.current=82;first.started=false;emoji.replay();check(first.lottie.current==0&&first.started,"resume '
                    'rewinds and directly restarts a stopped infinite Lottie");\n'
                    'int '
                    'resets=first.lottie.resets;emoji.tree.scroll();emoji.layout(0,0,112,112);check(first.lottie.resets==resets,"ordinary '
                    'layout/scroll must not continually rewind");\n'
                    'NebulaAnimatedEmoji.replayPage(emoji);check(first.lottie.resets==resets+1,"cached attached '
                    'page resume must replay without detach/focus/layout");\n'
                    'first.decode(false,false);emoji.detach();check(!first.attached&&first.lottie==null&&first.delegate==null,"detach '
                    'clears receiver and decoder exactly like Telegram");\n'
                    'check(NotificationCenter.instance.observers.isEmpty()&&NotificationCenter.global.observers.isEmpty()&&emoji.tree.observers.isEmpty(),"observers '
                    'released");\n'
                    'emoji.viewport=false;emoji.attach();var '
                    'second=receiver();check(second!=first&&second.binding==1,"same document must reload on page '
                    'reentry");View.flush();check(shield.getVisibility()==View.VISIBLE,"late old callback cannot '
                    'hide fresh fallback");\n'
                    'second.decode(false,true);View.flush();check(!second.started,"reattached offscreen view '
                    'stays stopped");\n'
                    'emoji.viewport=true;emoji.layout(0,0,112,112);check(second.started,"same-size layout '
                    'restarts reentered page");\n'
                    'second.decode(true,true);View.flush();check(shield.getVisibility()==View.GONE&&second.started,"video '
                    'emoji supported");\n'
                    'second.video.current=900;emoji.replay();check(second.video.current==0,"video replay returns '
                    'to the beginning");\n'
                    'NebulaGlass.reduce=true;emoji.tree.scroll();check(!second.started&&ValueAnimator.running.isEmpty(),"reduced '
                    'motion respected");NebulaGlass.reduce=false;\n'
                    'emoji.detach();check(!second.attached,"second attachment cleaned up");\n'
                    'MediaDataController.doc=null;var small=new NebulaAnimatedEmoji(new '
                    'android.content.Context(),0,"🤖",32);small.attach();View.flush();check(ValueAnimator.running.isEmpty(),"small '
                    'unsupported glyph stays quiet");small.detach();\n'
                    'var gear=new NebulaAnimatedEmoji(new '
                    'android.content.Context(),0,"⚙️",112);gear.attach();View.flush();check("⚙".equals(Emoji.requested)&&((android.widget.ImageView)gear.children.get(0)).drawable==Emoji.last,"General '
                    'gear uses Telegram artwork");gear.detach();\n'
                    'var link=new NebulaAnimatedEmoji(new '
                    'android.content.Context(),0,"🔗",112);link.attach();View.flush();\n'
                    'check(MediaDataController.requests==1,"native set requests must be deduplicated across large '
                    'heroes");\n'
                    'var set=new org.telegram.tgnet.TLRPC.TL_messages_stickerSet();var chain=new '
                    'org.telegram.tgnet.TLRPC.Document();chain.id=90;chain.alt="🔗";set.documents.add(chain);\n'
                    'var wheel=new '
                    'org.telegram.tgnet.TLRPC.Document();wheel.id=91;wheel.alt="⚙";set.documents.add(wheel);\n'
                    'var mapping=new org.telegram.tlgen.TLGen_StickerPack();mapping.emoticon="⚙️";var '
                    'still=new '
                    'org.telegram.tgnet.TLRPC.Document();still.id=92;still.alt="⚙️";still.mime_type="image/webp";set.documents.add(0,still);mapping.documents.add(92L);mapping.documents.add(91L);set.packs.add(mapping);\n'
                    'MediaDataController.pageSet=set;link.didReceivedNotification(NotificationCenter.diceStickersDidLoad,0);var '
                    'chainReceiver=receiver();check(chainReceiver.binding==1,"late RestrictedEmoji load upgrades '
                    'static link into native animation");\n'
                    'chainReceiver.decode(false,true);View.flush();check(chainReceiver.started&&link.children.get(0).getVisibility()==View.GONE,"chain '
                    'animation draws once a real frame is ready");\n'
                    'link.detach();link.attach();var '
                    'cached=receiver();check(cached!=chainReceiver&&MediaDataController.requests==1,"cached page '
                    'set does not refetch on '
                    'reentry");cached.decode(false,true);View.flush();check(cached.lottie.current==0&&cached.started,"cached '
                    'chain animation replays from frame zero");link.detach();\n'
                    'var settingsGear=new NebulaAnimatedEmoji(new '
                    'android.content.Context(),0,"⚙️",112);settingsGear.attach();var '
                    'gearReceiver=receiver();check(gearReceiver.binding==1&&gearReceiver.boundId==91,"selector-normalized '
                    'pack mapping resolves animated '
                    'gear");gearReceiver.decode(false,true);View.flush();check(gearReceiver.started&&settingsGear.children.get(0).getVisibility()==View.GONE,"gear '
                    'uses real animated document instead of null artwork");settingsGear.detach();\n'
                    'set.packs.clear();wheel.alt="⚙️⚙";var aliases=new NebulaAnimatedEmoji(new '
                    'android.content.Context(),0,"⚙️",88);aliases.attach();check(receiver().boundId==91,"native '
                    'custom emoji alternative codes must resolve the animated document");aliases.detach();\n'
                    'check(NotificationCenter.instance.observers.isEmpty()&&NotificationCenter.global.observers.isEmpty(),"all '
                    'set and image observers cleaned up");MediaDataController.pageSet=null;\n'
                    'var disabled=new NebulaAnimatedEmoji(new '
                    'android.content.Context(),0,"🛡️",112);ValueAnimator.enabled=false;disabled.attach();View.flush();check(ValueAnimator.running.isEmpty(),"system '
                    'animations disabled respected");disabled.detach();ValueAnimator.enabled=true;\n'
                    '\n'
                    '// The sheet transition pauses background decoders at layer 512. Dialog\n'
                    '// emoji must keep playing, including after reuse of a cached document.\n'
                    'MediaDataController.doc=new org.telegram.tgnet.TLRPC.Document();\n'
                    'MediaDataController.doc.id=401;MediaDataController.doc.mime_type="application/x-tgsticker";\n'
                    'var mascot=new app.nebulagram.ui.NebulaUpdateMascot(new android.content.Context());\n'
                    'var rocket=(NebulaAnimatedEmoji)mascot.children.get(0);\n'
                    'for(boolean video:new boolean[]{false,true}) {\n'
                    ' rocket.viewport=false;rocket.attach();var r=receiver();r.decode(video,false);View.flush();\n'
                    ' check(!r.started,"decoder waits while dialog ancestors are not laid out");\n'
                    ' rocket.viewport=true;rocket.draw(new android.graphics.Canvas());View.flush();\n'
                    ' check(r.started,"update rocket starts after decoding");\n'
                    ' r.stopHeavyOperations(512);\n'
                    ' check(r.started,"update rocket must not be paused with the chat under its sheet");\n'
                    ' rocket.onWindowFocusChanged(false);check(!r.started,"dialog emoji pauses without focus");\n'
                    ' rocket.onWindowFocusChanged(true);check(r.started,"dialog emoji resumes with focus");\n'
                    ' rocket.detach();check(!r.started&&!r.attached,"dialog decoder released on close");\n'
                    '}\n'
                    'System.out.println("Settings emoji: detach cache clearing/reentry, first decoded bitmap, '
                    'stale callbacks, Telegram artwork and explicit replay, video, focus, viewport and reduced '
                    'motion passed");}}\n',
 'android/graphics/Canvas.java': 'package android.graphics;public class Canvas {public int save(){return 1;}public '
                                 'void restoreToCount(int s){}public void clipRect(int l,int t,int r,int b){}}',
 'android/widget/ImageView.java': 'package android.widget;public class ImageView extends android.view.View {public '
                                  'android.graphics.drawable.Drawable drawable;public '
                                  'ImageView(android.content.Context c){super(c);}public void '
                                  'setImageDrawable(android.graphics.drawable.Drawable d){drawable=d;}public void '
                                  'setScaleType(Object t){}public static class ScaleType {public static final Object '
                                  'FIT_CENTER=new Object();}public void setPadding(int l,int t,int r,int b){}}',
 'org/telegram/messenger/ImageLocation.java': 'package org.telegram.messenger;public class ImageLocation {public '
                                              'static ImageLocation getForDocument(org.telegram.tgnet.TLRPC.Document '
                                              'd){return new ImageLocation();}}',
 'org/telegram/messenger/ImageLoader.java': 'package org.telegram.messenger;public class ImageLoader {public static '
                                            'final String AUTOPLAY_FILTER="autoplay";}',
 'android/view/ViewGroup.java': 'package android.view;import java.util.*;public class ViewGroup extends View {\n'
                                ' public ArrayList<View> children=new ArrayList<>();public '
                                'ViewGroup(android.content.Context c){super(c);}\n'
                                ' public int getChildCount(){return children.size();}public View getChildAt(int '
                                'i){return children.get(i);}}',
 'org/telegram/ui/Components/RLottieDrawable.java': 'package org.telegram.ui.Components;public class RLottieDrawable '
                                                    '{\n'
                                                    ' public org.telegram.messenger.ImageReceiver owner;public boolean '
                                                    'bitmap;public int current=37,resets,starts,repeat=1;\n'
                                                    ' public boolean hasBitmap(){return bitmap;}public void '
                                                    'setAutoRepeat(int n){repeat=n;}public void setAutoRepeatCount(int '
                                                    'n){}\n'
                                                    ' public void setCurrentFrame(int f,boolean async,boolean '
                                                    'reset){current=f;resets++;}\n'
                                                    ' public void '
                                                    'start(){starts++;if(owner!=null)owner.started=true;}}',
 'android/graphics/drawable/Drawable.java': 'package android.graphics.drawable;public class Drawable {}',
 'org/telegram/messenger/MessageObject.java': 'package org.telegram.messenger;public class MessageObject {public '
                                              'static String '
                                              'findAnimatedEmojiEmoticon(org.telegram.tgnet.TLRPC.Document d,String '
                                              'fallback){return d.alt;}}'}
# Simulate an ancestor-only window translation with the child's display list cached.
sources['android/view/ViewTreeObserver.java'] = sources['android/view/ViewTreeObserver.java'].replace(
    'public interface OnScrollChangedListener',
    'public interface OnPreDrawListener {boolean onPreDraw();}'
    'public final ArrayList<OnPreDrawListener> preDraw=new ArrayList<>();'
    'public void addOnPreDrawListener(OnPreDrawListener x){preDraw.add(x);}'
    'public void removeOnPreDrawListener(OnPreDrawListener x){preDraw.remove(x);}'
    'public void preDraw(){for(var x:new ArrayList<>(preDraw))if(!x.onPreDraw())throw new AssertionError();}'
    'public interface OnScrollChangedListener')
sources['CheckEmoji.java'] = sources['CheckEmoji.java'].replace(
    'rocket.viewport=true;rocket.draw(new android.graphics.Canvas());View.flush();',
    'rocket.viewport=true;rocket.tree.preDraw();View.flush();'
    'check(r.started,"ancestor-only translation starts the cached child animation without onDraw/layout");'
    'int invalidations=rocket.invalidations;rocket.tree.preDraw();'
    'check(invalidations==rocket.invalidations,"unchanged visibility must not invalidate every pre-draw");')
sources['CheckEmoji.java'] = sources['CheckEmoji.java'].replace(
    'rocket.detach();check(!r.started&&!r.attached,',
    'rocket.viewport=false;rocket.tree.preDraw();check(!r.started,"offscreen sheet pauses decoder");'
    'rocket.viewport=true;rocket.tree.preDraw();check(r.started,"return to viewport resumes decoder");'
    'rocket.detach();check(rocket.tree.preDraw.isEmpty(),"pre-draw listener detached");check(!r.started&&!r.attached,')
sources['org/telegram/messenger/UserConfig.java'] = 'package org.telegram.messenger;public class UserConfig {public static int selectedAccount;}'
sources['org/telegram/ui/Components/RLottieDrawable.java'] = sources['org/telegram/ui/Components/RLottieDrawable.java'].replace('public boolean hasBitmap()', 'public int getFramesCount(){return 90;}public boolean hasBitmap()')
sources['org/telegram/messenger/AndroidUtilities.java'] = sources['org/telegram/messenger/AndroidUtilities.java'].replace('public static float dpf2', 'public static void runOnUIThread(Runnable r){android.view.View.posts.add(r);}public static float dpf2')
sources['org/telegram/tlgen/TLGen_StickerPack.java'] = 'package org.telegram.tlgen;import java.util.*;public class TLGen_StickerPack {public String emoticon;public ArrayList<Long> documents=new ArrayList<>();}'
sources['org/telegram/tlgen/TLMethod_messages_searchCustomEmoji.java'] = 'package org.telegram.tlgen;public class TLMethod_messages_searchCustomEmoji {public String emoticon;public long hash;}'
sources['org/telegram/tlgen/TLGen_EmojiList_emojiList.java'] = 'package org.telegram.tlgen;public class TLGen_EmojiList_emojiList {public java.util.ArrayList<Long> document_id=new java.util.ArrayList<>();}'
sources['org/telegram/tgnet/TLRPC.java'] = sources['org/telegram/tgnet/TLRPC.java'].replace('public static class Document', '''public static class TL_messages_searchStickers {public boolean emojis;public String q,emoticon;public int limit;}
 public static class TL_messages_foundStickers {public java.util.ArrayList<Document> stickers=new java.util.ArrayList<>();}
 public static class Document''')
sources['org/telegram/tgnet/ConnectionsManager.java'] = '''package org.telegram.tgnet;
public class ConnectionsManager {
 public interface Callback {void result(Object response,Object error);}
 public static int requests,cancelled;public static Callback callback;
 public static ConnectionsManager getInstance(int account){return new ConnectionsManager();}
 public int sendRequest(TLRPC.TL_messages_searchStickers request,Callback cb){throw new AssertionError("Shield emoji-only search must use searchCustomEmoji, not an empty keyword query");}
 public int sendRequest(org.telegram.tlgen.TLMethod_messages_searchCustomEmoji request,Callback cb){
  if(!"🛡️".equals(request.emoticon)||request.hash!=0)throw new AssertionError("Wrong shield custom emoji query");
  requests++;callback=cb;return requests;
 }
 public void cancelRequest(int id,boolean notify){cancelled++;}
}'''
sources['org/telegram/ui/Components/AnimatedEmojiDrawable.java'] = '''package org.telegram.ui.Components;
import java.util.*;import org.telegram.tgnet.TLRPC;
public class AnimatedEmojiDrawable {
 public interface ReceivedDocument {void run(TLRPC.Document document);}
 public static final Map<Long,TLRPC.Document> documents=new HashMap<>();public static int fetched;
 public static class EmojiDocumentFetcher {
  public void fetchDocument(long id,ReceivedDocument callback){fetched++;android.view.View.posts.add(()->callback.run(documents.get(id)));}
 }
 public static EmojiDocumentFetcher getDocumentFetcher(int account){return new EmojiDocumentFetcher();}
}'''
sources['android/util/Log.java'] = 'package android.util;public class Log {public static int d(String tag,String message){return 0;}}'
# Delayed Telegram results must select a real animation and respect attachment/account ownership.
code = '''{ MediaDataController.pageSet=null;MediaDataController.doc=null;
 var searched=new NebulaAnimatedEmoji(new android.content.Context(),17,"🛡️",88);searched.attach();
 var cb=org.telegram.tgnet.ConnectionsManager.callback;
 var results=new org.telegram.tlgen.TLGen_EmojiList_emojiList();
 var staticShield=new org.telegram.tgnet.TLRPC.Document();staticShield.id=101;staticShield.alt="🛡️";staticShield.mime_type="image/webp";results.document_id.add(staticShield.id);org.telegram.ui.Components.AnimatedEmojiDrawable.documents.put(staticShield.id,staticShield);
 var wrong=new org.telegram.tgnet.TLRPC.Document();wrong.id=102;wrong.alt="🚀";results.document_id.add(wrong.id);org.telegram.ui.Components.AnimatedEmojiDrawable.documents.put(wrong.id,wrong);
 var animatedShield=new org.telegram.tgnet.TLRPC.Document();animatedShield.id=103;animatedShield.alt="🛡️";results.document_id.add(animatedShield.id);org.telegram.ui.Components.AnimatedEmojiDrawable.documents.put(animatedShield.id,animatedShield);
 cb.result(results,null);View.flush();check(receiver().boundId==103,"shield uses animated search document, skipping static and unrelated results");
 receiver().decode(false,true);View.flush();check(receiver().started,"searched shield decoder loops");searched.detach();
 int searches=org.telegram.tgnet.ConnectionsManager.requests;searched.attach();check(org.telegram.tgnet.ConnectionsManager.requests==searches,"account-scoped shield cache used on reentry");searched.detach();
 var stale=new NebulaAnimatedEmoji(new android.content.Context(),18,"🛡️",88);stale.attach();var late=org.telegram.tgnet.ConnectionsManager.callback;stale.detach();
 check(org.telegram.tgnet.ConnectionsManager.cancelled>0,"detaching cancels native search");int count=ImageReceiver.all.size();late.result(results,null);View.flush();
 check(ImageReceiver.all.size()==count,"detached result cannot bind receiver or populate another account");
 var changed=new NebulaAnimatedEmoji(new android.content.Context(),19,"🛡️",88);changed.attach();late=org.telegram.tgnet.ConnectionsManager.callback;changed.setEmoji("🚀");late.result(results,null);View.flush();
 check(ImageReceiver.all.size()==count,"changed emoji ignores stale shield result");changed.detach(); }
 '''
sources['CheckEmoji.java'] = sources['CheckEmoji.java'].replace('System.out.println(', code + 'System.out.println(', 1)
# A page hero at 72/88dp used to hit ImageLoader's <=90dp half-rate and
# 160px rules. Inspect the actual receiver binding, preserving compact icons.
sources['org/telegram/messenger/ImageReceiver.java'] = sources['org/telegram/messenger/ImageReceiver.java'].replace(
    'public long boundId;', 'public String filter;public long boundId;').replace(
    'binding++;boundId=', 'filter=f;binding++;boundId=')
code = '''
 { MediaDataController.doc=new org.telegram.tgnet.TLRPC.Document();
   for(int size:new int[]{72,88,112}) {
    var hero=new NebulaAnimatedEmoji(new android.content.Context(),0,"🚀",size);hero.attach();
    check(receiver().filter.equals(size+"_"+size+"_pcache_nolimit"),"large TGS must keep source frame rate and use native bitmap cache: "+size);
    hero.detach();
   }
   var compact=new NebulaAnimatedEmoji(new android.content.Context(),0,"🚀",48);compact.attach();
   check(receiver().filter.equals("48_48"),"compact TGS retains native performance limit");compact.detach();
   MediaDataController.doc.mime_type="video/webm";
   var videoHero=new NebulaAnimatedEmoji(new android.content.Context(),0,"🚀",88);videoHero.attach();
   check(receiver().filter.equals("88_88_"+ImageLoader.AUTOPLAY_FILTER),"WebM retains native autoplay without Lottie bitmap cache");videoHero.detach();
 }
 '''
sources['CheckEmoji.java'] = sources['CheckEmoji.java'].replace('System.out.println(', code + 'System.out.println(', 1)
with tempfile.TemporaryDirectory(prefix='nebula-emoji-') as temp:
 tree=Path(temp)
 for name,text in sources.items():
  f=tree/name;f.parent.mkdir(parents=True,exist_ok=True);f.write_text(text,encoding='utf-8')
 javac=Path(os.environ['JAVA_HOME'])/'bin/javac';java=Path(os.environ['JAVA_HOME'])/'bin/java'
 subprocess.run([str(javac),'-encoding','UTF-8','-d',str(tree),str(ui/'NebulaAnimatedEmoji.java'),str(ui/'NebulaUpdateMascot.java'),*map(str,tree.rglob('*.java'))],check=True)
 subprocess.run([str(java),'-cp',str(tree),'CheckEmoji'],check=True)
