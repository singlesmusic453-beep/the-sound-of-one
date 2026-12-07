package com.singlesmusic.soundofone;
import android.content.*;
import java.io.*;
import java.util.*;
import java.util.regex.*;
final class LiveLyrics {
 static final class Line{final long ms;final String words;Line(long m,String w){ms=m;words=w;}}
 static final Pattern TIME=Pattern.compile("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?\\]");
 static ArrayList<Line> parse(String raw){ArrayList<Line> list=new ArrayList<>();long offset=0;Matcher o=Pattern.compile("\\[offset:([+-]?\\d+)\\]",Pattern.CASE_INSENSITIVE).matcher(raw);if(o.find())try{offset=Long.parseLong(o.group(1));}catch(Exception ignored){}
 for(String s:raw.split("\\r?\\n")){Matcher m=TIME.matcher(s);ArrayList<Long> times=new ArrayList<>();int end=0;while(m.find()){String f=m.group(3);long fraction=f==null?0:Long.parseLong((f+"000").substring(0,3));times.add(Math.max(0,Long.parseLong(m.group(1))*60000+Long.parseLong(m.group(2))*1000+fraction+offset));end=m.end();}String words=s.substring(end).trim();for(long t:times)if(list.size()<20000)list.add(new Line(t,words));}list.sort(Comparator.comparingLong(l->l.ms));return list;}
 static int active(List<Line> lines,long ms){int lo=0,hi=lines.size()-1,best=-1;while(lo<=hi){int mid=(lo+hi)>>>1;if(lines.get(mid).ms<=ms){best=mid;lo=mid+1;}else hi=mid-1;}return best;}
 static String read(InputStream in)throws IOException{if(in==null)throw new IOException("File unavailable");try(InputStream input=in;ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[4096];int n;while((n=input.read(b))!=-1){if(out.size()+n>512*1024)throw new IOException("LRC file too large");out.write(b,0,n);}return out.toString("UTF-8").replace("\ufeff","");}}
 static String key(Track t){return t.id+"_"+t.added;}
 static String get(Context c,Track t){return c.getSharedPreferences("lyrics_v1",0).getString(key(t),"");}
 static void save(Context c,Track t,String value){c.getSharedPreferences("lyrics_v1",0).edit().putString(key(t),value).apply();}
}
