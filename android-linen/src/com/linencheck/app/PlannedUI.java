package com.linencheck.app;
import android.app.*;
import android.content.*;
import android.widget.*;
import org.json.*;
import java.time.*;
import java.util.*;
final class PlannedUI {
 final MainActivity a;PlannedUI(MainActivity a){this.a=a;}
 SharedPreferences prefs(){return a.getSharedPreferences("personal_v2",0);}
 JSONArray list(){try{return new JSONArray(prefs().getString("planned_v8","[]"));}catch(Exception e){return new JSONArray();}}
 boolean append(JSONObject r){JSONArray p=list();p.put(r);return prefs().edit().putString("planned_v8",p.toString()).commit();}
 void show(){a.heading("p_title","p_hint");a.add(a.root,a.button("p_new",()->new QuickExpenseUI(a,MainActivity.PERSONAL,"ЖКХ","",true).open(),true),10);
 JSONArray p=list();List<JSONObject> sorted=new ArrayList<>();for(int i=0;i<p.length();i++)if(p.optJSONObject(i)!=null)sorted.add(p.optJSONObject(i));sorted.sort(Comparator.comparing(x->x.optString("date")));
 CategoryUI cat=new CategoryUI(a,MainActivity.PERSONAL);for(JSONObject x:sorted){String id=x.optString("id"),due=x.optString("date");LinearLayout c=a.card(a.root,MainActivity.WHITE);a.add(c,a.t(cat.decorated(x.optString("category"))+" · "+x.optString("title"),18,MainActivity.INK,true),0);a.line(c,due+" · "+a.tr("p_"+x.optString("period")),a.money(Finance.amount(x.optString("sum"))),MainActivity.INK);if(due.compareTo(LocalDate.now().toString())<0)a.add(c,a.t("p_overdue",14,MainActivity.AMBER,true),5);
 a.add(c,a.button("p_mark",()->pay(id,due),true),8);a.add(c,a.button("Удалить запись",()->new AlertDialog.Builder(a).setTitle(a.tr("p_remove")).setNegativeButton(a.tr("cancel"),null).setPositiveButton(a.tr("Удалить"),(d,n)->remove(id,due)).show(),false),4);}
 JSONArray entries=a.personalData();int legacy=0;for(int i=0;i<entries.length();i++){JSONObject x=entries.optJSONObject(i);if(x==null||x.optBoolean("paid"))continue;legacy++;String id=x.optString("id");LinearLayout c=a.card(a.root,MainActivity.WHITE);a.add(c,a.t(x.optString("title"),18,MainActivity.INK,true),0);a.line(c,x.optString("date"),a.money(Finance.amount(x.optString("sum"))),MainActivity.AMBER);a.add(c,a.t("p_legacy",13,MainActivity.MUTED,false),5);a.add(c,a.button("p_mark",()->legacyPay(id),true),8);a.add(c,a.button("Удалить запись",()->new AlertDialog.Builder(a).setTitle(a.tr("Удалить расход?")).setNegativeButton(a.tr("cancel"),null).setPositiveButton(a.tr("Удалить"),(d,n)->{a.changePersonal(id,true);a.show(MainActivity.PLANNED);}).show(),false),4);}
 if(sorted.isEmpty()&&legacy==0)a.add(a.root,a.t("fc_due_empty",16,MainActivity.MUTED,false),18);}
 void pay(String id,String due){try{JSONArray p=list(),e=a.personalData(),next=new JSONArray();boolean found=false;String occurrence=PaymentMath.key(id,due);for(int i=0;i<e.length();i++)if(occurrence.equals(e.getJSONObject(i).optString("occurrence")))return;
 for(int i=0;i<p.length();i++){JSONObject r=p.getJSONObject(i);if(!id.equals(r.optString("id"))||!due.equals(r.optString("date"))){next.put(r);continue;}found=true;JSONObject entry=new JSONObject(r.toString()).put("id",UUID.randomUUID().toString()).put("date",LocalDate.now().toString()).put("paid",true).put("occurrence",occurrence).put("dueDate",due);e.put(entry);LocalDate date=PaymentMath.next(LocalDate.parse(due),r.getString("period"),r.getInt("anchor"));if(date!=null)next.put(r.put("date",date.toString()));}
 if(!found)return;if(!prefs().edit().putString("planned_v8",next.toString()).putString("expenses",e.toString()).commit())throw new IllegalStateException();a.show(MainActivity.PLANNED);}catch(Exception ex){error();}}
 void remove(String id,String due){JSONArray p=list(),next=new JSONArray();for(int i=0;i<p.length();i++){JSONObject x=p.optJSONObject(i);if(x!=null&&!(id.equals(x.optString("id"))&&due.equals(x.optString("date"))))next.put(x);}if(prefs().edit().putString("planned_v8",next.toString()).commit())a.show(MainActivity.PLANNED);else error();}
 void legacyPay(String id){try{JSONArray rows=a.personalData();for(int i=0;i<rows.length();i++){JSONObject x=rows.getJSONObject(i);if(id.equals(x.optString("id"))&&!x.optBoolean("paid"))x.put("billDate",x.optString("date")).put("date",LocalDate.now().toString()).put("paid",true);}if(!a.savePersonal(rows))throw new IllegalStateException();a.show(MainActivity.PLANNED);}catch(Exception e){error();}}
 void error(){Toast.makeText(a,a.tr("invalid"),Toast.LENGTH_LONG).show();}
}
