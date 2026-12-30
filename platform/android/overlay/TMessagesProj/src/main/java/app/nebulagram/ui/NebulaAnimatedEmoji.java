package app.nebulagram.ui;

import org.telegram.tlgen.*;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.ImageView;
import org.telegram.messenger.*;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.ui.Components.AnimatedEmojiDrawable;

/** Owns the receiver for one attachment; only a decoded frame can replace the fallback. */
public final class NebulaAnimatedEmoji extends FrameLayout implements NotificationCenter.NotificationCenterDelegate {
    private static final String PAGE_EMOJI_SET = "RestrictedEmoji";
    // Same foreground level as Telegram's CACHE_TYPE_ALERT_STANDARD_EMOJI.
    public static final int DIALOG_LAYER = 6656;
    private final int account, size, layer;
    private final ImageView fallbackImage;
    private final Rect visibleBounds = new Rect();
    private final ViewTreeObserver.OnScrollChangedListener scrollListener = this::updatePlayback;
    private final ViewTreeObserver.OnPreDrawListener preDrawListener = this::beforeDraw;
    private String emoji;
    private long documentId;
    private boolean attached, visualPosted;
    private int attachment;
    private ImageReceiver receiver;
    private boolean activeLast, rewindPending = true;
    private static final java.util.Map<Integer, TLRPC.Document> shieldDocuments = new java.util.HashMap<>();
    private int searchRequest;
    private boolean searchAttempted;
    private boolean shieldReported;

    // A sheet animates a cached display list: onDraw/onLayout of this child
    // need not run when its translated parent finally enters the viewport.
    private boolean beforeDraw() {
        boolean wasActive = activeLast;
        updatePlayback();
        boolean ready = frameReady();
        if (wasActive != activeLast || ready == (fallback().getVisibility() == VISIBLE)) {
            showFallback(!ready);
            invalidate();
        }
        return true;
    }

    public NebulaAnimatedEmoji(Context c, int account, String emoji, int size) {
        this(c, account, emoji, size, 7);
    }
    public NebulaAnimatedEmoji(Context c, int account, String emoji, int size, int layer) {
        super(c); this.account=account; this.size=size; this.layer=layer; setWillNotDraw(false);
        fallbackImage=new ImageView(c);fallbackImage.setScaleType(ImageView.ScaleType.FIT_CENTER);
        // Page introductions use the same canvas before and after decoding.
        int inset=size>=72?0:AndroidUtilities.dp(size*.14f);fallbackImage.setPadding(inset,inset,inset,inset);
        addView(fallbackImage,new LayoutParams(-1,-1));
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); setEmoji(emoji);
    }
    public void setEmoji(String value) {
        cancelSearch(); searchAttempted=false;
        emoji=value;
        android.graphics.drawable.Drawable glyph=Emoji.getEmojiBigDrawable(value);
        if(glyph==null)glyph=Emoji.getEmojiBigDrawable(normalize(value));
        if(glyph instanceof Emoji.EmojiDrawable){((Emoji.EmojiDrawable)glyph).fullSize=false;((Emoji.EmojiDrawable)glyph).preload();}
        fallbackImage.setImageDrawable(glyph);
        releaseReceiver(); showFallback(true); if(attached)refresh();
    }
    private boolean motionAllowed() { return !NebulaGlass.reduced() && (Build.VERSION.SDK_INT<26||ValueAnimator.areAnimatorsEnabled()); }
    private View fallback() { return fallbackImage; }
    private void showFallback(boolean show) {
        fallbackImage.setVisibility(show?VISIBLE:GONE);
    }
    private boolean frameReady() {
        return receiver!=null && (receiver.getLottieAnimation()!=null&&receiver.getLottieAnimation().hasBitmap()
                || receiver.getAnimation()!=null&&receiver.getAnimation().hasBitmap());
    }
    private static String normalize(String value) {return value==null?"":value.replace("\uFE0F","");}
    private TLRPC.Document pageDocument() {
        if(size<72)return null;
        MediaDataController data=MediaDataController.getInstance(account);
        TLRPC.TL_messages_stickerSet set=data.getStickerSetByEmojiOrName(PAGE_EMOJI_SET);
        if(set==null)set=data.getStickerSetByName(PAGE_EMOJI_SET);
        if(set==null)return null;
        String wanted=normalize(emoji);
        for(TLGen_StickerPack pack:set.packs)if(wanted.equals(normalize(pack.emoticon))) {
            for(Long id:pack.documents)for(TLRPC.Document document:set.documents)if(document.id==id&&animated(document))return document;
        }
        for(TLRPC.Document document:set.documents)
            if(animated(document)&&!wanted.isEmpty()&&normalize(MessageObject.findAnimatedEmojiEmoticon(document,null)).contains(wanted))return document;
        return null;
    }
    private static boolean animated(TLRPC.Document document) {
        return "application/x-tgsticker".equals(document.mime_type)||"video/webm".equals(document.mime_type);
    }
    private void loadPageSet() {
        if(size<72)return;
        // This native loader actualizes its disk cache after 24 hours, unlike
        // a permanently cached getStickerSetByName result. It deduplicates loads.
        MediaDataController.getInstance(account).loadStickersByEmojiOrName(PAGE_EMOJI_SET,false,true);
    }
    private void refresh() {
        if(!attached)return;
        TLRPC.Document document=pageDocument();
        if(document==null)document=MediaDataController.getInstance(account).getEmojiAnimatedSticker(emoji);
        if(document!=null&&!animated(document))document=null;
        if(document==null&&normalize(emoji).equals("🛡"))document=shieldDocuments.get(account);
        if(document==null)searchShield();
        if(document!=null&&(receiver==null||documentId!=document.id)) {
            releaseReceiver(); documentId=document.id;
            final ImageReceiver next=receiver=new ImageReceiver(this);
            final int epoch=attachment;
            next.setCurrentAccount(account); next.setAllowLoadingOnAttachedOnly(true); next.setAspectFit(true);
            // A cached decoder must not share its playhead with another visible emoji.
            next.setUniqKeyPrefix("nebula_emoji_"+Integer.toHexString(System.identityHashCode(this))+"_");
            next.setAutoRepeat(1); next.setAutoRepeatCount(-1); next.setAllowDecodeSingleFrame(true); next.setLayerNum(layer);
            next.setDelegate(new ImageReceiver.ImageReceiverDelegate() {
                @Override public void didSetImage(ImageReceiver r,boolean set,boolean thumb,boolean cache) { if(set&&!thumb)postVisual(next,epoch); }
                @Override public void onAnimationReady(ImageReceiver r) { postVisual(next,epoch); }
            });
            next.onAttachedToWindow();
            // ImageLoader halves 60fps TGS at <=90dp and caps them to 160px.
            // Page/sheet heroes need their source rate and full display size;
            // the native bitmap cache avoids rendering the vector every loop.
            // Compact icons and WebM keep Telegram's existing loading policy.
            String filter=size+"_"+size+("video/webm".equals(document.mime_type)?"_"+ImageLoader.AUTOPLAY_FILTER:
                    size>=72?"_pcache_nolimit":"");
            next.setImage(ImageLocation.getForDocument(document),filter,null,null,null,document.size,null,document,1);
        }
        updateVisual();
    }
    private void searchShield() {
        if(!attached||searchAttempted||size<72||!normalize(emoji).equals("🛡"))return;
        searchAttempted=true;
        // Native emoji-only lookup returns IDs. Keyword search with q="" can
        // return no stickers; use the same path as Telegram's emoji picker.
        TLMethod_messages_searchCustomEmoji request=new TLMethod_messages_searchCustomEmoji();
        request.emoticon="🛡️";request.hash=0;
        int epoch=attachment;
        android.util.Log.d("NebulaEmoji","Shield: searchCustomEmoji");
        searchRequest=ConnectionsManager.getInstance(account).sendRequest(request,(response,error)->AndroidUtilities.runOnUIThread(()->{
            if(!attached||epoch!=attachment)return;
            searchRequest=0;
            if(!(response instanceof TLGen_EmojiList_emojiList)) {
                android.util.Log.d("NebulaEmoji","Shield: lookup did not return emoji IDs");return;
            }
            java.util.ArrayList<Long> ids=((TLGen_EmojiList_emojiList)response).document_id;
            android.util.Log.d("NebulaEmoji","Shield: returned IDs="+ids.size());
            // Native fetcher batches and deduplicates metadata requests, and
            // reads/writes the existing animated_emoji disk cache.
            AnimatedEmojiDrawable.EmojiDocumentFetcher fetcher=AnimatedEmojiDrawable.getDocumentFetcher(account);
            for(int i=0;i<Math.min(ids.size(),128)&&epoch==attachment;i++) {
                Long id=ids.get(i);if(id==null||id==0)continue;
                fetcher.fetchDocument(id,candidate->AndroidUtilities.runOnUIThread(()->{
                    if(!attached||epoch!=attachment||candidate==null)return;
                    if(animated(candidate)&&normalize(MessageObject.findAnimatedEmojiEmoticon(candidate,null)).contains("🛡")) {
                        android.util.Log.d("NebulaEmoji","Shield: matched "+candidate.mime_type+" document="+candidate.id);
                        shieldDocuments.put(account,candidate);refresh();
                    }
                }));
            }
        }));
    }
    private void cancelSearch() {
        if(searchRequest!=0)ConnectionsManager.getInstance(account).cancelRequest(searchRequest,true);
        searchRequest=0;
    }
    private void postVisual(ImageReceiver source,int epoch) {
        if(visualPosted||!attached||source!=receiver||epoch!=attachment)return; visualPosted=true;
        post(()->{if(epoch!=attachment||source!=receiver)return;visualPosted=false;if(attached)updateVisual();});
    }
    private void updateVisual() {
        if(!shieldReported&&normalize(emoji).equals("🛡")&&frameReady()) {
            shieldReported=true;
            int frames=receiver.getLottieAnimation()==null?-1:receiver.getLottieAnimation().getFramesCount();
            android.util.Log.d("NebulaEmoji","Shield: decoded frames="+frames+" motion="+motionAllowed()+" focus="+hasWindowFocus());
        }
        showFallback(!frameReady()); updatePlayback(); invalidate();
    }
    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if(receiver==null)return;
        // Child layout/image callbacks can run before the dialog's ancestors
        // have visible bounds. Recheck once those bounds are final, otherwise
        // a paused decoder without a first frame has no callback to restart it.
        updatePlayback();
        receiver.setImageCoords(0,0,getWidth(),getHeight()); boolean ready=frameReady();
        int save=canvas.save(); if(!ready)canvas.clipRect(0,0,0,0);
        receiver.draw(canvas); canvas.restoreToCount(save);
        if(ready&&fallback().getVisibility()==VISIBLE)postVisual(receiver,attachment);
        else if(!ready&&fallback().getVisibility()!=VISIBLE)postVisual(receiver,attachment);
    }
    private void releaseReceiver() {
        documentId=0; visualPosted=false; attachment++; activeLast=false; rewindPending=true;shieldReported=false;
        if(receiver!=null) { ImageReceiver old=receiver;receiver=null;old.setDelegate(null);old.stopAnimation();old.onDetachedFromWindow(); }
    }
    private void updatePlayback() {
        boolean active=attached&&motionAllowed()&&isShown()&&hasWindowFocus()&&getGlobalVisibleRect(visibleBounds);
        if(active&&!activeLast)rewindPending=true;
        activeLast=active;
        if(receiver!=null) {
            receiver.setAutoRepeat(active?1:0); receiver.setAllowStartAnimation(active);receiver.setAllowStartLottieAnimation(active);
            if(active) {
                if(receiver.getLottieAnimation()!=null) {
                    org.telegram.ui.Components.RLottieDrawable animation=receiver.getLottieAnimation();
                    animation.setAutoRepeat(1);animation.setAutoRepeatCount(-1);
                    if(rewindPending){animation.setCurrentFrame(0,true,true);rewindPending=false;}
                    // ImageReceiver.startAnimation() calls restart(false), which refuses
                    // a stopped infinite loop. Start the decoder itself instead.
                    animation.start();
                } else if(receiver.getAnimation()!=null) {
                    if(rewindPending){receiver.getAnimation().seekTo(0,false,true);rewindPending=false;}
                    receiver.startAnimation();
                }
            } else receiver.stopAnimation();
        }
    }
    /** Navigation can resume an existing attached view without layout or focus changes. */
    public void replay() { rewindPending=true;if(attached){loadPageSet();refresh();updatePlayback();} }
    public static void replayPage(View view) {
        if(view instanceof NebulaAnimatedEmoji)((NebulaAnimatedEmoji)view).replay();
        else if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int i=0;i<group.getChildCount();i++)replayPage(group.getChildAt(i));}
    }
    @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(attached)updatePlayback();}
    @Override protected void onVisibilityChanged(View v,int state){super.onVisibilityChanged(v,state);if(attached)updatePlayback();}
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){super.onLayout(changed,l,t,r,b);if(attached)updatePlayback();}
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();attached=true;attachment++;searchAttempted=false;
        NotificationCenter.getInstance(account).addObserver(this,NotificationCenter.stickersDidLoad);getViewTreeObserver().addOnScrollChangedListener(scrollListener);getViewTreeObserver().addOnPreDrawListener(preDrawListener);
        NotificationCenter.getInstance(account).addObserver(this,NotificationCenter.groupStickersDidLoad);
        NotificationCenter.getInstance(account).addObserver(this,NotificationCenter.diceStickersDidLoad);
        NotificationCenter.getGlobalInstance().addObserver(this,NotificationCenter.emojiLoaded);
        loadPageSet();MediaDataController.getInstance(account).checkStickers(MediaDataController.TYPE_EMOJI);refresh();post(()->{if(attached)updateVisual();});}
    @Override protected void onDetachedFromWindow(){attached=false;cancelSearch();NotificationCenter.getInstance(account).removeObserver(this,NotificationCenter.stickersDidLoad);
        NotificationCenter.getInstance(account).removeObserver(this,NotificationCenter.groupStickersDidLoad);
        NotificationCenter.getInstance(account).removeObserver(this,NotificationCenter.diceStickersDidLoad);
        NotificationCenter.getGlobalInstance().removeObserver(this,NotificationCenter.emojiLoaded);
        if(getViewTreeObserver().isAlive()){getViewTreeObserver().removeOnScrollChangedListener(scrollListener);getViewTreeObserver().removeOnPreDrawListener(preDrawListener);}
        releaseReceiver();showFallback(true);super.onDetachedFromWindow();}
    @Override public void didReceivedNotification(int id,int account,Object...args){if(!attached)return;
        if(id==NotificationCenter.stickersDidLoad||id==NotificationCenter.groupStickersDidLoad||id==NotificationCenter.diceStickersDidLoad)refresh();else if(id==NotificationCenter.emojiLoaded)fallbackImage.invalidate();}
}
