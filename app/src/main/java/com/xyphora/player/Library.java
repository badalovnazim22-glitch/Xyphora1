package com.xyphora.player;
import android.content.*; import android.database.Cursor; import android.provider.MediaStore; import android.net.Uri; import java.util.*;
public class Library {
 public static ArrayList<Track> scan(Context c){
 ArrayList<Track> list=new ArrayList<>(); Uri base=MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
 String[] cols={"_id","title","artist","album"};
 try(Cursor cur=c.getContentResolver().query(base,cols,"is_music != 0",null,"title COLLATE NOCASE ASC")){
 if(cur!=null) while(cur.moveToNext()){long id=cur.getLong(0);list.add(new Track(id,cur.getString(1),cur.getString(2),cur.getString(3),ContentUris.withAppendedId(base,id)));}
 }catch(SecurityException ignored){} return list;
 }
 public static boolean favorite(Context c,long id){return c.getSharedPreferences("music",0).getBoolean("fav"+id,false);}
 public static void toggle(Context c,long id){c.getSharedPreferences("music",0).edit().putBoolean("fav"+id,!favorite(c,id)).apply();}
}
