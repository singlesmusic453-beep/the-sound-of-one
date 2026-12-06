package com.singlesmusic.soundofone;
import android.content.ContentUris;
import android.net.Uri;
import android.provider.MediaStore;
final class Track {
 final long id, duration, albumId, added; final String title, artist, album, folder; final Uri uri; final boolean video;
 Track(long id,String title,String artist,String album,long albumId,long duration,String folder){this(id,title,artist,album,albumId,duration,folder,0);}
 Track(long id,String title,String artist,String album,long albumId,long duration,String folder,long added){this(id,title,artist,album,albumId,duration,folder,added,ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,id),false);}
 Track(long id,String title,String artist,String album,long albumId,long duration,String folder,long added,Uri uri,boolean video){this.video=video;this.added=added;this.id=id;this.title=title;this.artist=artist;this.album=album;this.albumId=albumId;this.duration=duration;this.folder=folder;this.uri=uri;}
}