package com.singlesmusic.soundofone;
import android.app.*;
import android.content.*;
import android.media.*;
import android.media.audiofx.Equalizer;
import android.media.session.*;
import android.os.*;
import java.util.*;
import java.io.File;
import org.json.*;

@androidx.media3.common.util.UnstableApi
public class PlayerService extends Service {
 static final String CHANNEL="music";
 final ArrayList<Track> queue=new ArrayList<>();
 final Handler handler=new Handler(Looper.getMainLooper());
 private final IBinder binder=new LocalBinder();
 androidx.media3.exoplayer.ExoPlayer player; LiveFx live; MediaSession session; AudioManager audio; AudioFocusRequest focus;
 SoundProfiles profiles; MagicMoments moments; boolean meterRequested=false,compatibilitySink=false; int underruns=0; String lastPlaybackFailure=""; SoundLab.Mix labMix=SoundLab.Mix.normal(); boolean platformStretch=false; int recoveryCount=0; long recoverUntil=0,lastCheckAt=0; int lastCheckPosition=-1,stillTicks=0; boolean focusHeld=false; int momentEnd=-1,momentBin=-1,momentMs=0,momentLast=-1; long momentTrack=Long.MIN_VALUE; boolean momentCounted=false; int index=-1, repeat=0; boolean shuffle=false, ready=false, wantsPlay=false, foreground=false, resumeOnFocus=false; float speed=1f; long sleepUntil=0;
 AudioFx.Settings fx=AudioFx.Settings.neutral(1f); volatile int fxRevision=0;
 StudioDsp.Eq studioEq=StudioDsp.Eq.flat(); boolean eqEnabled=false, counted=false; int pendingSeek=0, loopA=-1, loopB=-1; SharedPreferences prefs; boolean restored=false; TrackTools tools; String error=""; Runnable changed; final Random random=new Random();
 public class LocalBinder extends Binder { PlayerService service(){return PlayerService.this;} }
 @Override public IBinder onBind(Intent i){return binder;}
 @Override public void onCreate(){super.onCreate();prefs=getSharedPreferences("library",0);loadStudioEq();profiles=new SoundProfiles(this);moments=new MagicMoments(this);handler.postDelayed(watchdog,1000);tools=new TrackTools(this);handler.postDelayed(saveProgress,2000);handler.postDelayed(loopTick,120);audio=(AudioManager)getSystemService(AUDIO_SERVICE);
 NotificationChannel channel=new NotificationChannel(CHANNEL,"Music playback",NotificationManager.IMPORTANCE_LOW);channel.setSound(null,null);getSystemService(NotificationManager.class).createNotificationChannel(channel);
 session=new MediaSession(this,"SoundOfOne");session.setCallback(new MediaSession.Callback(){
 public void onPlay(){resume();} public void onPause(){pause();} public void onSkipToNext(){next(false);} public void onSkipToPrevious(){previous();} public void onSeekTo(long p){seek((int)p);} public void onStop(){stopPlayback();}
 });session.setActive(true);
 focus=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(attributes()).setOnAudioFocusChangeListener(c->{
 if(c==AudioManager.AUDIOFOCUS_LOSS){focusHeld=false;resumeOnFocus=false;pause();}else if(c==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT){focusHeld=false;resumeOnFocus=wantsPlay;pause();}else if(c==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK){if(player!=null)player.setVolume(.2f);}else if(c==AudioManager.AUDIOFOCUS_GAIN){focusHeld=true;if(player!=null)player.setVolume(1f);if(resumeOnFocus){resumeOnFocus=false;resume();}}
 },handler).build();
 IntentFilter filter=new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY);if(Build.VERSION.SDK_INT>=33)registerReceiver(noisy,filter,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(noisy,filter);
 }
 final BroadcastReceiver noisy=new BroadcastReceiver(){public void onReceive(Context c,Intent i){pause();}};
 AudioAttributes attributes(){return new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();}
 @Override public int onStartCommand(Intent i,int flags,int startId){if(i!=null){String a=i.getAction();if("toggle".equals(a))toggle();else if("next".equals(a))next(false);else if("previous".equals(a))previous();else if("stop".equals(a))stopPlayback();}return START_NOT_STICKY;}
 Track current(){return index>=0&&index<queue.size()?queue.get(index):null;}
 boolean playing(){try{return player!=null&&player.isPlaying();}catch(Exception e){return false;}}
 int position(){try{return player!=null?(int)Math.min(Integer.MAX_VALUE,player.getCurrentPosition()):pendingSeek;}catch(Exception e){return pendingSeek;}}
 int duration(){try{long d=player==null?0:player.getDuration();return d>0?(int)Math.min(Integer.MAX_VALUE,d):current()==null?0:(int)current().duration;}catch(Exception e){return 0;}}

 void setQueue(List<Track> tracks,int at){persistPosition();releasePlayer();index=-1;queue.clear();queue.addAll(tracks);persistQueue();play(at);}
 void restoreSession(List<Track> all){if(restored||current()!=null||all.isEmpty())return;String last=prefs.getString("last_track","");if(last.isEmpty()){restored=true;return;}HashMap<String,Track> map=new HashMap<>();for(Track t:all)map.put(Long.toString(t.id),tools.decorate(t));Track saved=map.get(last);if(saved==null)return;ArrayList<Track> previous=new ArrayList<>();try{JSONArray a=new JSONArray(prefs.getString("last_queue","[]"));for(int i=0;i<a.length();i++){Track t=map.get(a.optString(i));if(t!=null)previous.add(t);}}catch(Exception ignored){}if(previous.isEmpty())for(Track t:all)previous.add(tools.decorate(t));int at=-1;for(int i=0;i<previous.size();i++)if(previous.get(i).id==saved.id){at=i;break;}if(at<0){previous.add(saved);at=previous.size()-1;}queue.clear();queue.addAll(previous);index=at;restored=true;wantsPlay=false;pendingSeek=Math.max(0,Math.min(prefs.getInt("last_position",0),(int)Math.max(0,saved.duration-1000)));shuffle=prefs.getBoolean("last_shuffle",false);repeat=prefs.getInt("last_repeat",0);speed=Math.max(.75f,Math.min(1.25f,prefs.getFloat("last_speed",1f)));fx=profiles.has(saved)?profiles.load(saved):AudioFx.Settings.neutral(speed);speed=fx.tempo;counted=true; if(changed!=null)changed.run();}
 void persistQueue(){JSONArray a=new JSONArray();for(Track t:queue)a.put(Long.toString(t.id));prefs.edit().putString("last_queue",a.toString()).apply();}
 void refreshMetadata(List<Track> all){HashMap<Long,Track> map=new HashMap<>();for(Track t:all)map.put(t.id,t);for(int i=0;i<queue.size();i++){Track t=map.get(queue.get(i).id);if(t!=null)queue.set(i,t);}if(current()!=null){if(player!=null)publish();else if(changed!=null)changed.run();}}
 void prepareCurrent(boolean auto,int position){releasePlayer();pendingSeek=position;wantsPlay=auto;try{
 live=new LiveFx();live.settings=fx;live.eq=studioEq;live.mix=labMix;live.meterEnabled=meterRequested;
 androidx.media3.exoplayer.DefaultRenderersFactory factory=new androidx.media3.exoplayer.DefaultRenderersFactory(this){
 @Override protected androidx.media3.exoplayer.audio.AudioSink buildAudioSink(Context c,boolean f,boolean p){androidx.media3.exoplayer.audio.DefaultAudioSink.Builder sink=new androidx.media3.exoplayer.audio.DefaultAudioSink.Builder(c).setEnableFloatOutput(false).setEnableAudioTrackPlaybackParams(!compatibilitySink&&platformStretch).setAudioProcessors(new androidx.media3.common.audio.AudioProcessor[]{live});if(!compatibilitySink)sink.setAudioTrackBufferSizeProvider(new androidx.media3.exoplayer.audio.DefaultAudioTrackBufferSizeProvider.Builder().setMinPcmBufferDurationUs(platformStretch?300000:180000).setMaxPcmBufferDurationUs(platformStretch?750000:420000).setPcmBufferMultiplicationFactor(platformStretch?4:3).build());return sink.build();}};
 androidx.media3.exoplayer.ExoPlayer mp=new androidx.media3.exoplayer.ExoPlayer.Builder(this,factory.setEnableDecoderFallback(true)).build();player=mp;
 mp.addAnalyticsListener(new androidx.media3.exoplayer.analytics.AnalyticsListener(){@Override public void onAudioUnderrun(EventTime eventTime,int bufferSize,long bufferSizeMs,long elapsedSinceLastFeedMs){if(player==mp)underruns++;}});
 mp.setAudioAttributes(new androidx.media3.common.AudioAttributes.Builder().setUsage(androidx.media3.common.C.USAGE_MEDIA).setContentType(androidx.media3.common.C.AUDIO_CONTENT_TYPE_MUSIC).build(),false);
 mp.setWakeMode(androidx.media3.common.C.WAKE_MODE_LOCAL);mp.setSeekParameters(androidx.media3.exoplayer.SeekParameters.EXACT);
 mp.setTrackSelectionParameters(mp.getTrackSelectionParameters().buildUpon().setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_VIDEO,true).setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_TEXT,true).build());
 mp.addListener(new androidx.media3.common.Player.Listener(){
 @Override public void onPlaybackStateChanged(int state){if(player!=mp)return;if(state==androidx.media3.common.Player.STATE_READY){ready=true;pendingSeek=0;error="";if(wantsPlay&&!mp.getPlayWhenReady())resume();else publish();}else if(state==androidx.media3.common.Player.STATE_ENDED){next(true);}}
 @Override public void onIsPlayingChanged(boolean playing){if(player!=mp)return;if(playing)recordPlay();publish();}
 @Override public void onAudioSessionIdChanged(int id){if(player==mp&&id!=0&&live!=null)live.eq=studioEq;}
 @Override public void onPlayerError(androidx.media3.common.PlaybackException e){if(player==mp){pendingSeek=position();ready=false;error="Cannot play audio: "+e.getErrorCodeName();lastPlaybackFailure=e.getErrorCodeName()+"\n"+(e.getCause()==null?String.valueOf(e.getMessage()):e.getCause().toString());android.util.Log.e("SoundOfOne","Playback error",e);if(wantsPlay&&focusHeld&&recoveryCount<1&&e.errorCode>=5000&&e.errorCode<6000){compatibilitySink=true;scheduleRecovery(mp);}else{wantsPlay=false;publish();}}}
 });
 mp.setMediaItem(androidx.media3.common.MediaItem.fromUri(current().uri),position);applyPlaybackParams();mp.prepare();if(auto)resume();else publish();
 }catch(Exception e){error="Unable to open this audio file";wantsPlay=false;releasePlayer();publish();}}

 void play(int at){if(at<0||at>=queue.size())return;persistPosition();releasePlayer();clearFx();labMix=SoundLab.Mix.normal();momentEnd=-1;momentLast=-1;momentBin=-1;momentMs=0;momentCounted=false;platformStretch=false;compatibilitySink=false;recoverUntil=0;recoveryCount=0;index=at;if(profiles.has(current())){fx=profiles.load(current());speed=fx.tempo;}error="";counted=false;loopA=loopB=-1;restored=true;pendingSeek=0;prefs.edit().putString("last_track",Long.toString(current().id)).putInt("last_position",0).apply();prepareCurrent(true,0);}
 void resume(){if(current()==null)return;if(player==null||player.getPlayerError()!=null){if(player!=null&&player.getPlayerError()!=null){compatibilitySink=true;platformStretch=false;recoveryCount=0;}int position=pendingSeek;try{startService(new Intent(this,PlayerService.class));}catch(Exception ignored){}prepareCurrent(true,position);return;}wantsPlay=true;try{publish();if(!focusHeld){focusHeld=audio.requestAudioFocus(focus)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED;if(!focusHeld){wantsPlay=false;player.pause();publish();return;}}applyPlaybackParams();player.play();publish();}catch(Exception e){error="Playback could not start";wantsPlay=false;publish();}}
 void pause(){wantsPlay=false;recoverUntil=0;momentLast=-1;if(player!=null)player.pause();persistPosition();publish();}

 void toggle(){if(wantsPlay||playing())pause();else resume();}
 void scrub(int p){if(player!=null&&player.isCurrentMediaItemSeekable()&&player.getPlaybackState()==androidx.media3.common.Player.STATE_READY){int target=Math.max(0,Math.min(p,duration()));if(Math.abs(target-position())>=1000){momentLast=-1;player.seekTo(target);}}}
 void seek(int p){if(p<position()-1000){momentBin=-1;momentMs=0;momentCounted=false;}momentLast=-1;int target=Math.max(0,Math.min(p,duration()));if(player!=null){if(player.getPlayerError()!=null){pendingSeek=target;prepareCurrent(wantsPlay,target);}else if(Math.abs(player.getCurrentPosition()-target)>10){player.seekTo(target);}prefs.edit().putInt("last_position",target).apply();publish();}else if(current()!=null){pendingSeek=target;persistPosition();if(changed!=null)changed.run();}}
 void next(boolean auto){if(queue.isEmpty())return;if(auto&&repeat==2){seek(0);resume();return;}if(shuffle&&queue.size()>1){int n=random.nextInt(queue.size()-1);play(n>=index?n+1:n);return;}if(index+1<queue.size())play(index+1);else if(!auto||repeat==1)play(0);else{pause();seek(0);}}
 void previous(){if(position()>3000){seek(0);return;}if(!queue.isEmpty())play((index-1+queue.size())%queue.size());}
 void enqueue(Track t,boolean next){if(current()==null){setQueue(Collections.singletonList(t),0);return;}queue.add(next?index+1:queue.size(),t);persistQueue();publish();}
 void applyPlaybackParams(){if(player==null)return;androidx.media3.common.PlaybackParameters previous=player.getPlaybackParameters();float pitch=fx.pitchRatio();if(Math.abs(previous.speed-speed)>.001f||Math.abs(previous.pitch-pitch)>.001f){recoverUntil=android.os.SystemClock.elapsedRealtime()+7000;stillTicks=0;lastCheckPosition=-1;player.setPlaybackParameters(new androidx.media3.common.PlaybackParameters(speed,pitch));}}
 void setSpeed(float value){applyLiveFx(new AudioFx.Settings(fx.reverb,fx.delay,fx.echo,fx.delayMs,fx.pitch,Math.max(.75f,Math.min(1.25f,value)),fx.room));}
 AudioFx.Settings currentFx(){return fx;}
 void clearFx(){fxRevision++;speed=1f;fx=AudioFx.Settings.neutral(1f);if(live!=null)live.settings=fx;}
 void applyLiveFx(AudioFx.Settings settings){boolean stretch=Math.abs(speed-settings.tempo)>.001f||fx.pitch!=settings.pitch;if(stretch){recoveryCount=0;recoverUntil=android.os.SystemClock.elapsedRealtime()+7000;stillTicks=0;}speed=settings.tempo;fx=settings;if(live!=null)live.settings=settings;try{applyPlaybackParams();if(player==null||player.getPlayerError()==null)error="";}catch(Exception e){error="Pitch or tempo update failed";if(wantsPlay&&player!=null&&recoveryCount<1)scheduleRecovery(player);}if(wantsPlay&&player!=null&&player.getPlayerError()==null&&!player.getPlayWhenReady()&&focusHeld)player.play();if(changed!=null)changed.run();}
 int eqSampleRate(){return live==null?48000:live.sampleRate;}
 void applyRoomLive(AudioFx.Settings settings){fx=new AudioFx.Settings(settings.reverb,settings.delay,settings.echo,settings.delayMs,fx.pitch,speed,settings.room);if(live!=null)live.settings=fx;}

 void applyFx(AudioFx.Settings settings,File unused){if(unused!=null)unused.delete();applyLiveFx(settings);}

 void setLab(SoundLab.Mix m){labMix=m;if(live!=null)live.mix=m;}
 void scheduleRecovery(androidx.media3.exoplayer.ExoPlayer failed){if(recoveryCount>=1||!wantsPlay)return;recoveryCount++;int at=Math.max(0,Math.min(position(),Math.max(0,duration()-250)));if(!compatibilitySink)platformStretch=!platformStretch;handler.post(()->{if(player!=failed||!wantsPlay)return;error="";prepareCurrent(true,at);});}
 final Runnable watchdog=new Runnable(){public void run(){long now=android.os.SystemClock.elapsedRealtime();int pos=position();if(player!=null&&wantsPlay&&focusHeld&&player.getPlaybackSuppressionReason()==androidx.media3.common.Player.PLAYBACK_SUPPRESSION_REASON_NONE){if(pos==lastCheckPosition&&pos<duration()-1000)stillTicks++;else stillTicks=0;if(stillTicks>=(now<recoverUntil?3:5)&&recoveryCount<1){stillTicks=0;scheduleRecovery(player);}}else stillTicks=0;lastCheckPosition=pos;
 if(playing()){Track t=current();if(t!=null){if(momentEnd>=0&&pos>=momentEnd){momentEnd=-1;pause();}else if(momentEnd<0&&loopA<0&&moments.enabled()){int bin=pos/MagicMoments.SPAN*MagicMoments.SPAN;int delta=momentLast<0?0:pos-momentLast;boolean same=momentTrack==t.id&&momentBin==bin;if(!same||delta<0||delta>2500){momentTrack=t.id;momentBin=bin;momentMs=0;momentCounted=false;}if(delta>0&&delta<=2500&&same){momentMs+=delta;if(momentMs>=6000&&!momentCounted){moments.record(t,bin,false);momentCounted=true;}}momentLast=pos;}}}else momentLast=-1;handler.postDelayed(this,1000);}};
 void playMoment(Track t,int from,int to){setQueue(Collections.singletonList(t),0);momentEnd=to;seek(from);}
 void removeTrack(long trackId){Track active=current();boolean currentRemoved=active!=null&&active.id==trackId;int oldIndex=index;if(currentRemoved){wantsPlay=false;releasePlayer();clearFx();}
  queue.removeIf(t->t.id==trackId);
  if(!currentRemoved){index=active==null?-1:queue.indexOf(active);persistQueue();publish();return;}
  loopA=loopB=-1;pendingSeek=0;counted=true;error="";
  if(queue.isEmpty()){index=-1;prefs.edit().remove("last_track").remove("last_position").apply();persistQueue();session.setPlaybackState(new PlaybackState.Builder().setState(PlaybackState.STATE_STOPPED,0,0).build());stopForeground(STOP_FOREGROUND_REMOVE);foreground=false;getSystemService(NotificationManager.class).cancel(12);if(changed!=null)changed.run();}
  else{index=Math.min(oldIndex,queue.size()-1);persistQueue();persistPosition();publish();}
 }
 void loadStudioEq(){float[] values=new float[10];for(int i=0;i<10;i++)values[i]=prefs.getFloat("eq_band_"+i,0);eqEnabled=prefs.getBoolean("eq_enabled",false);studioEq=new StudioDsp.Eq(eqEnabled,values,prefs.getFloat("eq_preamp",0),prefs.getFloat("eq_bass",0),prefs.getFloat("eq_treble",0),prefs.getBoolean("eq_limiter",true));}
 void setStudioEq(boolean enabled,float[] values,float preamp,float bass,float treble,boolean limiter){eqEnabled=enabled;studioEq=new StudioDsp.Eq(enabled,values,preamp,bass,treble,limiter);if(live!=null)live.eq=studioEq;SharedPreferences.Editor e=prefs.edit().putBoolean("eq_enabled",enabled).putFloat("eq_preamp",preamp).putFloat("eq_bass",bass).putFloat("eq_treble",treble).putBoolean("eq_limiter",limiter);for(int i=0;i<10;i++)e.putFloat("eq_band_"+i,values[i]);e.apply();}
 void setMeterRequested(boolean enabled){meterRequested=enabled;if(live!=null)live.meterEnabled=enabled;}
 float[] meter(){return live==null?new float[48]:live.waveform;}

 final Runnable sleep=()->{sleepUntil=0;pause();};
 void sleep(int minutes){handler.removeCallbacks(sleep);sleepUntil=minutes>0?System.currentTimeMillis()+minutes*60000L:0;if(minutes>0)handler.postDelayed(sleep,minutes*60000L);publish();}
 PendingIntent action(String a,int code){return PendingIntent.getService(this,code,new Intent(this,PlayerService.class).setAction(a),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);}
 void publish(){if(prefs!=null)prefs.edit().putBoolean("last_shuffle",shuffle).putInt("last_repeat",repeat).putFloat("last_speed",speed).apply();Track t=current();if(t!=null){session.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE,t.title).putString(MediaMetadata.METADATA_KEY_ARTIST,t.artist).putString(MediaMetadata.METADATA_KEY_ALBUM,t.album).putLong(MediaMetadata.METADATA_KEY_DURATION,duration()).build());
 long actions=PlaybackState.ACTION_PLAY|PlaybackState.ACTION_PAUSE|PlaybackState.ACTION_PLAY_PAUSE|PlaybackState.ACTION_SKIP_TO_NEXT|PlaybackState.ACTION_SKIP_TO_PREVIOUS|PlaybackState.ACTION_SEEK_TO|PlaybackState.ACTION_STOP;
 session.setPlaybackState(new PlaybackState.Builder().setActions(actions).setState(playing()?PlaybackState.STATE_PLAYING:wantsPlay?PlaybackState.STATE_BUFFERING:PlaybackState.STATE_PAUSED,position(),playing()?speed:0).build());
 Notification n=new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.ic_media_play).setContentTitle(t.title).setContentText(t.artist).setVisibility(Notification.VISIBILITY_PUBLIC).setContentIntent(PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT)).setOngoing(wantsPlay).addAction(android.R.drawable.ic_media_previous,"Previous",action("previous",1)).addAction(wantsPlay?android.R.drawable.ic_media_pause:android.R.drawable.ic_media_play,wantsPlay?"Pause":"Play",action("toggle",2)).addAction(android.R.drawable.ic_media_next,"Next",action("next",3)).setDeleteIntent(action("stop",4)).setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()).setShowActionsInCompactView(0,1,2)).build();
 if(wantsPlay){try{startForeground(12,n);foreground=true;}catch(Exception e){error="Background playback unavailable";}}else if(foreground){stopForeground(STOP_FOREGROUND_DETACH);foreground=false;getSystemService(NotificationManager.class).notify(12,n);}else getSystemService(NotificationManager.class).notify(12,n);
 }if(changed!=null)changed.run();}
 void stopPlayback(){wantsPlay=false;persistPosition();releasePlayer();audio.abandonAudioFocusRequest(focus);focusHeld=false;session.setPlaybackState(new PlaybackState.Builder().setState(PlaybackState.STATE_STOPPED,0,0).build());stopForeground(STOP_FOREGROUND_REMOVE);foreground=false;getSystemService(NotificationManager.class).cancel(12);stopSelf();if(changed!=null)changed.run();}
 void restorePosition(int position){if(ready)seek(position);else pendingSeek=Math.max(0,position);}
 final Runnable saveProgress=new Runnable(){public void run(){if(playing())persistPosition();handler.postDelayed(this,2000);}};
 void persistPosition(){Track t=current();if(prefs!=null&&t!=null)prefs.edit().putString("last_track",Long.toString(t.id)).putInt("last_position",position()).putFloat("last_speed",speed).apply();}
 void recordPlay(){Track t=current();if(counted||t==null)return;counted=true;String id=Long.toString(t.id);try{JSONArray previous=new JSONArray(prefs.getString("recent","[]")), recent=new JSONArray();recent.put(id);for(int i=0;i<previous.length()&&recent.length()<100;i++){String entry=previous.optString(i);if(!entry.equals(id))recent.put(entry);}JSONObject counts=new JSONObject(prefs.getString("counts","{}"));counts.put(id,counts.optInt(id)+1);prefs.edit().putString("recent",recent.toString()).putString("counts",counts.toString()).putString("last_track",id).putInt("last_position",position()).apply();}catch(JSONException ignored){}}
 final Runnable loopTick=new Runnable(){public void run(){if(playing()&&loopA>=0&&loopB>loopA&&position()>=loopB)seek(loopA);handler.postDelayed(this,120);}};
 void markA(){loopA=position();loopB=-1;}
 boolean markB(){int p=position();if(loopA<0||p<loopA+500)return false;loopB=p;seek(loopA);return true;}
 void clearLoop(){loopA=loopB=-1;}
 @Override public void onTaskRemoved(Intent rootIntent){persistPosition();persistQueue();super.onTaskRemoved(rootIntent);}
 void releasePlayer(){ready=false;if(player!=null){androidx.media3.exoplayer.ExoPlayer old=player;player=null;old.release();}live=null;}
 @Override public void onDestroy(){persistPosition();handler.removeCallbacksAndMessages(null);unregisterReceiver(noisy);releasePlayer();clearFx();audio.abandonAudioFocusRequest(focus);session.release();super.onDestroy();}
}
