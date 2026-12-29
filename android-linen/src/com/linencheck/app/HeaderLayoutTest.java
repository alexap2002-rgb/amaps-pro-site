package com.linencheck.app;
public class HeaderLayoutTest {
 static int n;static void check(boolean ok){if(!ok)throw new AssertionError("header check "+n);n++;}
 public static void main(String[] args){
  for(int width:new int[]{240,266,296,336,376,450,700})for(float scale:new float[]{1f,1.25f,1.5f,2f})for(String lang:LocaleText.CODES){
   String label=LocaleText.tr(lang,"nav_profile");float text=label.length()*8*scale;HeaderLayout g=new HeaderLayout(width,text,16*scale);
   check(g.wallet+g.profile+g.title+2*g.gap<=width);check(g.title>=width*.32f);check(g.profile>=48&&g.wallet>=48);check(g.height>=8+30+3+g.caption+8);check(g.caption>=16*scale);check(g.profile>=Math.ceil(text)+18||g.profile==(int)(width*.37f));
  }
  System.out.println("PASS: "+n+" adaptive premium header geometry checks");
 }
}
