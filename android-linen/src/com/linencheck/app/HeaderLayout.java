package com.linencheck.app;
/** Geometry of the approved header. All quantities are dp, derived from actual width and measured text. */
final class HeaderLayout {
 final int wallet,profile,title,height,caption,gap;
 HeaderLayout(int innerWidth,float labelWidth,float labelHeight){
  int w=Math.max(1,innerWidth);
  gap=w>=260?6:3;
  wallet=Math.min(w/4,w>=290?58:48);
  profile=Math.min(Math.max(66,(int)Math.ceil(labelWidth)+18),Math.max(1,(int)(w*.37f)));
  title=Math.max(1,w-wallet-profile-gap*2);
  caption=Math.max(17,(int)Math.ceil(labelHeight)+2);
  height=Math.max(64,8+30+3+caption+8);
 }
}
