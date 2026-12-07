package com.singlesmusic.soundofone;
import org.junit.Test;
import static org.junit.Assert.*;
public class ArtworkSizingTest {
 @Test public void largeArtRetainsRequestedDetail(){assertEquals(2,ArtworkSizing.sample(3000,3000,1080));assertEquals(1,ArtworkSizing.sample(1200,1200,1080));assertEquals(4,ArtworkSizing.sample(4096,4096,1024));}
 @Test public void smallSourceIsNotUpsampled(){assertEquals(1,ArtworkSizing.sample(192,192,1080));assertEquals(1,ArtworkSizing.sample(0,0,1080));}
 @Test public void thumbnailsUseSeparateSize(){assertEquals(4,ArtworkSizing.sample(2000,2000,384));}
}
