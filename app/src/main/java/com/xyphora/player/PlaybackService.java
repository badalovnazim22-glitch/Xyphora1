package com.xyphora.player;
import android.app.*; import android.content.*; import android.media.*; import android.os.*; import java.util.*;
public class PlaybackService extends Service {
 public static final String UPDATE="com.xyphora.player.UPDATE";
 public static PlaybackService instance;
 public ArrayList<Track> queue=new ArrayList<>(); public int index=-1; public MediaPlayer player; public boolean playing=false, shuffle=false, repeat=false;
 public int bass=0; private android.media.audiofx.Equalizer eq;
 public int[] levels=new int[5];
 public void setBand(int band,int value){levels[band]=value;saveSettings();try{if(eq!=null&&band<eq.getNumberOfBands()){short[] range=eq.getBandLevelRange();eq.setBandLevel((short)band,(short)Math.max(range[0],Math.min(range[1],value)));}}catch(Exception ignored){}}
  private android.media.audiofx.BassBoost effect;
 public class Local extends Binder { public PlaybackService get(){return PlaybackService.this;} }
 private final IBinder binder=new Local();
 public IBinder onBind(Intent i){return binder;}
 public void saveSettings(){SharedPreferences.Editor e=getSharedPreferences("playback",0).edit().putBoolean("shuffle",shuffle).putBoolean("repeat",repeat).putInt("bass",bass);for(int i=0;i<5;i++)e.putInt("band"+i,levels[i]);e.apply();}
 public void onCreate(){super.onCreate();instance=this;SharedPreferences prefs=getSharedPreferences("playback",0);shuffle=prefs.getBoolean("shuffle",false);repeat=prefs.getBoolean("repeat",false);bass=prefs.getInt("bass",0);for(int i=0;i<5;i++)levels[i]=prefs.getInt("band"+i,0); if(Build.VERSION.SDK_INT>=26){NotificationChannel ch=new NotificationChannel("playback","Music playback",NotificationManager.IMPORTANCE_LOW);getSystemService(NotificationManager.class).createNotificationChannel(ch);}}
 public Track current(){return index>=0&&index<queue.size()?queue.get(index):null;}
 public void start(ArrayList<Track> q,int i){if(i<0||i>=q.size())return;queue=new ArrayList<>(q);index=i;load();}
 private void load(){
 if(eq!=null){eq.release();eq=null;} if(player!=null){player.release();player=null;} if(effect!=null){effect.release();effect=null;} playing=false;
 Track t=current();if(t==null)return;
 try{player=new MediaPlayer();player.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
 player.setDataSource(this,t.uri);player.setOnPreparedListener(p->{if(p!=player)return;try{effect=new android.media.audiofx.BassBoost(0,p.getAudioSessionId());effect.setStrength((short)bass);effect.setEnabled(bass>0);}catch(Exception ignored){}try{eq=new android.media.audiofx.Equalizer(0,p.getAudioSessionId());eq.setEnabled(true);for(int b=0;b<Math.min(5,eq.getNumberOfBands());b++)setBand(b,levels[b]);}catch(Exception ignored){} p.start();playing=true;notifyUI();});
 player.setOnCompletionListener(p->{if(p==player){if(repeat){p.seekTo(0);p.start();}else if(index+1<queue.size()||shuffle)next();else{playing=false;notifyUI();}}});
 player.setOnErrorListener((p,w,e)->{playing=false;notifyUI();return true;});player.prepareAsync();notifyUI();
 }catch(Exception e){playing=false;notifyUI();}
 }
 public void toggle(){if(player==null){if(current()!=null)load();return;}try{if(playing){player.pause();playing=false;}else{player.start();playing=true;}notifyUI();}catch(Exception ignored){}}
 public void next(){if(queue.isEmpty())return;index=shuffle&&queue.size()>1?(index+1+(int)(Math.random()*(queue.size()-1)))%queue.size():(index+1)%queue.size();load();}
 public void prev(){if(queue.isEmpty())return;index=(index-1+queue.size())%queue.size();load();}
 public int position(){try{return player==null?0:player.getCurrentPosition();}catch(Exception e){return 0;}}
 public int duration(){try{return player==null?0:player.getDuration();}catch(Exception e){return 0;}}
 public void seek(int ms){try{if(player!=null)player.seekTo(ms);}catch(Exception ignored){}}
 public void setBass(int v){bass=v;saveSettings();try{if(effect!=null){effect.setStrength((short)v);effect.setEnabled(v>0);}}catch(Exception ignored){}}
 public void notifyUI(){sendBroadcast(new Intent(UPDATE).setPackage(getPackageName()));Track t=current();if(t==null)return;
 PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
 Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,"playback"):new Notification.Builder(this);
 b.setSmallIcon(android.R.drawable.ic_media_play).setContentTitle(t.title).setContentText(t.artist).setContentIntent(open).setOngoing(playing);
 for(String a:new String[]{"prev","toggle","next"}){PendingIntent pi=PendingIntent.getService(this,a.hashCode(),new Intent(this,PlaybackService.class).setAction(a),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);b.addAction(0,a.equals("toggle")?(playing?"Pause":"Play"):a,pi);}
 startForeground(1,b.build());
 }
 public int onStartCommand(Intent i,int flags,int id){if(i!=null&&i.getAction()!=null){switch(i.getAction()){case "next":next();break;case "prev":prev();break;case "toggle":toggle();break;}}return START_NOT_STICKY;}
 public void onDestroy(){if(player!=null)player.release();if(effect!=null)effect.release();if(eq!=null)eq.release();instance=null;super.onDestroy();}
}
