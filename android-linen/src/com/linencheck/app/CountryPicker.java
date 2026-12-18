package com.linencheck.app;
import android.app.*;
import android.text.*;
import android.widget.*;
import java.util.*;
import java.text.Collator;
final class CountryPicker {
 static String label(String code,String lang){return code==null||code.isEmpty()?"":new Locale("",code).getDisplayCountry(Locale.forLanguageTag(lang));}
 static String code(EditText e){Object tag=e.getTag();return tag instanceof String?(String)tag:"";}
 static void set(MainActivity a,EditText e,String c){e.setTag(c);e.setText(label(c,a.language()));}
 static EditText field(MainActivity a,LinearLayout f,String initial){
   a.add(f,a.t("ui_country",14,MainActivity.MUTED,true),10);
   EditText e=a.field("ui_country_choose","",android.text.InputType.TYPE_CLASS_TEXT);e.setFocusable(false);e.setClickable(true);e.setContentDescription(a.tr("ui_country"));set(a,e,initial);e.setOnClickListener(v->choose(a,e));a.add(f,e,2);return e;
 }
 static EditText locality(MainActivity a,LinearLayout f,String key,String initial,EditText country){
   a.add(f,a.t(key,14,MainActivity.MUTED,true),10);
   AutoCompleteTextView e=new AutoCompleteTextView(a);e.setSingleLine(true);e.setTextColor(MainActivity.INK);e.setTextSize(16);e.setHint(a.tr(key));e.setText(initial);e.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
   e.setBackground(Visuals.surface(a,0xfffafaf7,0xffd9dfd9,14));e.setMinHeight(a.dp(52));e.setPadding(a.dp(13),a.dp(11),a.dp(13),a.dp(11));e.setThreshold(1);e.setContentDescription(a.tr(key));
   Runnable refresh=()->{Set<String> names=new TreeSet<>();String c=code(country);
     for(String pref:new String[]{"profile_local_v4","region_v3_1","region_v3_2","region_v3_3"}){android.content.SharedPreferences p=a.getSharedPreferences(pref,0);String n=p.getString(key,"");if(!n.isEmpty()&&c.equals(p.getString("country","")))names.add(n);}
     if(a.meterUI!=null)for(MeterDb.Obj o:a.meterUI.db.objects())if(c.equals(o.country)){String n=key.equals("region")?o.region:o.city;if(!n.isEmpty())names.add(n);}
     e.setAdapter(new ArrayAdapter<String>(a,android.R.layout.simple_dropdown_item_1line,new ArrayList<>(names)));
   };
   refresh.run();e.setOnFocusChangeListener((v,focus)->{if(focus)refresh.run();});a.add(f,e,2);return e;
 }
 static void choose(MainActivity a,EditText e){Locale lang=Locale.forLanguageTag(a.language());String[] all=Locale.getISOCountries();Collator col=Collator.getInstance(lang);Arrays.sort(all,(x,y)->col.compare(label(x,a.language()),label(y,a.language())));
 LinearLayout box=a.col();box.setPadding(a.dp(16),a.dp(8),a.dp(16),a.dp(8));EditText query=a.field("ui_search","",android.text.InputType.TYPE_CLASS_TEXT);a.add(box,query,0);ListView list=new ListView(a);box.addView(list,new LinearLayout.LayoutParams(-1,a.dp(320)));
 List<String> filtered=new ArrayList<>();ArrayAdapter<String> adapter=new ArrayAdapter<>(a,android.R.layout.simple_list_item_1,new ArrayList<>());list.setAdapter(adapter);
 Runnable refresh=()->{String q=query.getText().toString().trim().toLowerCase(lang);filtered.clear();adapter.clear();for(String c:all){String n=label(c,a.language());if(n.toLowerCase(lang).contains(q)||c.toLowerCase(Locale.ROOT).equals(q)){filtered.add(c);adapter.add(n);}}adapter.notifyDataSetChanged();};refresh.run();
 query.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int count,int after){}public void onTextChanged(CharSequence s,int st,int before,int count){refresh.run();}public void afterTextChanged(Editable s){}});
 AlertDialog d=new AlertDialog.Builder(a).setTitle(a.tr("ui_country_choose")).setView(box).setNegativeButton(a.tr("cancel"),null).create();list.setOnItemClickListener((p,v,pos,id)->{set(a,e,filtered.get(pos));d.dismiss();});d.show();
 }
}
