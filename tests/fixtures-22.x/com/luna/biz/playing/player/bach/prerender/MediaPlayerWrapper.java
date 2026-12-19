package com.luna.biz.playing.player.bach.prerender;
import com.luna.common.player.mediaplayer.impl.MediaPlayer;import com.luna.common.player.mediaplayer.*;import com.luna.common.player.queue.api.IPlayable;import com.luna.common.player.prerender.PreRenderTrigger;import io.github.qishui.automix.TestRuntime;
public final class MediaPlayerWrapper {
 public MediaPlayer current,next;public final Provider z=new Provider();public int requests;public boolean reject;
 /** 22.x shape: accessors shifted to M2/N2, pre-render to i3, provider discard to D0. */
 public MediaPlayer M2(){return current;}public MediaPlayer N2(){return next;}
 public boolean i3(PreRenderTrigger trigger,IPlayable item){requests++;return !reject;}
 public void onPlaybackTimeChanged(IPlayable i,long t){} public void onPlaybackTimeChangedFast(IPlayable i,long t){}
 public boolean play(PlayReason r){return current.play(r);}public boolean isPlaying(){return current.isPlaying();}public float getPlaybackSpeed(){return 1;}
 public final class Provider {
  public void D0(com.luna.common.player.mediaplayer.api.PreRenderDiscardReason reason){if(next!=null){next.player.destroy();next=null;}}
 }
 public void pause(){TestRuntime.cancel(this,"pause");current.pause(PauseReason.PlayPageScreen.a);}
}
