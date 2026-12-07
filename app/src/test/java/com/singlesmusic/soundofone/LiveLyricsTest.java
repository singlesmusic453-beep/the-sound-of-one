package com.singlesmusic.soundofone;
import org.junit.Test;
import static org.junit.Assert.*;
public class LiveLyricsTest {
 @Test public void timestampsAndOffset(){java.util.ArrayList<LiveLyrics.Line> l=LiveLyrics.parse("[offset:100]\n[00:01.20][00:03.000]Hello\n[00:02.50]Next");assertEquals(3,l.size());assertEquals(1300,l.get(0).ms);assertEquals(2600,l.get(1).ms);assertEquals(3100,l.get(2).ms);assertEquals(1,LiveLyrics.active(l,2700));assertEquals(-1,LiveLyrics.active(l,0));}
}
