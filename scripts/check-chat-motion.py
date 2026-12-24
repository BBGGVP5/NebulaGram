"""Exercise the actual Android edit classifier, first attach frame and delete gates."""
from pathlib import Path
import subprocess
import sys
import tempfile

root = Path(__file__).resolve().parents[1]
src = root / 'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui'
ui = Path(sys.argv[1]) / 'TMessagesProj/src/main/java/org/telegram/ui'
typing = (src / 'NebulaTypingEffect.java').read_text(encoding='utf-8')
deletion = (src / 'NebulaDeleteEffect.java').read_text(encoding='utf-8')
motion = (src / 'NebulaDeleteMotion.java').read_text(encoding='utf-8')
controls = (src / 'NebulaFeatureControls.java').read_text(encoding='utf-8')
tray = (ui / 'Components/ChatAttachAlert.java').read_text(encoding='utf-8')
chat = (ui / 'ChatActivity.java').read_text(encoding='utf-8')
animator = (ui / 'recyclerview/ChatListItemAnimator.java').read_text(encoding='utf-8')
composer = (ui / 'Components/ChatActivityEnterView.java').read_text(encoding='utf-8')


def method(text, signature):
    start = text.index(signature)
    end = text.index('{', start) + 1
    depth = 1
    while depth:
        depth += (text[end] == '{') - (text[end] == '}')
        end += 1
    return text[start:end].replace('app.nebulagram.ui.', '')


assert composer.count('NebulaTypingEffect.attach(messageEditText)') == 1
assert 'attach(preview);' in typing
assert 'effect.pending.addOnPreDrawListener(effect)' in typing
assert 'field.postOnAnimation(effect.start)' not in typing
assert 'sensitive(field)' in method(typing, 'private void play()')
assert 'wasComposing || composing(field, start, count)' in typing
assert 'singleEdit(start, before, count, a, b, effect.composing)' in typing
assert 'if (!accentOnly)' in typing and 'masked.removeSpan(mask)' in typing
assert 'NebulaDeleteEffect.enabled()' in method(chat, 'public void notifyItemRemoved(int position, boolean thanos)')
assert 'p.getBoolean("typing_sparks", true)' in typing
assert 'toggle(card, "typing_sparks", text("Частицы при вводе", "Particles while typing"), true)' in typing
assert 'NebulaDeleteEffect.enabled()' in method(chat, 'private void processDeletedMessages(ArrayList<Integer> markAsDeletedMessages, long channelId, boolean sent, boolean thanos)')
assert 'NebulaDeleteEffect.dust(' in method(chat, 'public ThanosEffect getChatThanosEffect()')
assert 'removeChatRows(true)' in method(animator, 'private void runMessageEnterTransition(')
assert 'removeChatRows(false)' in method(animator, 'private void runAlphaEnterTransition(')
assert 'NebulaDeleteEffect.options()' in controls and 'preview.refresh(true)' in controls
assert 'label(NONE), label(DUST), label(DISSOLVE), label(COLLAPSE)' in deletion
assert 'requested && !supportsThanos && dustBudget > 0' in animator
assert 'if (thanosEffect != null)' in method(animator, 'protected void animateRemoveImpl(')
assert 'if (thanosEffect == null)' in method(animator, 'private void animateRemoveGroupImpl(')
assert 'getSheetBackgroundHole(), useTray ? nebulaSheetSurface : null' in tray
assert 'currentAttachLayout = photoLayout;' in tray
assert 'onCurrentLayoutAnimatorChanged();' in method(tray, 'public void show()')
assert 'updateSheetBackgroundHole();' in tray
draw_decision = next(line.strip() for line in tray.splitlines() if 'final boolean useTray =' in line)

harness = '''
import java.util.*;
class ChatBase { void endAnimation(Object v) {} }
class ChatMotion extends ChatBase {
    static int checks;
    static void expect(boolean v) { checks++; if (!v) throw new AssertionError("case " + checks); }
    static class NebulaShapeProgress { static boolean reduce; static boolean reducedMotion() { return reduce; } }
    static class Prefs {
        Boolean override;
        boolean getBoolean(String k, boolean fallback) { return override == null ? fallback : override; }
    }
    static final Prefs preference = new Prefs();
    static Prefs prefs() { return preference; }
    static class NebulaDeleteEffect {
''' + deletion[deletion.index('public static final int NONE'):deletion.index('private NebulaDeleteEffect()')] + '''
        static int value;
        static int style() { return normalize(value); }
''' + method(deletion, 'static int normalize(') + method(deletion, 'public static boolean fallback(') + \
    method(deletion, 'public static boolean enabled()') + method(deletion, 'public static boolean dust(') + '''
    }
    static class LiteMode { static int FLAG_CHAT_THANOS; static boolean isEnabled(int f) {return false;} }
    static class ThanosEffect { static boolean gpu; static boolean supports() {return gpu;} void cancel(View v){} }
    static class View {
        static final int VISIBLE=0;
        float tx,ty,alpha=1,sx=1,sy=1;View parent;
        int getVisibility(){return VISIBLE;} void setVisibility(int v){} float getX(){return 0;} float getY(){return 50;}
        int getScrollX(){return 0;} int getScrollY(){return 0;} Object getParent(){return parent;} Object getContext(){return null;}
        boolean isShown(){return true;} boolean isAttachedToWindow(){return true;} float getAlpha(){return alpha;}
        void setAlpha(float v){alpha=v;} void setScaleX(float v){sx=v;} void setScaleY(float v){sy=v;}
        float getScaleX(){return sx;} float getScaleY(){return sy;} float getPivotX(){return 200;} float getPivotY(){return 33;}
        float getTranslationX(){return tx;} float getTranslationY(){return ty;}
        void setTranslationX(float v){tx=v;} void setTranslationY(float v){ty=v;}
        int getWidth(){return 400;} int getHeight(){return 700;} void invalidate(){}
    }
    static class NebulaBinFlight { static ValueAnimator create(View v,float x,float y){return ValueAnimator.ofFloat(0,1);} }
    static class NebulaTheme {static NebulaTheme of(Object o){return new NebulaTheme();} int primary(){return 1;}}
    static class NebulaParticleBurst {
        static int clouds;
        NebulaParticleBurst(View v){}
        boolean bubble(float l,float t,float r,float b,int c){clouds++;return true;}
    }
    static class AnimatorListenerAdapter {public void onAnimationEnd(Animator a){}}
    static class Animator {
        ArrayList<AnimatorListenerAdapter> listeners=new ArrayList<>();
        void addListener(AnimatorListenerAdapter l){listeners.add(l);}
        void start(){} void cancel(){end();} void end(){for(AnimatorListenerAdapter l:listeners)l.onAnimationEnd(this);}
    }
    static class ValueAnimator extends Animator {
        interface Update {void frame(ValueAnimator a);}
        float fraction;
        Update update;
        static ValueAnimator ofFloat(float a,float b){return new ValueAnimator();}
        void setDuration(int d){expect(d>180&&d<500);} void setInterpolator(LinearInterpolator i){}
        float getAnimatedFraction(){return fraction;} void addUpdateListener(Update u){update=u;}
        void step(float f){fraction=f;update.frame(this);}
    }
    static float dpf2(float x){return x*2f;}
    static class LinearInterpolator {}
    static class MessageObject {
        static class GroupedMessages {ArrayList<MessageObject> messages=new ArrayList<>();}
        long groupId; boolean deletedByThanos; long getGroupId(){return groupId;}
    }
    static class ChatMessageCell extends View {
        MessageObject msg=new MessageObject();
        MessageObject.GroupedMessages album;
        ChatMessageCell(){parent=new View();}
        MessageObject getMessageObject(){return msg;}
        MessageObject.GroupedMessages getCurrentMessagesGroup(){return album;}
        int getBackgroundDrawableLeft(){return 260;} int getBackgroundDrawableRight(){return 380;}
        int getBackgroundDrawableTop(){return 16;} int getBackgroundDrawableBottom(){return 76;}
    }
    static class RecyclerView {
        void stopScroll(){}
        static class ViewHolder {View itemView; ViewHolder(View v){itemView=v;}}
    }
    static class LongSparseArray<T> extends LinkedHashMap<Long,T> {
        T valueAt(int i){return new ArrayList<T>(values()).get(i);}
    }
    interface Link<T> {T run();}
    final Link<Boolean> supportsThanosEffectContainer=this::supportsThanosEffect;
    final Link<ThanosEffect> getThanosEffectContainer=ThanosEffect::new;
    final RecyclerView recyclerListView=new RecyclerView();
    final Set<View> thanosViews=new HashSet<>();
    final HashMap<RecyclerView.ViewHolder,Animator> animators=new HashMap<>();
    final ArrayList<RecyclerView.ViewHolder> mRemoveAnimations=new ArrayList<>(), mPendingRemovals=new ArrayList<>(), toBeSnapped=new ArrayList<>();
    int start,finish,done,regular,gpuRows,gpuGroups;
    void dispatchRemoveStarting(RecyclerView.ViewHolder holder){start++;}
    void dispatchRemoveFinished(RecyclerView.ViewHolder holder){finish++;}
    void dispatchFinishedWhenDone(){done++;}
    void restoreTransitionParams(View v){}
    void animateRemoveGroupImpl(ArrayList<RecyclerView.ViewHolder> group){gpuGroups++;}
    void animateRemoveImpl(RecyclerView.ViewHolder v){regular++;}
    void animateRemoveImpl(RecyclerView.ViewHolder v,boolean dust){if(dust)gpuRows++;else regular++;}
''' + motion[motion.index('public final class NebulaDeleteMotion'):].replace('public final class', 'static final class') + \
    method(animator, 'private boolean removeChatRows(') + method(animator, 'private boolean animateNebulaRemoval(') + \
    method(animator, 'public void prepareThanos(') + method(animator, 'public void endAnimation(RecyclerView.ViewHolder item)') + '''
    static class AttachAlertLayout extends View {
        boolean custom, simple=true;
        boolean usesSimpleHeader(){return simple;} boolean hasCustomBackground(){return custom;}
    }
    static class ChatAttachAlertBotWebViewLayout extends AttachAlertLayout {}
    static class RecyclerListView extends View {boolean hasActiveEdgeEffects(){return false;}}
    static class ChatAttachAlertPhotoLayout extends AttachAlertLayout {
        RecyclerListView gridView=new RecyclerListView();
        boolean canGridDrawBackground(){return true;}
    }
    static class AttachSheetMetrics {boolean backgroundOpaque=true, switching; float sheetTop=64;}
    static class AttachSheetChrome {static int CORNER_EXTENT_DP=25;}
    static class Surface {boolean ready; boolean isReady(){return ready;}}
    static class NebulaMenuStyle {static boolean on=true; static boolean enabled(){return on;}}
    static class RectF {
        float top;
        void set(float l, float t, float r, float b){top=t;}
        void set(RectF other){top=other.top;}
        boolean isEmpty(){return false;}
    }
    static int dp(int x){return x;}
    final View containerView = new View();
    final ChatAttachAlertPhotoLayout photoLayout = new ChatAttachAlertPhotoLayout();
    final AttachAlertLayout photoPreviewLayout = new AttachAlertLayout();
    final AttachSheetMetrics sheetMetrics = new AttachSheetMetrics();
    final RectF sheetBackgroundHoleNext = new RectF(), sheetBackgroundHole = new RectF();
    AttachAlertLayout currentAttachLayout = photoLayout, nextAttachLayout;
    boolean forceDarkTheme, inBubbleMode, sheetBackgroundHoleActive;
    Surface nebulaSheetSurface = new Surface();
    float gridBackgroundTop = Float.NaN;
''' + method(typing, 'private static boolean enabled()') + method(typing, 'static boolean singleEdit(') + \
    method(chat, 'public boolean supportsThanosEffect()') + method(tray, 'private boolean usesNebulaTray(') + \
    method(tray, 'private boolean wantsNebulaTray()') + method(tray, 'public boolean hasNebulaSheetGlass()') + \
    method(tray, 'private void updateSheetBackgroundHole()') + '''
    boolean drawDecision() { ''' + draw_decision + ''' return useTray; }
    static boolean near(float x,float y){return Math.abs(x-y)<.001f;}
    void verifyRemoval(boolean bottom, boolean marked, boolean gpu, boolean reduce, int id, boolean grouped) {
        NebulaDeleteEffect.value=id;ThanosEffect.gpu=gpu;NebulaShapeProgress.reduce=reduce;
        NebulaParticleBurst.clouds=start=finish=done=regular=gpuRows=gpuGroups=0;
        MessageObject.GroupedMessages album=grouped?new MessageObject.GroupedMessages():null;
        for(int i=0;i<2;i++){
            ChatMessageCell c=new ChatMessageCell();c.tx=12;c.ty=15;c.sx=.75f;c.sy=.95f;c.alpha=.85f;
            RecyclerView.ViewHolder h=new RecyclerView.ViewHolder(c);
            if(grouped){c.album=album;c.msg.groupId=7;album.messages.add(c.msg);}
            mPendingRemovals.add(h);
            if(marked && NebulaDeleteEffect.enabled()){prepareThanos(h);prepareThanos(h);}
        }
        boolean nativeDust=marked&&!reduce&&gpu&&id==1;
        boolean lightweight=marked&&!reduce&&!gpu&&id==1;
        boolean custom=marked&&!reduce&&id>=2;
        expect(removeChatRows(bottom)==nativeDust);
        expect(toBeSnapped.isEmpty());
        expect(NebulaParticleBurst.clouds==(lightweight?2:0));
        expect(gpuGroups==(nativeDust&&grouped?1:0));expect(gpuRows==(nativeDust&&!grouped?2:0));
        expect(start==(custom?2:0));expect(regular==(nativeDust||custom?0:2));
        if(custom) {
            for(int i=0;i<2;i++){
                RecyclerView.ViewHolder holder=mPendingRemovals.get(i);
                View c=holder.itemView;
                ValueAnimator a=(ValueAnimator)animators.get(holder);
                expect(a!=null);
                float lastAlpha=c.alpha;
                for(int s=0;s<=(i==0?10:4);s++){
                    a.step(s/10f);expect(c.alpha>=0 && c.alpha<=lastAlpha);
                    if(s>0)expect(c.alpha<lastAlpha);
                    lastAlpha=c.alpha;
                    if(id==2){
                        expect(c.sx==.75f && c.sy==.95f && c.tx==12);
                        if(s>0)expect(c.ty<15);
                    }else{
                        expect(near(c.tx+(320-c.getPivotX())*c.sx,12+(320-c.getPivotX())*.75f));
                        expect(near(c.ty+(46-c.getPivotY())*c.sy,15+(46-c.getPivotY())*.95f));
                        if(s>0)expect(c.sx<.75f && c.sy<.95f);
                    }
                }
                if(i==0){expect(c.alpha==0);a.end();}else endAnimation(holder);
                expect(c.alpha==.85f&&c.tx==12&&c.ty==15&&c.sx==.75f&&c.sy==.95f);
                endAnimation(holder);expect(done==i+1&&finish==i+1);
            }
        }
        expect(mRemoveAnimations.isEmpty()&&animators.isEmpty());
        mPendingRemovals.clear();
    }
    void test() {
        expect(enabled()); preference.override=false; expect(!enabled()); preference.override=true;
        NebulaShapeProgress.reduce=true; expect(!enabled()); NebulaShapeProgress.reduce=false;
        for(int i=0;i<100;i++){
            // Typed insertion, backspace, forward-delete, paste, selection replacement.
            expect(singleEdit(i,0,1,i,i,false));
            expect(singleEdit(i,1,0,i+1,i+1,false));
            expect(singleEdit(i,1,0,i,i,false));
            expect(!singleEdit(i,0,i+2,i,i,true));
            expect(!singleEdit(i,1,2,i,i+1,true));
            expect(!singleEdit(i,2,1,i+2,i,true));
            expect(!singleEdit(i,1,1,i+1,i+1,true));
            // A composing word grows or shrinks by one regardless of its total length.
            expect(singleEdit(5,i+1,i+2,i+6,i+6,true));
            expect(singleEdit(5,i+2,i+1,i+7,i+7,true));
            expect(!singleEdit(5,i+1,i+2,i+6,i+6,false));
        }
        for(boolean gpu : new boolean[]{true,false}) for(boolean reduce : new boolean[]{true,false})
        for(int style=0;style<4;style++){
            ThanosEffect.gpu=gpu; NebulaShapeProgress.reduce=reduce; NebulaDeleteEffect.value=style;
            expect(supportsThanosEffect()==(gpu && !reduce && style==1));
            expect(NebulaDeleteEffect.enabled()==(!reduce && style!=0));
            expect(NebulaDeleteEffect.dust(true)==(!reduce && style==1));
            for(int mode=0;mode<8;mode++) verifyRemoval((mode&1)!=0,(mode&2)!=0,gpu,reduce,style,(mode&4)!=0);
        }
        expect(NebulaDeleteEffect.normalize(-1)==1&&NebulaDeleteEffect.normalize(4)==4&&NebulaDeleteEffect.normalize(5)==1);
        NebulaDeleteEffect.value=4;NebulaShapeProgress.reduce=false;
        expect(!NebulaDeleteEffect.dust(true)&&NebulaDeleteEffect.enabled()&&NebulaDeleteMotion.forCell(new ChatMessageCell())!=null);
        // First pre-draw can precede capture. Do not let the opaque gallery fill
        // take over the sheet on that frame or while switching to the first tab.
        updateSheetBackgroundHole();
        expect(wantsNebulaTray() && !sheetBackgroundHoleActive && !drawDecision());
        nebulaSheetSurface.ready=true;
        expect(drawDecision() && !sheetBackgroundHoleActive);
        nextAttachLayout=new AttachAlertLayout();
        updateSheetBackgroundHole();expect(drawDecision() && !sheetBackgroundHoleActive);
        currentAttachLayout=nextAttachLayout;nextAttachLayout=null;
        updateSheetBackgroundHole();expect(drawDecision() && !sheetBackgroundHoleActive);
        currentAttachLayout.custom=true;expect(!drawDecision());
        currentAttachLayout=new ChatAttachAlertBotWebViewLayout();expect(!drawDecision());
        currentAttachLayout=photoPreviewLayout; expect(!drawDecision());
        currentAttachLayout=photoLayout; inBubbleMode=true;expect(!drawDecision());
        inBubbleMode=false;forceDarkTheme=true;expect(!drawDecision());forceDarkTheme=false;
        NebulaMenuStyle.on=false;updateSheetBackgroundHole();expect(!drawDecision() && sheetBackgroundHoleActive);
        NebulaMenuStyle.on=true;updateSheetBackgroundHole();expect(drawDecision() && !sheetBackgroundHoleActive);
        nebulaSheetSurface=null;updateSheetBackgroundHole();expect(!drawDecision() && sheetBackgroundHoleActive);
        System.out.println("PASS: "+checks+" edit, IME, deletion dispatcher, effect transform and first-frame tray checks");
    }
    public static void main(String[] args) {new ChatMotion().test();}
}
'''
with tempfile.TemporaryDirectory(prefix='ng-chat-motion-') as td:
    source = Path(td) / 'ChatMotion.java'
    source.write_text(harness, encoding='utf-8')
    subprocess.run(['javac', '-encoding', 'UTF-8', '-d', td, str(source)], check=True)
    subprocess.run(['java', '-cp', td, 'ChatMotion'], check=True)
