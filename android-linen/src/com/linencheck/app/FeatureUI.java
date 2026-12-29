package com.linencheck.app;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.location.*;
import android.os.*;
import android.text.InputType;
import android.widget.*;
import org.json.*;
import java.util.*;
import java.time.*;
import java.math.*;
final class FeatureUI {
 final MainActivity a;final int mode;
 static final int TEXT=InputType.TYPE_CLASS_TEXT,NUM=InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL;
 FeatureUI(MainActivity a,int mode){this.a=a;this.mode=mode;}
 String s(String k){return a.tr(k);}
 android.content.SharedPreferences prefs(){return a.getSharedPreferences("region_v3_"+mode,0);}
 EditText input(LinearLayout p,String label,String initial,int type){a.add(p,a.t(s(label),14,MainActivity.MUTED,true),10);EditText e=a.field("",initial,type);e.setContentDescription(s(label));a.add(p,e,2);return e;}
 String v(EditText e){return e.getText().toString().trim();}
 LinearLayout form(){LinearLayout f=a.col();f.setPadding(a.dp(20),a.dp(8),a.dp(20),a.dp(20));return f;}
 ScrollView scroll(LinearLayout f){ScrollView sc=new ScrollView(a);sc.addView(f);return sc;}
 void fail(){Toast.makeText(a,s("invalid"),Toast.LENGTH_LONG).show();}
 void message(String key){Toast.makeText(a,s(key),Toast.LENGTH_LONG).show();}
 void language(){new AlertDialog.Builder(a).setTitle(s("language")).setSingleChoiceItems(LocaleText.NAMES,Math.max(0,Arrays.asList(LocaleText.CODES).indexOf(a.language())),(d,i)->{a.getSharedPreferences("settings_v3",0).edit().putString("language",LocaleText.CODES[i]).apply();d.dismiss();a.show(a.page);}).setNegativeButton(s("cancel"),null).show();}
 void scanStart(){a.scanMode=mode;a.startActivityForResult(new Intent(a,ScanActivity.class),301);}
 void scanMenu(){scanStart();}
 void paste(){LinearLayout f=form();EditText raw=input(f,"paste","",TEXT);raw.setSingleLine(false);raw.setMaxLines(5);new AlertDialog.Builder(a).setTitle(s("paste")).setView(scroll(f)).setNegativeButton(s("cancel"),null).setPositiveButton(s("preview"),(d,n)->receive(v(raw))).show();}
 void receive(String raw){receive(raw,null);}
 void receive(String raw,String format){
  Receipt receipt;try{receipt=Receipt.parse(raw);}catch(Exception unknown){try{String key=Receipt.barcodeKey(raw,format);product(raw.trim(),key);return;}catch(Exception invalid){new AlertDialog.Builder(a).setTitle(s("invalid_qr")).setPositiveButton(s("cancel"),null).show();return;}}
  if(format!=null&&"fiscal".equals(receipt.type)&&mode==MainActivity.PERSONAL&&receipt.amount!=null&&receipt.amount.signum()>0&&!LocalDate.parse(receipt.date).isAfter(LocalDate.now())){autoFiscal(receipt);return;}
  preview(receipt);
 }
 boolean duplicate(JSONArray list,String id){for(int i=0;i<list.length();i++){JSONObject x=list.optJSONObject(i);if(x!=null&&id.equals(x.optString("qrid")))return true;}return false;}
 String[] suggested(Receipt r){if(mode!=MainActivity.PERSONAL)return new String[]{"Прочее",""};return Receipt.suggested(r.recipient,r.purpose);}
 String allowedGroup(CategoryUI cat,String g){return cat.groups().contains(g)?g:cat.groups().contains("Прочее")?"Прочее":cat.groups().get(0);}
 void autoFiscal(Receipt r){try{JSONArray rows=list();if(duplicate(rows,r.identity)){message("duplicate");return;}String id=UUID.randomUUID().toString();String[] selected=suggested(r);String g=selected[0],sub=selected[1];if("ЖКХ".equals(g)){g="Прочее";sub="";}String title=r.recipient.trim();if(title.isEmpty()||title.length()>150)title=s("fiscal");
  JSONObject item=new JSONObject().put("id",id).put("title",title).put("category",g).put("subcategory",sub).put("sum",r.amount.toPlainString()).put("date",r.date).put("paid",true).put("qrid",r.identity).put("qrtype",r.type);rows.put(item);if(!save(rows))throw new IllegalStateException();a.personalMonth=r.date.substring(0,7);a.show(MainActivity.PERSONAL);String label=new CategoryUI(a,mode).label(g);
  new AlertDialog.Builder(a).setTitle(s("fc_scan_saved")).setMessage(s("fc_scan_category")+": "+label+"\n"+a.money(r.amount)+"\n"+s("fc_scan_local")).setNegativeButton(s("fc_edit_category"),(d,n)->editCategory(id)).setPositiveButton(s("fc_done"),null).show();
 }catch(Exception e){fail();}}
 void product(String code,String key){LinearLayout f=form();a.add(f,a.t("fc_barcode_no_price",14,MainActivity.AMBER,false),0);CategoryUI catalog=new CategoryUI(a,mode);String group="Прочее",sub="",label=s("fc_barcode")+" "+code;JSONArray old=list();for(int i=old.length()-1;i>=0;i--){JSONObject x=old.optJSONObject(i);if(x!=null&&key.equals(x.optString("barcode"))){group=x.optString("category");sub=x.optString("subcategory");label=x.optString("title",label);break;}}
  EditText title=input(f,"recipient",label,TEXT),amount=input(f,"amount","",NUM);CategoryUI.Selection cat=catalog.new Selection(f,allowedGroup(catalog,group),sub);java.util.List<MeterDb.Obj> objects=mode==MainActivity.PERSONAL?a.meterUI.db.objects():java.util.Collections.emptyList();Spinner property=new Spinner(a);ArrayList<String> objLabels=new ArrayList<>();objLabels.add(s("m_no_property"));for(MeterDb.Obj o:objects)objLabels.add(o.name+" · "+a.meterUI.address(o));property.setAdapter(new ArrayAdapter<String>(a,android.R.layout.simple_spinner_dropdown_item,objLabels));if(mode==MainActivity.PERSONAL){a.add(f,a.t("m_objects",14,MainActivity.MUTED,true),8);a.add(f,property,4);}
  AlertDialog d=new AlertDialog.Builder(a).setTitle(s("fc_barcode_found")).setView(scroll(f)).setNegativeButton(s("cancel"),null).setPositiveButton(s("fc_save_expense"),null).create();
  d.setOnShowListener(w->d.getButton(-1).setOnClickListener(v->{try{String n=v(title);BigDecimal sum=Finance.amount(v(amount));if(n.isEmpty()||n.length()>150||sum.signum()<=0)throw new IllegalArgumentException();int at=property.getSelectedItemPosition();if(mode==MainActivity.PERSONAL&&"ЖКХ".equals(cat.group())&&at<=0){message("m_qr_property");return;}String dt=LocalDate.now().toString();JSONArray rows=list();JSONObject item=new JSONObject().put("id",UUID.randomUUID().toString()).put("title",n).put("category",cat.group()).put("subcategory",cat.sub()).put("sum",sum.toPlainString()).put("date",dt).put("paid",true).put("barcode",key).put("qrtype","barcode");if(at>0){MeterDb.Obj o=a.meterUI.db.object(objects.get(at-1).id);item.put("objectId",o.id).put("objectAddress",o.address());}rows.put(item);if(!save(rows))throw new IllegalStateException();d.dismiss();if(mode==MainActivity.PERSONAL)a.personalMonth=dt.substring(0,7);a.show(mode);message("saved");}catch(Exception e){fail();}}));d.show();d.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
 }
 void editCategory(String id){JSONArray rows=list();JSONObject found=null;for(int i=0;i<rows.length();i++){JSONObject x=rows.optJSONObject(i);if(x!=null&&id.equals(x.optString("id"))){found=x;break;}}if(found==null)return;LinearLayout f=form();EditText title=input(f,"recipient",found.optString("title"),TEXT);CategoryUI catalog=new CategoryUI(a,mode);CategoryUI.Selection cat=catalog.new Selection(f,allowedGroup(catalog,found.optString("category")),found.optString("subcategory"));java.util.List<MeterDb.Obj> objects=mode==MainActivity.PERSONAL?a.meterUI.db.objects():java.util.Collections.emptyList();Spinner property=new Spinner(a);ArrayList<String> labels=new ArrayList<>();labels.add(s("m_no_property"));int selected=0;for(int i=0;i<objects.size();i++){MeterDb.Obj o=objects.get(i);labels.add(o.name+" · "+a.meterUI.address(o));if(o.id.equals(found.optString("objectId")))selected=i+1;}property.setAdapter(new ArrayAdapter<String>(a,android.R.layout.simple_spinner_dropdown_item,labels));property.setSelection(selected);if(mode==MainActivity.PERSONAL){a.add(f,a.t("m_objects",14,MainActivity.MUTED,true),8);a.add(f,property,4);}
  AlertDialog d=new AlertDialog.Builder(a).setTitle(s("fc_edit_category")).setView(scroll(f)).setNegativeButton(s("cancel"),null).setPositiveButton(s("save"),null).create();
  d.setOnShowListener(w->d.getButton(-1).setOnClickListener(v->{try{String name=v(title);if(name.isEmpty()||name.length()>150)throw new IllegalArgumentException();int at=property.getSelectedItemPosition();if(mode==MainActivity.PERSONAL&&"ЖКХ".equals(cat.group())&&at<=0){message("m_qr_property");return;}JSONArray current=list();boolean changed=false;for(int i=0;i<current.length();i++){JSONObject x=current.getJSONObject(i);if(!id.equals(x.optString("id")))continue;x.put("title",name).put("category",cat.group()).put("subcategory",cat.sub());if(at>0){MeterDb.Obj o=a.meterUI.db.object(objects.get(at-1).id);x.put("objectId",o.id).put("objectAddress",o.address());}else{x.remove("objectId");x.remove("objectAddress");}changed=true;break;}if(!changed||!save(current))throw new IllegalStateException();d.dismiss();a.show(mode);message("saved");}catch(Exception e){fail();}}));d.show();d.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
 }
 JSONArray list(){if(mode==MainActivity.PERSONAL)return a.personalData();try{return new JSONArray(a.getSharedPreferences("qr_v3_"+mode,0).getString("items","[]"));}catch(Exception e){return new JSONArray();}}
 boolean save(JSONArray list){return mode==MainActivity.PERSONAL?a.savePersonal(list):a.getSharedPreferences("qr_v3_"+mode,0).edit().putString("items",list.toString()).commit();}
 void preview(Receipt r){JSONArray list=list();for(int i=0;i<list.length();i++){JSONObject x=list.optJSONObject(i);if(x!=null&&r.identity.equals(x.optString("qrid"))){message("duplicate");return;}}
  LinearLayout f=form();a.add(f,a.t(s(r.type),20,MainActivity.INK,true),0);a.add(f,a.t(s("unverified"),14,MainActivity.AMBER,false),6);
  EditText title=input(f,"recipient",r.recipient.isEmpty()?s(r.type):r.recipient,TEXT),purpose=input(f,"purpose",r.purpose,TEXT),amount=input(f,"amount",r.amount==null?"":r.amount.toPlainString(),NUM),date=input(f,"date",r.date.isEmpty()?LocalDate.now().toString():r.date,TEXT);
  if(!r.period.isEmpty())a.add(f,a.t(s("period")+": "+r.period,14,MainActivity.MUTED,false),5);
  CategoryUI catalog=new CategoryUI(a,mode);String[] guess=suggested(r);CategoryUI.Selection category=catalog.new Selection(f,allowedGroup(catalog,guess[0]),guess[1]);java.util.List<MeterDb.Obj> objects=mode==MainActivity.PERSONAL?a.meterUI.db.objects():java.util.Collections.emptyList();Spinner property=new Spinner(a);java.util.ArrayList<String> objectLabels=new java.util.ArrayList<>();objectLabels.add(s("m_no_property"));for(MeterDb.Obj obj:objects)objectLabels.add(obj.name+" · "+a.meterUI.address(obj));property.setAdapter(new ArrayAdapter<String>(a,android.R.layout.simple_spinner_dropdown_item,objectLabels));if(mode==MainActivity.PERSONAL){a.add(f,a.t(s("m_objects"),14,MainActivity.MUTED,true),8);a.add(f,property,4);a.add(f,a.t(s("m_qr_property"),13,MainActivity.MUTED,false),5);}CheckBox paid=new CheckBox(a);paid.setText(a.tr("Уже оплачено"));paid.setChecked(r.paid);if(!r.paid)a.add(f,paid,8);
  AlertDialog d=new AlertDialog.Builder(a).setTitle(s("preview")).setView(scroll(f)).setNegativeButton(s("cancel"),null).setPositiveButton(s("save"),null).create();
  d.setOnShowListener(w->d.getButton(-1).setOnClickListener(z->{try{
   String n=v(title),dt=Finance.date(v(date));if(n.isEmpty()||n.length()>150||Finance.amount(v(amount)).signum()<=0||(paid.isChecked()&&LocalDate.parse(dt).isAfter(LocalDate.now())))throw new IllegalArgumentException();
   JSONArray current=list();for(int i=0;i<current.length();i++)if(r.identity.equals(current.optJSONObject(i).optString("qrid"))){message("duplicate");return;}
   JSONObject item=new JSONObject().put("id",UUID.randomUUID().toString()).put("title",n).put("purpose",v(purpose)).put("category",category.group()).put("subcategory",category.sub()).put("sum",Finance.amount(v(amount)).toPlainString()).put("date",dt).put("paid",paid.isChecked()).put("qrid",r.identity).put("qrtype",r.type);
   if(!r.period.isEmpty())item.put("period",r.period);if(mode==MainActivity.PERSONAL){int ix=property.getSelectedItemPosition();if("ЖКХ".equals(item.getString("category"))&&ix<=0){message("m_qr_property");return;}if(ix>0){MeterDb.Obj o=a.meterUI.db.object(objects.get(ix-1).id);item.put("objectId",o.id).put("objectAddress",o.address());}}
   current.put(item);if(!save(current))throw new IllegalStateException();if(mode==MainActivity.PERSONAL)a.personalMonth=dt.substring(0,7);d.dismiss();a.show(mode);message("saved");
  }catch(Exception e){fail();}}));d.show();d.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
 }
 void inbox(LinearLayout parent){JSONArray rows=list();if(rows.length()==0)return;LinearLayout c=a.card(parent,MainActivity.WHITE);a.add(c,a.t(s("ui_transactions"),20,MainActivity.INK,true),0);for(int i=rows.length()-1;i>=0&&i>=rows.length()-30;i--){JSONObject x=rows.optJSONObject(i);if(x==null)continue;String id=x.optString("id");a.add(c,a.t(x.optString("title")+"  ·  "+x.optString("date"),16,MainActivity.INK,true),10);CategoryUI catalog=new CategoryUI(a,mode);a.line(c,catalog.decorated(CategoryData.existing(x.optString("category")))+(x.optString("subcategory").isEmpty()?"":" / "+catalog.label(CategoryData.existing(x.optString("category")),x.optString("subcategory"))),x.optString("sum")+" ₽",MainActivity.GREEN);
   a.add(c,a.button(a.tr("Удалить запись"),()->new AlertDialog.Builder(a).setTitle(a.tr("Удалить запись")).setNegativeButton(s("cancel"),null).setPositiveButton(a.tr("Удалить"),(d,n)->{JSONArray before=list(),after=new JSONArray();for(int j=0;j<before.length();j++){JSONObject q=before.optJSONObject(j);if(q!=null&&!id.equals(q.optString("id")))after.put(q);}if(save(after))a.show(mode);else fail();}).show(),false),4);
  }}
 String regionLabel(){return CountryPicker.label(prefs().getString("country",""),a.language())+" "+prefs().getString("region","")+" "+prefs().getString("city","");}
 void region(){LinearLayout f=form();a.add(f,a.t(s(mode==MainActivity.PERSONAL?"profile_note":"tax_warning"),14,MainActivity.MUTED,false),0);
  EditText country=CountryPicker.field(a,f,prefs().getString("country","")),region=CountryPicker.locality(a,f,"region",prefs().getString("region",""),country,null),city=CountryPicker.locality(a,f,"city",prefs().getString("city",""),country,region),property=CountryPicker.next(a,f,"property",prefs().getString("property",""),city);
  // Only personal property is suggested by device location; business registration is always explicit.
  if(mode==MainActivity.PERSONAL)a.add(f,a.button(s("locate"),()->location(country,region,city),false),12);
  AlertDialog d=new AlertDialog.Builder(a).setTitle(s(mode==MainActivity.PERSONAL?"profile":"tax_region")).setView(scroll(f)).setNegativeButton(s("cancel"),null).setPositiveButton(s("save"),null).create();
  d.setOnShowListener(w->d.getButton(-1).setOnClickListener(z->{String cc=CountryPicker.code(country);if(!Arrays.asList(Locale.getISOCountries()).contains(cc)||v(region).isEmpty()||v(city).isEmpty()){fail();return;}boolean ok=prefs().edit().putString("country",cc).putString("region",v(region)).putString("city",v(city)).putString("property",v(property)).commit();if(!ok){fail();return;}d.dismiss();a.show(a.page);message("saved");}));d.show();d.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
 }
 void location(EditText country,EditText region,EditText city){
  if(a.checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION)!=PackageManager.PERMISSION_GRANTED){a.locationContinuation=()->location(country,region,city);a.requestPermissions(new String[]{android.Manifest.permission.ACCESS_COARSE_LOCATION},302);return;}
  try{LocationManager lm=(LocationManager)a.getSystemService(Context.LOCATION_SERVICE);String provider=LocationManager.NETWORK_PROVIDER;
   if(!lm.isProviderEnabled(provider)){message("loc_fail");return;}
   Location last=lm.getLastKnownLocation(provider);
   if(last!=null&&System.currentTimeMillis()-last.getTime()<600000){geocode(last,country,region,city);return;}
   final Handler handler=new Handler(Looper.getMainLooper());
   final LocationListener listener=new LocationListener(){public void onLocationChanged(Location l){lm.removeUpdates(this);handler.removeCallbacksAndMessages(null);geocode(l,country,region,city);}public void onStatusChanged(String p,int s,Bundle b){}public void onProviderEnabled(String p){}public void onProviderDisabled(String p){}};
   lm.requestSingleUpdate(provider,listener,Looper.getMainLooper());handler.postDelayed(()->{try{lm.removeUpdates(listener);}catch(Exception ignored){}message("loc_fail");},15000);
  }catch(Exception e){message("loc_fail");}
 }
 void geocode(Location l,EditText country,EditText region,EditText city){new Thread(()->{try{
  if(!Geocoder.isPresent())throw new IllegalStateException();List<Address> results=new Geocoder(a,Locale.forLanguageTag(a.language())).getFromLocation(l.getLatitude(),l.getLongitude(),1);if(results==null||results.isEmpty())throw new IllegalStateException();Address x=results.get(0);String c=x.getCountryCode(),r=x.getAdminArea(),m=x.getLocality()!=null?x.getLocality():x.getSubAdminArea();if(c==null||r==null||m==null)throw new IllegalStateException();
  a.runOnUiThread(()->{if(!country.isAttachedToWindow())return;CountryPicker.set(a,country,c);region.setText(r);city.setText(m);message("loc_confirm");});
 }catch(Exception e){a.runOnUiThread(()->message("loc_fail"));}}).start();}
 void tariff(){if(prefs().getString("city","").isEmpty()){region();return;}
  LinearLayout f=form();a.add(f,a.t(regionLabel(),18,MainActivity.INK,true),0);a.add(f,a.t(prefs().getString("property",""),14,MainActivity.MUTED,false),5);a.add(f,a.t(s("tariff_note"),14,MainActivity.MUTED,false),8);
  EditText provider=input(f,"provider","",TEXT),service=input(f,"service","",TEXT),unit=input(f,"unit","",TEXT),source=input(f,"source","",TEXT),from=input(f,"from","",TEXT),to=input(f,"to","",TEXT),month=input(f,"period",YearMonth.now().toString(),TEXT),qty=input(f,"qty","",NUM),rate=input(f,"rate","",NUM),billed=input(f,"billed","",NUM);
  TextView result=a.t("",18,MainActivity.INK,true);a.add(f,result,12);
  a.add(f,a.button(s("calculate"),()->{try{if(!prefs().getString("country","").equals("RU"))throw new IllegalArgumentException("Only RU pilot");TariffCheck.Result r=TariffCheck.check(prefs().getString("country",""),prefs().getString("region",""),prefs().getString("city",""),v(provider),v(service),v(unit),v(source),v(from),v(to),v(month),v(qty),v(rate),v(billed));result.setText(s("expected")+": "+a.money(r.expected)+"\n"+s("delta")+": "+a.money(r.delta));}catch(Exception e){result.setText(s("invalid"));}},true),12);
  new AlertDialog.Builder(a).setTitle(s("tariff")).setView(scroll(f)).setNegativeButton(s("back"),null).show();
 }
}
