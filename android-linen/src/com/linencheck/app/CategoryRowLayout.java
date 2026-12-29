package com.linencheck.app;
/** Category row geometry in dp; reserve amount and marker explicitly, leaving label flexible. */
final class CategoryRowLayout {
 final int icon,marker,amount,label,gap,height;
 CategoryRowLayout(int inner,boolean hasAmount,float amountPreferred,float fontHeight){
  int w=Math.max(1,inner);gap=w>=220?4:2;
  marker=Math.min(16,Math.max(1,w/10));icon=Math.min(32,Math.max(1,w/6));
  int left=Math.max(1,w-icon-marker-(hasAmount?3:2)*gap);
  amount=hasAmount?Math.min(Math.max(40,(int)Math.ceil(amountPreferred)+4),Math.max(1,(int)(left*.45f))):0;
  label=Math.max(1,left-amount);
  height=Math.max(38,(int)Math.ceil(fontHeight)+8);
 }
}
