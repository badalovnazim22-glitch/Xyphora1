package com.xyphora.player;
import android.app.*; import android.os.*; import android.content.*; import android.graphics.*; import android.graphics.drawable.*; import android.view.*; import android.widget.*; import java.util.*;
public class MainActivity extends Activity {
 int bg=0xff121010,panel=0xff302622,accent=0xffd4a17c,white=0xfff6efeb,muted=0xffb8a69d;
 ArrayList<Track> tracks=new ArrayList<>(); String page="Library",playlist=null; LinearLayout root,body,mini; PlaybackService svc; Handler h=new Handler(); boolean bound=false; SeekBar seek; TextView clock;
 int dp(float n){return (int)(getResources().getDisplayMetrics().density*n+.5f);}
 GradientDrawable shape(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));d.setStroke(dp(1),0x30ffffff);return d;}
 TextView label(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setGravity(19);return t;}
 LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);return l;}
 LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setGravity(16);return l;}
 void pad(View v,int p){v.setPadding(dp(p),dp(p),dp(p),dp(p));}
 void add(LinearLayout l,View v,int w,int ht){l.addView(v,w<0?w:dp(w),ht<0?ht:dp(ht));}
 void weight(LinearLayout l,View v){l.addView(v,new LinearLayout.LayoutParams(0,-2,1));}
 void button(LinearLayout l,String s,Runnable action){TextView t=label(s,20,white);t.setGravity(17);t.setBackground(shape(panel,18));t.setContentDescription(s);add(l,t,48,46);t.setOnClickListener(v->action.run());}
 void space(LinearLayout l,int w,int h){add(l,new View(this),w,h);}
 void roundButton(LinearLayout l,String s,String desc,int size,int color,Runnable action){TextView t=label(s,24,color==accent?bg:white);t.setGravity(17);t.setBackground(shape(color,size/2));t.setContentDescription(desc);add(l,t,size,size);t.setOnClickListener(v->action.run());}
 void navItem(LinearLayout nav,String name,String symbol){LinearLayout tab=column();tab.setGravity(17);boolean active=page.equals(name);if(active)tab.setBackground(shape(panel,18));TextView icon=label(symbol,21,active?accent:muted);icon.setGravity(17);tab.addView(icon);TextView title=label(name,12,active?accent:muted);title.setGravity(17);tab.addView(title);weight(nav,tab);tab.setOnClickListener(v->{page=name;playlist=null;filter="";render();});}
 ServiceConnection conn=new ServiceConnection(){public void onServiceConnected(ComponentName n,IBinder b){svc=((PlaybackService.Local)b).get();bound=true;render();}public void onServiceDisconnected(ComponentName n){svc=null;bound=false;}};
 BroadcastReceiver receiver=new BroadcastReceiver(){public void onReceive(Context c,Intent i){if(page.equals("Now playing"))render();else {updateMini();if(rows!=null&&!(page.equals("Playlists")&&playlist==null))populate(rows,filtered());}}};
 public void onCreate(Bundle b){super.onCreate(b);root=column();root.setBackgroundColor(bg);setContentView(root);
 bindService(new Intent(this,PlaybackService.class),conn,BIND_AUTO_CREATE);
 if(Build.VERSION.SDK_INT>=33)registerReceiver(receiver,new IntentFilter(PlaybackService.UPDATE),RECEIVER_NOT_EXPORTED);else registerReceiver(receiver,new IntentFilter(PlaybackService.UPDATE));
 String perm=Build.VERSION.SDK_INT>=33?android.Manifest.permission.READ_MEDIA_AUDIO:android.Manifest.permission.READ_EXTERNAL_STORAGE;
 if(checkSelfPermission(perm)!=android.content.pm.PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{perm},1);else {refresh();askNotifications();}
 h.post(tick);}
 Runnable tick=new Runnable(){public void run(){if(page.equals("Now playing"))updatePlayer();h.postDelayed(this,500);}};
 public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(r==1){refresh();askNotifications();}}
 void askNotifications(){if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},2);}
 void refresh(){tracks=Library.scan(this);render();}
 public void onDestroy(){h.removeCallbacks(tick);unregisterReceiver(receiver);unbindService(conn);super.onDestroy();}
 String previousPage="Library";\n @Override public void onBackPressed(){if(page.equals("Now playing")){page=previousPage;render();}else if(playlist!=null){playlist=null;render();}else super.onBackPressed();}\n void render(){root.removeAllViews();root.setBackgroundColor(bg);mini=null;seek=null;
 LinearLayout header=row();pad(header,16);add(root,header,-1,76);
 TextView brand=label("X  Xyphora",25,accent);brand.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);weight(header,brand);
 TextView settings=label("⚙",24,white);add(header,settings,42,48);settings.setOnClickListener(v->settings());
 body=column();root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
 if(page.equals("Now playing")){playerView();return;}
 ScrollView scroll=new ScrollView(this);body.addView(scroll);LinearLayout content=column();pad(content,16);scroll.addView(content);
 if(page.equals("Playlists")&&playlist==null){add(content,label("Playlists",28,white),-1,52);TextView create=label("+ Create playlist",18,accent);add(content,create,-1,52);create.setOnClickListener(v->createPlaylist());for(String name:names()){TextView t=label(name,18,white);add(content,t,-1,56);t.setOnClickListener(v->{playlist=name;render();});t.setOnLongClickListener(v->{managePlaylist(name);return true;});}}
 else {String title=playlist!=null?playlist:page;add(content,label(title,28,white),-1,52);
 ArrayList<Track> list=filtered();
 if(page.equals("Library")){EditText search=new EditText(this);search.setSingleLine(true);search.setHint("Search music");search.setTextColor(white);search.setHintTextColor(muted);search.setBackground(shape(panel,20));pad(search,12);search.setText(filter);add(content,search,-1,48);search.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int b,int c){filter=s.toString();populate(rows,filtered());}public void afterTextChanged(android.text.Editable e){}});}
 LinearLayout actions=row();add(content,actions,-1,52);TextView play=label("▶  Play all",17,accent);weight(actions,play);play.setOnClickListener(v->{ArrayList<Track> current=filtered();if(!current.isEmpty())play(current,0);});TextView shuffle=label("Shuffle",16,white);add(actions,shuffle,85,44);shuffle.setOnClickListener(v->{ArrayList<Track> current=filtered();if(svc!=null&&!current.isEmpty()){svc.shuffle=true;svc.saveSettings();play(current,(int)(Math.random()*current.size()));}});
 rows=column();add(content,rows,-1,-2);populate(rows,list);
 }
 mini=row();mini.setBackground(shape(panel,18));pad(mini,8);add(root,mini,-1,62);updateMini();
 LinearLayout nav=row();pad(nav,6);add(root,nav,-1,62);
 navItem(nav,"Library","♫");navItem(nav,"Favorites","♥");navItem(nav,"Playlists","☰");
 }
 String filter="";LinearLayout rows;
 ArrayList<Track> filtered(){ArrayList<Track> out=new ArrayList<>();for(Track t:tracks){if(page.equals("Favorites")&&!Library.favorite(this,t.id))continue;if(playlist!=null&&!members(playlist).contains(""+t.id))continue;if(page.equals("Library")&&!filter.isEmpty()&&!(t.title+" "+t.artist).toLowerCase().contains(filter.toLowerCase()))continue;out.add(t);}return out;}
 void populate(LinearLayout l,ArrayList<Track> list){if(l==null)return;l.removeAllViews();if(list.isEmpty()){LinearLayout empty=column();empty.setGravity(17);empty.setBackground(shape(panel,20));pad(empty,20);add(l,empty,-1,150);TextView icon=label("♫",32,accent);icon.setGravity(17);empty.addView(icon);TextView msg=label(!filter.isEmpty()?"No matching tracks":page.equals("Favorites")?"No favorites yet":playlist!=null?"Playlist is empty":"No music found",16,white);msg.setGravity(17);empty.addView(msg);TextView hint=label(!filter.isEmpty()?"Try another search":page.equals("Favorites")?"Tap the heart on a track":"Add music to your device",13,muted);hint.setGravity(17);empty.addView(hint);return;}for(int i=0;i<list.size();i++){Track t=list.get(i);int idx=i;LinearLayout item=row();pad(item,8);item.setBackground(shape(panel,16));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(64));lp.bottomMargin=dp(6);l.addView(item,lp);
 View art=artwork(t,24,12);add(item,art,48,48);
 LinearLayout info=column();info.setPadding(dp(10),0,0,0);weight(item,info);TextView name=label(t.title,16,svc!=null&&svc.current()!=null&&svc.current().id==t.id?accent:white);name.setSingleLine(true);if(svc!=null&&svc.current()!=null&&svc.current().id==t.id)name.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);info.addView(name);TextView artist=label(t.artist,13,muted);artist.setSingleLine(true);info.addView(artist);
 TextView fav=label(Library.favorite(this,t.id)?"♥":"♡",23,accent);fav.setGravity(17);add(item,fav,40,46);fav.setOnClickListener(v->{Library.toggle(this,t.id);populate(l,filtered());});
 TextView more=label("⋮",22,white);more.setGravity(17);add(item,more,30,46);more.setOnClickListener(v->trackMenu(v,t));item.setOnClickListener(v->play(list,idx));}}
 void play(ArrayList<Track> q,int i){if(svc==null)return;startService(new Intent(this,PlaybackService.class));svc.start(q,i);previousPage=page;page="Now playing";render();}
 void updateMini(){if(mini==null)return;mini.removeAllViews();Track t=svc==null?null:svc.current();if(t!=null){View cover=artwork(t,20,10);add(mini,cover,42,42);}LinearLayout info=column();info.setPadding(dp(8),0,0,0);TextView name=label(t==null?"Nothing playing":t.title,16,white);name.setSingleLine(true);info.addView(name);if(t!=null){TextView artist=label(t.artist,12,muted);artist.setSingleLine(true);info.addView(artist);}weight(mini,info);mini.setOnClickListener(v->{if(t!=null){previousPage=page;page="Now playing";render();}});button(mini,svc!=null&&svc.playing?"Ⅱ":"▶",()->{if(svc!=null)svc.toggle();});button(mini,"▶|",()->{if(svc!=null)svc.next();});}
 void playerView(){ScrollView playerScroll=new ScrollView(this);playerScroll.setFillViewport(true);body.addView(playerScroll);LinearLayout p=column();pad(p,20);playerScroll.addView(p);TextView back=label("‹  Back",18,accent);add(p,back,-1,48);back.setOnClickListener(v->{page=previousPage;render();});
 View art=artwork(svc==null?null:svc.current(),92,32);LinearLayout.LayoutParams cover=new LinearLayout.LayoutParams(-1,dp(240));cover.setMargins(0,dp(8),0,dp(16));p.addView(art,cover);
 Track t=svc==null?null:svc.current();TextView title=label(t==null?"Nothing playing":t.title,24,white);title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);title.setGravity(17);add(p,title,-1,48);TextView artist=label(t==null?"":t.artist,16,muted);artist.setGravity(17);add(p,artist,-1,30);
 seek=new SeekBar(this);add(p,seek,-1,42);seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int n,boolean user){if(user&&svc!=null)svc.seek(n);}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}});
 clock=label("",13,muted);clock.setGravity(17);add(p,clock,-1,24);
 LinearLayout controls=row();controls.setGravity(17);add(p,controls,-1,64);button(controls,"⤨",()->{if(svc!=null)svc.shuffle=!svc.shuffle;svc.saveSettings();render();});button(controls,"|◀",()->{if(svc!=null)svc.prev();render();});roundButton(controls,svc!=null&&svc.playing?"Ⅱ":"▶","Play / pause",60,accent,()->{if(svc!=null)svc.toggle();render();});button(controls,"▶|",()->{if(svc!=null)svc.next();render();});button(controls,"↻",()->{if(svc!=null)svc.repeat=!svc.repeat;svc.saveSettings();render();});
 TextView fav=label(t!=null&&Library.favorite(this,t.id)?"♥  Favorites":"♡  Favorites",17,accent);fav.setGravity(17);add(p,fav,-1,44);fav.setOnClickListener(v->{if(t!=null){Library.toggle(this,t.id);render();}});
 TextView eq=label("Bass boost",16,white);add(p,eq,-1,32);SeekBar bass=new SeekBar(this);bass.setMax(1000);bass.setProgress(svc==null?0:svc.bass);add(p,bass,-1,40);bass.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int n,boolean u){if(u&&svc!=null)svc.setBass(n);}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}});
 TextView eqTitle=label("Equalizer",16,white);add(p,eqTitle,-1,32);
 LinearLayout bands=row();add(p,bands,-1,88);
 for(int i=0;i<5;i++){final int band=i;LinearLayout cell=column();weight(bands,cell);TextView hz=label(new String[]{"60","230","910","3.6k","14k"}[i],12,muted);hz.setGravity(17);cell.addView(hz);SeekBar slider=new SeekBar(this);slider.setMax(3000);slider.setProgress(1500+(svc==null?0:svc.levels[i]));cell.addView(slider);slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int n,boolean u){if(u&&svc!=null)svc.setBand(band,n-1500);}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}});}
 updatePlayer();}
 String fmt(int ms){int s=Math.max(0,ms/1000);return String.format(Locale.US,"%d:%02d",s/60,s%60);}
 void updatePlayer(){if(seek==null||svc==null)return;int d=Math.max(0,svc.duration()),pos=svc.position();seek.setMax(Math.max(1,d));seek.setProgress(pos);if(clock!=null)clock.setText(fmt(pos)+" / "+fmt(d));}
 android.content.SharedPreferences prefs(){return getSharedPreferences("lists",0);}
 Set<String> names(){return new TreeSet<>(prefs().getStringSet("names",Collections.emptySet()));}
 Set<String> members(String n){return new HashSet<>(prefs().getStringSet("list:"+n,Collections.emptySet()));}
 void createPlaylist(){EditText e=new EditText(this);e.setHint("Playlist name");new AlertDialog.Builder(this).setTitle("New playlist").setView(e).setPositiveButton("Create",(d,w)->{String n=e.getText().toString().trim();if(!n.isEmpty()){Set<String>s=names();if(!s.add(n)){android.widget.Toast.makeText(this,"Playlist already exists",android.widget.Toast.LENGTH_SHORT).show();return;}prefs().edit().putStringSet("names",s).apply();render();}}).setNegativeButton("Cancel",null).show();}
 void managePlaylist(String name){
 new AlertDialog.Builder(this).setTitle(name).setItems(new String[]{"Rename","Delete"},(d,w)->{
 if(w==0){EditText e=new EditText(this);e.setText(name);e.setSelection(name.length());new AlertDialog.Builder(this).setTitle("Rename playlist").setView(e).setPositiveButton("Save",(a,b)->{
 String n=e.getText().toString().trim();if(n.isEmpty()||n.equals(name))return;Set<String> ns=names();if(ns.contains(n)){android.widget.Toast.makeText(this,"Playlist already exists",android.widget.Toast.LENGTH_SHORT).show();return;}Set<String> tracks=members(name);ns.remove(name);ns.add(n);prefs().edit().putStringSet("names",ns).remove("list:"+name).putStringSet("list:"+n,tracks).apply();render();
 }).setNegativeButton("Cancel",null).show();}
 else new AlertDialog.Builder(this).setTitle("Delete playlist?").setMessage("Music files will not be deleted.").setPositiveButton("Delete",(a,b)->{Set<String> ns=names();ns.remove(name);prefs().edit().putStringSet("names",ns).remove("list:"+name).apply();render();}).setNegativeButton("Cancel",null).show();
 }).show();
 }
 void trackMenu(View v,Track t){PopupMenu m=new PopupMenu(this,v);m.getMenu().add("Track details");m.getMenu().add("Add to playlist");if(playlist!=null)m.getMenu().add("Remove from playlist");m.setOnMenuItemClickListener(i->{if(i.getTitle().equals("Track details")){new AlertDialog.Builder(this).setTitle("Track details").setMessage(t.title+"\\n"+t.artist).setPositiveButton("OK",null).show();}else if(i.getTitle().equals("Remove from playlist")){Set<String>s=members(playlist);s.remove(""+t.id);prefs().edit().putStringSet("list:"+playlist,s).apply();render();}else{ArrayList<String> ns=new ArrayList<>(names());if(ns.isEmpty()){createPlaylist();return true;}new AlertDialog.Builder(this).setTitle("Add to playlist").setItems(ns.toArray(new String[0]),(d,w)->{String n=ns.get(w);Set<String>s=members(n);s.add(""+t.id);prefs().edit().putStringSet("list:"+n,s).apply();}).show();}return true;});m.show();}
  View artwork(Track t,int size,int radius){
 TextView v=label("♫",size,accent);v.setGravity(17);v.setBackground(shape(panel,radius));v.setClipToOutline(true);
 if(t!=null&&Build.VERSION.SDK_INT>=29){try{android.graphics.Bitmap bmp=getContentResolver().loadThumbnail(t.uri,new android.util.Size(256,256),null);if(bmp!=null){v.setText("");v.setBackground(new android.graphics.drawable.BitmapDrawable(getResources(),bmp));}}catch(Exception ignored){}}
 return v;
 }
  void settings(){
 String[] options={"Refresh music library","Playback settings","About Xyphora"};
 new AlertDialog.Builder(this).setTitle("Settings").setItems(options,(d,w)->{
 if(w==0){refresh();android.widget.Toast.makeText(this,"Library refreshed",android.widget.Toast.LENGTH_SHORT).show();}
 else if(w==1){playbackSettings();}
 else new AlertDialog.Builder(this).setTitle("Xyphora").setMessage("Local music player · v0.1").setPositiveButton("OK",null).show();
 }).setNegativeButton("Close",null).show();
 }
 void playbackSettings(){
 if(svc==null)return;
 boolean[] values={svc.shuffle,svc.repeat};
 new AlertDialog.Builder(this).setTitle("Playback settings")
 .setMultiChoiceItems(new String[]{"Shuffle","Repeat"},values,(d,w,checked)->{values[w]=checked;if(svc!=null){if(w==0)svc.shuffle=checked;else svc.repeat=checked;svc.saveSettings();}})
 .setPositiveButton("Done",(d,w)->render()).show();
 }
}
