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
assert 'requested && !supportsThanos && dustBudget > 0' in animator
assert 'if (thanosEffect != null)' in method(animator, 'protected void animateRemoveImpl(')
assert 'if (thanosEffect == null)' in method(animator, 'private void animateRemoveGroupImpl(')
assert 'getSheetBackgroundHole(), useTray ? nebulaSheetSurface : null' in tray
assert 'currentAttachLayout = photoLayout;' in tray
assert 'onCurrentLayoutAnimatorChanged();' in method(tray, 'public void show()')
assert 'updateSheetBackgroundHole();' in tray
draw_decision = next(line.strip() for line in tray.splitlines() if 'final boolean useTray =' in line)

harness = '''
class ChatMotion {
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
        static final int NONE=0, DUST=1;
        static int value;
        static int style() { return value; }
''' + method(deletion, 'public static boolean enabled()') + method(deletion, 'public static boolean dust(') + '''
    }
    static class LiteMode { static int FLAG_CHAT_THANOS; static boolean isEnabled(int f) {return false;} }
    static class ThanosEffect { static boolean gpu; static boolean supports() {return gpu;} }
    static class View {
        static final int VISIBLE=0;
        int getVisibility(){return VISIBLE;} float getAlpha(){return 1;} float getTranslationX(){return 0;}
        float getScaleX(){return 1;} float getScaleY(){return 1;} float getX(){return 0;} float getY(){return 50;}
        int getWidth(){return 400;} int getHeight(){return 700;} void invalidate(){}
    }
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
        for(int style=0;style<2;style++){
            ThanosEffect.gpu=gpu; NebulaShapeProgress.reduce=reduce; NebulaDeleteEffect.value=style;
            expect(supportsThanosEffect()==(gpu && !reduce && style==1));
            expect(NebulaDeleteEffect.enabled()==(!reduce && style==1));
        }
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
        System.out.println("PASS: "+checks+" edit, IME, deletion-policy and first-frame tray checks");
    }
    public static void main(String[] args) {new ChatMotion().test();}
}
'''
with tempfile.TemporaryDirectory(prefix='ng-chat-motion-') as td:
    source = Path(td) / 'ChatMotion.java'
    source.write_text(harness, encoding='utf-8')
    subprocess.run(['javac', '-encoding', 'UTF-8', '-d', td, str(source)], check=True)
    subprocess.run(['java', '-cp', td, 'ChatMotion'], check=True)
