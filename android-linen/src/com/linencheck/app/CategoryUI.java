package com.linencheck.app;
import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.view.*;
import android.widget.*;
import java.util.*;

final class CategoryUI {
 final MainActivity a;final int mode;
 CategoryUI(MainActivity a,int mode){this.a=a;this.mode=mode;}
 SharedPreferences prefs(){return a.getSharedPreferences("category_v6_"+mode,0);}
 List<String> merged(List<String> base,String key){Set<String> extra=prefs().getStringSet(key,Collections.emptySet());List<String> added=new ArrayList<>(extra);Collections.sort(added);base.addAll(added);return base;}
 List<String> allGroups(){return merged(CategoryData.groups(mode),"groups");}
 List<String> allSubs(String group){return merged(CategoryData.children(mode,group),"sub:"+group);}
 List<String> groups(){List<String> out=allGroups();out.removeIf(k->hidden(null,k));if(out.isEmpty())out.add("Прочее");return out;}
 List<String> subs(String group){List<String> out=allSubs(group);out.removeIf(k->hidden(group,k));return out;}
 String id(String parent,String key){String par=parent==null?"":parent;return par.length()+":"+par+key;}
 boolean hidden(String parent,String key){return prefs().getBoolean("hide:"+id(parent,key),false);}
 String label(String key){return label(null,key);}
 String label(String parent,String key){return prefs().getString("alias:"+id(parent,key),key.startsWith(CategoryData.CUSTOM)?CategoryData.rawName(key):a.tr(key));}
 void edit(String parent,String key,Runnable done){new AlertDialog.Builder(a).setTitle(label(parent,key)).setItems(new String[]{a.tr("ui_rename"),a.tr("ui_hide")},(d,n)->{
 if(n==1){prefs().edit().putBoolean("hide:"+id(parent,key),true).commit();done.run();return;}
 EditText name=a.field("ui_category_name",label(parent,key),android.text.InputType.TYPE_CLASS_TEXT);
 AlertDialog x=new AlertDialog.Builder(a).setTitle(a.tr("ui_rename")).setView(name).setNegativeButton(a.tr("cancel"),null).setPositiveButton(a.tr("save"),null).create();
 x.setOnShowListener(v->x.getButton(-1).setOnClickListener(w->{try{String val=CategoryData.rawName(CategoryData.custom(name.getText().toString()));for(String other:parent==null?allGroups():allSubs(parent))if(!other.equals(key)&&label(parent,other).equalsIgnoreCase(val))throw new IllegalArgumentException();if(!prefs().edit().putString("alias:"+id(parent,key),val).commit())throw new IllegalStateException();x.dismiss();done.run();}catch(Exception e){name.setError(a.tr("ui_duplicate_name"));}}));x.show();
 }).setNegativeButton(a.tr("cancel"),null).show();}
 void restore(){List<String> ids=new ArrayList<>(),labels=new ArrayList<>();for(String g:allGroups()){if(hidden(null,g)){ids.add(id(null,g));labels.add(decorated(g));}for(String sub:allSubs(g))if(hidden(g,sub)){ids.add(id(g,sub));labels.add(label(g)+" / "+label(g,sub));}}
 if(ids.isEmpty()){Toast.makeText(a,a.tr("ui_unspecified"),Toast.LENGTH_SHORT).show();return;}new AlertDialog.Builder(a).setTitle(a.tr("ui_restore")).setItems(labels.toArray(new String[0]),(d,n)->{prefs().edit().remove("hide:"+ids.get(n)).commit();a.show(mode);}).setNegativeButton(a.tr("cancel"),null).show();}

 String icon(String key){return CategoryData.icon(mode,key);}
 String decorated(String key){return icon(key)+"  "+label(key);}
 boolean addName(String parent,String name){
   String key=CategoryData.custom(name),text=CategoryData.rawName(key);
   List<String> existing=parent==null?allGroups():allSubs(parent);
   for(String x:existing)if(label(parent,x).equalsIgnoreCase(text))return false;
   String pref=parent==null?"groups":"sub:"+parent;
   Set<String> copy=new HashSet<>(prefs().getStringSet(pref,Collections.emptySet()));
   if(copy.size()>=100)return false;copy.add(key);return prefs().edit().putStringSet(pref,copy).commit();
 }
 void addDialog(String group,Runnable done){EditText name=a.field("ui_category_name","",android.text.InputType.TYPE_CLASS_TEXT);
 LinearLayout f=a.col();f.setPadding(a.dp(20),a.dp(8),a.dp(20),a.dp(8));a.add(f,name,0);
 AlertDialog d=new AlertDialog.Builder(a).setTitle(a.tr(group==null?"ui_add_category":"ui_add_own")).setView(a.formScroll(f)).setNegativeButton(a.tr("cancel"),null).setPositiveButton(a.tr("save"),null).create();
 d.setOnShowListener(v->d.getButton(-1).setOnClickListener(w->{try{if(!addName(group,name.getText().toString()))throw new IllegalArgumentException();d.dismiss();done.run();}catch(Exception e){name.setError(a.tr("ui_duplicate_name"));}}));d.show();d.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);}
 LinearLayout item(String parent,String key,String amount,String mark,Runnable open,int level){
   return new CategoryRow(parent,key,amount,mark,open,level);
 }
 final class CategoryRow extends LinearLayout {
   final TextView name,price,marker;final View image;final LayoutParams iLp,nLp,pLp,mLp;
   final float density;final boolean hasAmount;final int preferred;
   CategoryRow(String parent,String key,String amount,String mark,Runnable open,int level){
    super(a);density=getResources().getDisplayMetrics().density;preferred=level==0?17:15;hasAmount=!amount.isEmpty();
    setOrientation(HORIZONTAL);setGravity(Gravity.CENTER_VERTICAL);setPadding(a.dp(10),a.dp(7),a.dp(10),a.dp(7));
    Visuals.metalButton(a,this,level==0,12);setOnClickListener(v->open.run());setContentDescription(label(parent,key)+(hasAmount?", "+amount:""));
    String drawn=CategoryData.drawnIcon(key);
    if(!drawn.isEmpty())image=new Visuals.Glyph(a,drawn,0xffecd095);
    else {TextView emoji=a.t(icon(key),22,MainActivity.INK,false);emoji.setGravity(Gravity.CENTER);if(!emoji.getPaint().hasGlyph(icon(key)))emoji.setText("📌");image=emoji;}
    image.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);iLp=new LayoutParams(a.dp(32),a.dp(32));addView(image,iLp);
    name=a.t(label(parent,key),preferred,MainActivity.INK,level==0);oneLine(name);name.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
    name.setEllipsize(android.text.TextUtils.TruncateAt.END);nLp=new LayoutParams(0,a.dp(38),1);addView(name,nLp);
    price=a.t(amount,16,MainActivity.MUTED,false);oneLine(price);price.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);pLp=new LayoutParams(a.dp(68),a.dp(38));if(hasAmount)addView(price,pLp);
    marker=a.t(mark,16,MainActivity.MUTED,false);oneLine(marker);marker.setGravity(Gravity.CENTER);mLp=new LayoutParams(a.dp(16),a.dp(38));addView(marker,mLp);
   }
   void oneLine(TextView text){text.setSingleLine(true);text.setMaxLines(1);text.setHorizontallyScrolling(false);text.setIncludeFontPadding(false);text.setLineSpacing(0,1);text.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
   float sp(int size){return android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP,size,getResources().getDisplayMetrics());}
   android.graphics.Paint measure(TextView v,int size){android.graphics.Paint p=new android.graphics.Paint(v.getPaint());p.setTextSize(sp(size));return p;}
   void fit(TextView v,int size,int actual,boolean ellipsis){android.graphics.Paint p=measure(v,size);float width=p.measureText(v.getText().toString());float desired=width>actual&&width>0?sp(size)*Math.max(1,actual)/width:sp(size);if(ellipsis)desired=Math.max(sp(11),desired);v.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,desired);}
   @Override protected void onMeasure(int ws,int hs){
    int inner=Math.max(1,MeasureSpec.getSize(ws)-getPaddingLeft()-getPaddingRight());android.graphics.Paint p=measure(price,16);android.graphics.Paint.FontMetrics f=measure(name,17).getFontMetrics();
    CategoryRowLayout g=new CategoryRowLayout(Math.round(inner/density),hasAmount,p.measureText(price.getText().toString())/density,(f.bottom-f.top)/density);
    iLp.width=a.dp(g.icon);iLp.height=a.dp(32);iLp.rightMargin=a.dp(g.gap);mLp.width=a.dp(g.marker);mLp.height=a.dp(g.height);mLp.leftMargin=a.dp(g.gap);
    pLp.width=a.dp(g.amount);pLp.height=a.dp(g.height);pLp.leftMargin=a.dp(g.gap);nLp.height=a.dp(g.height);
    fit(name,preferred,a.dp(g.label)-2,true);if(hasAmount)fit(price,16,a.dp(g.amount)-2,false);fit(marker,16,a.dp(g.marker)-1,false);
    super.onMeasure(ws,hs);
   }
 }
 void render(LinearLayout parent){LinearLayout c=a.card(parent,MainActivity.WHITE);a.add(c,a.t("ui_categories_title",21,MainActivity.INK,true),0);a.add(c,a.t("ui_edit_hint",13,MainActivity.MUTED,false),5);
 for(String g:groups()){LinearLayout body=a.col();body.setVisibility(View.GONE);
   LinearLayout head=item(null,g,mode==MainActivity.PERSONAL?a.money(total(g,null)):"","⌄",()->body.setVisibility(body.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE),0);
   head.setOnLongClickListener(v->{edit(null,g,()->a.show(mode));return true;});a.add(c,head,7);a.add(c,body,0);
   Runnable[] refresh=new Runnable[1];refresh[0]=()->{body.removeAllViews();for(String sub:subs(g)){LinearLayout child=item(g,sub,mode==MainActivity.PERSONAL?a.money(total(g,sub)):"",mode==MainActivity.PERSONAL?"›":"＋",()->{if(mode==MainActivity.PERSONAL)detail(g,sub);else a.expenseDialog(mode,g,sub);},1);child.setOnLongClickListener(v->{edit(g,sub,refresh[0]);return true;});a.add(body,child,1);}
   a.add(body,a.button("ui_add_own",()->addDialog(g,refresh[0]),false),4);
   a.add(body,a.button("ui_add_expense",()->a.expenseDialog(mode,g,""),false),4);};refresh[0].run();}
 a.add(c,a.button("ui_add_category",()->addDialog(null,()->a.show(mode)),false),9);a.add(c,a.button("ui_restore",this::restore,false),5);
 }
 java.math.BigDecimal total(String g,String sub){java.math.BigDecimal n=java.math.BigDecimal.ZERO;org.json.JSONArray rows=a.personalData();for(int i=0;i<rows.length();i++){org.json.JSONObject x=rows.optJSONObject(i);if(x==null||!x.optBoolean("paid")||!x.optString("date").startsWith(a.personalMonth+"-")||!g.equals(CategoryData.existing(x.optString("category")))||sub!=null&&!sub.equals(x.optString("subcategory")))continue;try{n=n.add(Finance.amount(x.optString("sum")));}catch(Exception ignored){}}return n;}
 void detail(String g,String sub){LinearLayout f=a.col();f.setPadding(a.dp(18),a.dp(6),a.dp(18),a.dp(12));a.line(f,a.personalMonth,a.money(total(g,sub)),MainActivity.INK);org.json.JSONArray rows=a.personalData();for(int i=rows.length()-1;i>=0;i--){org.json.JSONObject x=rows.optJSONObject(i);if(x==null||!x.optBoolean("paid")||!x.optString("date").startsWith(a.personalMonth+"-")||!g.equals(CategoryData.existing(x.optString("category")))||!sub.equals(x.optString("subcategory")))continue;a.line(f,x.optString("title")+" · "+x.optString("date"),a.money(Finance.amount(x.optString("sum"))),MainActivity.INK);}ScrollView sc=new ScrollView(a);sc.addView(f);new AlertDialog.Builder(a).setTitle(label(g,sub)).setView(sc).setNegativeButton(a.tr("back"),null).setPositiveButton(a.tr("ui_add_expense"),(d,n)->a.expenseDialog(mode,g,sub)).show();}
 final class Selection{
   final Spinner group,sub;List<String> gs,ss;String preferred,initialGroup,lastGroup="";
   Selection(LinearLayout f,String g,String s){group=new Spinner(a);sub=new Spinner(a);preferred=s;initialGroup=g;
   a.add(f,a.t("Категория",14,MainActivity.MUTED,true),6);a.add(f,group,0);
   a.add(f,a.t("ui_subcategory",14,MainActivity.MUTED,true),6);a.add(f,sub,0);
   gs=groups();group.setAdapter(new ArrayAdapter<String>(a,android.R.layout.simple_spinner_dropdown_item,display(gs,null)));
   group.setSelection(Math.max(0,gs.indexOf(g)));loadSubs();
   group.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onNothingSelected(android.widget.AdapterView<?> x){}public void onItemSelected(android.widget.AdapterView<?> x,View v,int pos,long id){loadSubs();}});
   }
   String[] display(List<String> keys,String parent){String[] labels=new String[keys.size()];for(int i=0;i<keys.size();i++)labels[i]=keys.get(i).isEmpty()?a.tr("ui_unspecified"):icon(keys.get(i))+"  "+label(parent,keys.get(i));return labels;}
   void loadSubs(){String current=group();if(current.equals(lastGroup)&&ss!=null)return;String previous=current.equals(initialGroup)?preferred:"";lastGroup=current;ss=subs(current);ss.add(0,"");sub.setAdapter(new ArrayAdapter<String>(a,android.R.layout.simple_spinner_dropdown_item,display(ss,group())));sub.setSelection(Math.max(0,ss.indexOf(previous)));if(current.equals(initialGroup))preferred="";}
   String group(){int i=group.getSelectedItemPosition();return i<0||i>=gs.size()?gs.get(0):gs.get(i);}
   String sub(){int i=sub.getSelectedItemPosition();return i<0||i>=ss.size()?"":ss.get(i);}
 }
}
