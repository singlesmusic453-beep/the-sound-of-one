package com.singlesmusic.soundofone;
final class ArtworkSizing {
 static int sample(int w,int h,int target){if(w<=0||h<=0||target<=0)return 1;int longest=Math.max(w,h),n=1;while(longest/(n*2L)>=target&&n<(1<<29))n*=2;return n;}
}
