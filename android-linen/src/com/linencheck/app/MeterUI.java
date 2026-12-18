package com.linencheck.app;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.provider.MediaStore;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.io.*;
import java.time.*;
import java.math.*;

final class MeterUI {
 static final int PURPLE=Visuals.TEAL, WHITE=0xffffffff, INK=MainActivity.INK, MUTED=MainActivity.MUTED;
 static final int[] COLORS={0xff83500b,0xff245e91,0xff9b435b,0xff984724}, PALES={0xfffaebc8,0xffe0eef8,0xfff9e3ea,0xffffe7d8}, DARK={0xff88541e,0xff285f83,0xff913d57,0xff905024}, LIGHT={0xffa1642c,0xff397a9b,0xffa74d64,0xffa06331};
 static final int CAMERA=411, GALLERY=412, PERMISSION=413;
 final MainActivity a;final MeterDb db;String objectId="",meterId="";Bitmap pendingPhoto;ImageView photoPreview;TextView photoStatus;
 MeterUI(MainActivity a){this.a=a;db=new MeterDb(a);try{db.cleanupPhotos(new File(a.getFilesDir(),"meter_photos"));}catch(Exception ignored){}objectId=a.getSharedPreferences("meter_ui",0).getString("object","");}
 String tr(String s){return a.tr(s);}
 String val(EditText e){return e.getText().toString().trim();}
 void add(LinearLayout p,View v,int gap){a.add(p,v,gap);}
 TextView tx(String s,int size,int color,boolean bold){return a.t(s,size,color,bold);}
 TextView action(String label,Runnable task,int color){TextView v=a.button(label,task,true);Visuals.ripple(a,v,a.bg(color,18));return v;}
 void fail(String msg){Toast.makeText(a,tr(msg),Toast.LENGTH_LONG).show();}
 void reset(){meterId="";pendingPhoto=null;photoPreview=null;photoStatus=null;}
 boolean back(){if(!meterId.isEmpty()){reset();a.show(MainActivity.METERS);return true;}return false;}
 EditText input(LinearLayout p,String label,String initial,int type){add(p,tx(label,14,MUTED,true),10);EditText v=a.field("",initial,type);v.setContentDescription(tr(label));v.setMinHeight(a.dp(52));add(p,v,0);return v;}
 static final int TEXT=InputType.TYPE_CLASS_TEXT,NUM=InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL;
 LinearLayout form(){LinearLayout f=a.col();f.setPadding(a.dp(20),a.dp(8),a.dp(20),a.dp(20));return f;}
 ScrollView scroll(LinearLayout p){ScrollView sc=new ScrollView(a);sc.addView(p);return sc;}
 void dialog(String title,LinearLayout f, Runnable submit){AlertDialog d=new AlertDialog.Builder(a).setTitle(tr(title)).setView(scroll(f)).setNegativeButton(tr("cancel"),null).setPositiveButton(tr("save"),null).create();d.setOnShowListener(x->d.getButton(-1).setOnClickListener(v->{try{submit.run();d.dismiss();a.show(MainActivity.METERS);}catch(Exception e){fail("m_invalid");}}));d.show();}
 void profile(){android.content.SharedPreferences p=a.getSharedPreferences("profile_local_v4",0);LinearLayout f=form();add(f,tx("fc_account",20,INK,true),0);add(f,tx(p.getString("email","").isEmpty()?"fc_not_registered":"fc_unverified",14,MUTED,false),4);add(f,tx("fc_profile_info",13,MUTED,false),5);
 EditText email=input(f,"m_email",p.getString("email",""),InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS),country=CountryPicker.field(a,f,p.getString("country","")),region=CountryPicker.locality(a,f,"region",p.getString("region",""),country),city=CountryPicker.locality(a,f,"city",p.getString("city",""),country);
 add(f,tx("fc_plan",16,INK,true),12);Spinner plan=new Spinner(a);String[] plans=new String[PlanData.KEYS.length];for(int i=0;i<plans.length;i++)plans[i]=tr(PlanData.KEYS[i])+" · "+PlanData.PRICES[i];plan.setAdapter(new ArrayAdapter<String>(a,android.R.layout.simple_spinner_dropdown_item,plans));plan.setSelection(a.selectedPlan());add(f,plan,4);add(f,tx("fc_trial",13,MUTED,false),4);email.setHint("name@example.com");region.setHint(tr("region"));city.setHint(tr("city"));
 AlertDialog d=new AlertDialog.Builder(a).setTitle(tr("m_profile")).setView(scroll(f)).setNegativeButton(tr("cancel"),null).setPositiveButton(tr("save"),null).create();
 d.setOnShowListener(x->d.getButton(-1).setOnClickListener(v->{String e,c,r,m;try{e=MeterLogic.email(val(email));}catch(Exception err){email.setError(tr("ui_email_error"));return;}
 try{c=MeterLogic.country(CountryPicker.code(country));}catch(Exception err){country.setError(tr("ui_country_choose"));return;}
 try{r=MeterLogic.required(val(region));m=MeterLogic.required(val(city));}catch(Exception err){if(val(region).isEmpty())region.setError(tr("ui_region_error"));else city.setError(tr("ui_region_error"));return;}
 if(!p.edit().putString("email",e).putString("country",c).putString("region",r).putString("city",m).putInt("plan",PlanData.valid(plan.getSelectedItemPosition())).commit()){fail("m_invalid");return;}d.dismiss();a.show(a.page);fail("saved");}));d.show();
 }
 void profileFromHome(){profile();}
 void createObject(){LinearLayout f=form();add(f,tx("m_address_rule",14,MUTED,false),0);EditText name=input(f,"m_object_name","",TEXT),country=CountryPicker.field(a,f,""),region=CountryPicker.locality(a,f,"region","",country),city=CountryPicker.locality(a,f,"city","",country),street=input(f,"m_street","",TEXT),house=input(f,"m_house","",TEXT),unit=input(f,"m_unit","",TEXT);
 dialog("m_add_object",f,()->{objectId=db.addObject(val(name),CountryPicker.code(country),val(region),val(city),val(street),val(house),val(unit));a.getSharedPreferences("meter_ui",0).edit().putString("object",objectId).apply();reset();});
 }
 MeterDb.Obj current(){try{return db.object(objectId);}catch(Exception e){List<MeterDb.Obj> list=db.objects();if(list.isEmpty())return null;objectId=list.get(0).id;return list.get(0);}}
 void selectObject(){List<MeterDb.Obj> list=db.objects();ArrayList<String> labels=new ArrayList<>();for(MeterDb.Obj o:list)labels.add(o.name+"\n"+o.address());labels.add(tr("m_add_object"));new AlertDialog.Builder(a).setTitle(tr("m_objects")).setItems(labels.toArray(new String[0]),(d,n)->{if(n==list.size()){createObject();return;}reset();objectId=list.get(n).id;a.getSharedPreferences("meter_ui",0).edit().putString("object",objectId).apply();a.show(MainActivity.METERS);}).setNegativeButton(tr("cancel"),null).show();}
 void show(){MeterDb.Obj o=current();if(o==null){a.heading("m_meters","m_address_rule");add(a.root,action("m_add_object",this::createObject,PURPLE),16);add(a.root,a.button("m_profile",this::profile,false),10);return;}if(!meterId.isEmpty()){try{MeterDb.Meter m=db.meter(meterId);if(m.object.equals(o.id)){detail(o,m);return;}}catch(Exception ignored){}reset();}
 LinearLayout hero=Visuals.hero(a,a.root,0xff4b4288,0xff6960a8);add(hero,tx("m_meters",28,WHITE,true),0);add(hero,tx(o.name,22,WHITE,true),14);add(hero,tx(o.address(),15,0xfff6f2ff,false),3);add(hero,action("m_change_object",this::selectObject,0xff6253a4),12);
 add(a.root,tx("m_choose_meter",22,INK,true),20);
 for(int j=0;j<4;j+=2){LinearLayout row=new LinearLayout(a);row.setOrientation(LinearLayout.HORIZONTAL);for(int i=j;i<j+2;i++){final int k=i;LinearLayout tile=a.col();tile.setPadding(a.dp(12),a.dp(12),a.dp(12),a.dp(12));Visuals.ripple(a,tile,a.bg(PALES[k],20));tile.setOnClickListener(v->chooseMeter(o,MeterLogic.TYPES[k]));TextView label=tx("m_"+MeterLogic.TYPES[k],17,COLORS[k],true);add(tile,label,0);ImageView img=illustration(MeterLogic.TYPES[k],112);fixedImage(tile,img,112,8);int count=db.meters(o.id,MeterLogic.TYPES[k]).size();add(tile,tx(count==0?"m_add_meter":tr("ui_meter_count")+": "+count,13,COLORS[k],true),8);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.leftMargin=k%2==1?a.dp(5):0;lp.rightMargin=k%2==0?a.dp(5):0;row.addView(tile,lp);}add(a.root,row,10);}
 add(a.root,tx("m_illustration",12,MUTED,false),8);add(a.root,action("m_bill",()->bill(o),PURPLE),14);add(a.root,a.button("m_add_object",this::createObject,false),8);add(a.root,a.button("m_profile",this::profile,false),8);
 }
 int index(String type){return Arrays.asList(MeterLogic.TYPES).indexOf(type);}
 ImageView illustration(String type,int h){ImageView v=new ImageView(a);int id=a.getResources().getIdentifier("meter_"+type,"drawable",a.getPackageName());if(id!=0)v.setImageResource(id);v.setScaleType(ImageView.ScaleType.CENTER_CROP);v.setAdjustViewBounds(false);v.setContentDescription(tr("m_illustration"));v.setBackground(a.bg(0xffe4e9f2,12));v.setClipToOutline(true);v.setLayoutParams(new LinearLayout.LayoutParams(-1,a.dp(h)));return v;}
 // MainActivity.add uses wrap-content; a bounded inner container gives images a stable visual height.
 void fixedImage(LinearLayout p,ImageView im,int h,int gap){LinearLayout wrap=a.col();wrap.setMinimumHeight(a.dp(h));wrap.addView(im,new LinearLayout.LayoutParams(-1,a.dp(h)));add(p,wrap,gap);}
 void chooseMeter(MeterDb.Obj o,String type){List<MeterDb.Meter> list=db.meters(o.id,type);ArrayList<String> labels=new ArrayList<>();for(MeterDb.Meter m:list)labels.add(m.serial+(m.channel.isEmpty()?"":" · "+m.channel));labels.add(tr("m_add_meter"));new AlertDialog.Builder(a).setTitle(tr("m_"+type)).setItems(labels.toArray(new String[0]),(d,n)->{if(n==list.size()){createMeter(o,type);return;}reset();meterId=list.get(n).id;a.show(MainActivity.METERS);}).setNegativeButton(tr("cancel"),null).show();}
 void createMeter(MeterDb.Obj o,String type){LinearLayout f=form();add(f,tx(o.address(),14,MUTED,true),0);add(f,tx("m_replacement",14,MUTED,false),6);EditText sn=input(f,"m_serial","",TEXT),ch=input(f,"m_channel","",TEXT);dialog("m_add_meter",f,()->{db.addMeter(o.id,type,val(sn),val(ch));List<MeterDb.Meter> list=db.meters(o.id,type);for(MeterDb.Meter m:list)if(m.serial.equalsIgnoreCase(val(sn))&&m.channel.equalsIgnoreCase(val(ch)))meterId=m.id;});}
 String display(String value){return value.isEmpty()?"—":value.replace('.',',');}
 void detail(MeterDb.Obj o,MeterDb.Meter m){int k=index(m.type);MeterDb.Reading last=db.last(m.id);String units=m.type.equals("electric")?tr("m_kwh"):"m³";
 LinearLayout hero=Visuals.hero(a,a.root,DARK[k],LIGHT[k]);add(hero,tx("m_"+m.type,27,WHITE,true),0);add(hero,tx(o.name+" · "+o.address(),14,0xfffff8ee,false),8);add(hero,tx(tr("m_serial")+": "+m.serial+(m.channel.isEmpty()?"":" · "+m.channel),16,WHITE,true),6);MeterMotionView motion=new MeterMotionView(a,m.type,illustration(m.type,185));LinearLayout.LayoutParams mp=new LinearLayout.LayoutParams(-1,a.dp(185));mp.topMargin=a.dp(12);hero.addView(motion,mp);add(hero,tx("m_illustration",12,0xfffff8ee,false),5);
 LinearLayout c=a.card(a.root,WHITE);add(c,tx("m_previous",14,MUTED,true),0);add(c,tx(last==null?"—":display(last.value)+" "+units,25,INK,true),4);if(last!=null)add(c,tx(last.date,14,MUTED,false),3);
 EditText value=input(c,"m_current","",NUM);value.setTextSize(32);value.setTypeface(Typeface.MONOSPACE,Typeface.BOLD);EditText date=input(c,"date",LocalDate.now().toString(),TEXT);
 LinearLayout usage=a.card(a.root,PALES[k]);add(usage,tx("m_usage",15,COLORS[k],true),0);TextView amount=tx(last==null?"m_baseline":"—",25,INK,true);add(usage,amount,5);
 TextWatcher watcher=new TextWatcher(){public void beforeTextChanged(CharSequence s,int start,int count,int after){}public void onTextChanged(CharSequence s,int start,int before,int count){try{MeterLogic.Result r=MeterLogic.read(last==null?null:last.value,last==null?null:last.date,val(value),val(date),LocalDate.now());amount.setText(r.usage==null?tr("m_baseline"):display(r.usage.toPlainString())+" "+units);}catch(Exception e){amount.setText(val(value).isEmpty()?"—":tr("m_read_error"));}}public void afterTextChanged(Editable e){}};
 value.addTextChangedListener(watcher);date.addTextChangedListener(watcher);
 LinearLayout photo=a.card(a.root,WHITE);add(photo,tx("m_photo",20,INK,true),0);photoStatus=tx("m_photo_note",14,MUTED,false);add(photo,photoStatus,6);photoPreview=new ImageView(a);photoPreview.setScaleType(ImageView.ScaleType.CENTER_INSIDE);if(pendingPhoto!=null){photoPreview.setImageBitmap(pendingPhoto);fixedImage(photo,photoPreview,140,8);}else{fixedImage(photo,photoPreview,1,0);}add(photo,a.button("m_take_photo",this::takePhoto,false),8);add(photo,a.button("m_choose_photo",this::choosePhoto,false),6);add(photo,a.button("m_remove_photo",()->{pendingPhoto=null;photoPreview.setImageDrawable(null);photoStatus.setText(tr("m_photo_note"));},false),6);
 LinearLayout tariff=a.card(a.root,WHITE);add(tariff,tx("m_tariff_manual",19,INK,true),0);add(tariff,tx("m_estimate_rule",14,MUTED,false),6);CheckBox enable=new CheckBox(a);enable.setText(tr("m_add_rate"));add(tariff,enable,8);LinearLayout fields=a.col();add(tariff,fields,0);
 EditText rate=input(fields,"rate","",NUM),provider=input(fields,"provider","",TEXT),source=input(fields,"source","",TEXT),from=input(fields,"m_valid_from","",TEXT),to=input(fields,"m_valid_to","",TEXT);fields.setVisibility(View.GONE);enable.setOnCheckedChangeListener((w,b)->fields.setVisibility(b?View.VISIBLE:View.GONE));if(last==null||!o.country.equals("RU"))enable.setEnabled(false);
 add(a.root,action("m_save_reading",()->{String fileName="";boolean committed=false;try{if(pendingPhoto!=null){File folder=new File(a.getFilesDir(),"meter_photos");if(!folder.exists()&&!folder.mkdirs())throw new IOException();fileName=UUID.randomUUID()+".jpg";try(FileOutputStream out=new FileOutputStream(new File(folder,fileName))){if(!pendingPhoto.compress(Bitmap.CompressFormat.JPEG,88,out))throw new IOException();}}
 db.save(m,val(value),val(date),enable.isChecked()?MeterLogic.required(val(rate)):"",val(provider),val(source),val(from),val(to),fileName);committed=true;reset();meterId=m.id;a.show(MainActivity.METERS);fail("m_saved");
 }catch(Exception e){if(!committed&&!fileName.isEmpty())new File(new File(a.getFilesDir(),"meter_photos"),fileName).delete();fail("m_read_error");}},PURPLE),16);
 add(a.root,tx("m_history",22,INK,true),20);List<MeterDb.Reading> rows=db.history(m.id);if(rows.isEmpty())add(a.root,tx("m_no_readings",15,MUTED,false),6);else usageChart(rows,k,units);
 for(MeterDb.Reading r:rows){LinearLayout item=a.card(a.root,WHITE);add(item,tx(r.date,14,MUTED,true),0);add(item,tx(display(r.value)+" "+units,22,INK,true),4);if(!r.usage.isEmpty())add(item,tx(tr("m_usage")+": "+display(r.usage)+" "+units,16,COLORS[k],true),5);if(!r.cost.isEmpty()){add(item,tx(tr("m_estimated")+": "+display(r.cost)+" ₽",17,INK,true),6);add(item,tx(r.provider+" · "+r.source+" · "+r.from+" — "+r.to+" · "+r.rate+" ₽",13,MUTED,false),4);}
 if(!r.photo.isEmpty())add(item,a.button("m_view_photo",()->viewPhoto(r.photo),false),8);}
 }
 void usageChart(List<MeterDb.Reading> rows,int k,String units){
 List<MeterDb.Reading> shown=new ArrayList<>();
 for(MeterDb.Reading r:rows){if(!r.usage.isEmpty()){shown.add(r);if(shown.size()==6)break;}}
 if(shown.isEmpty())return;Collections.reverse(shown);LinearLayout card=a.card(a.root,WHITE);add(card,tx("ui_usage_trend",21,INK,true),0);
 BigDecimal[] values=new BigDecimal[shown.size()];String[] labels=new String[shown.size()];int[] colors=new int[shown.size()];
 for(int i=0;i<shown.size();i++){MeterDb.Reading r=shown.get(i);values[i]=new BigDecimal(r.usage);labels[i]=r.date.substring(5);colors[i]=i==shown.size()-1?COLORS[k]:LIGHT[k];}
 Visuals.bars(a,card,values,labels,colors);
 for(int i=0;i<shown.size();i++)Visuals.legend(a,card,shown.get(i).date,display(shown.get(i).usage)+" "+units,colors[i]);
 }
 void viewPhoto(String name){if(!name.matches("[0-9a-f-]{36}\\.jpg"))return;Bitmap bmp=BitmapFactory.decodeFile(new File(new File(a.getFilesDir(),"meter_photos"),name).getAbsolutePath());if(bmp==null){fail("m_invalid");return;}ImageView iv=new ImageView(a);iv.setImageBitmap(bmp);iv.setAdjustViewBounds(true);new AlertDialog.Builder(a).setTitle(tr("m_photo")).setView(iv).setPositiveButton(tr("cancel"),null).show();}
 void takePhoto(){if(a.checkSelfPermission(android.Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED){a.requestPermissions(new String[]{android.Manifest.permission.CAMERA},PERMISSION);return;}try{a.startActivityForResult(new Intent(MediaStore.ACTION_IMAGE_CAPTURE),CAMERA);}catch(Exception e){fail("m_camera_fail");}}
 void choosePhoto(){try{a.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE),GALLERY);}catch(Exception e){fail("m_camera_fail");}}
 void photoResult(int request,int result,Intent data){if(result!=Activity.RESULT_OK||data==null||meterId.isEmpty())return;try{Bitmap b=null;if(request==CAMERA&&data.getExtras()!=null){Object thumb=data.getExtras().get("data");if(thumb instanceof Bitmap)b=(Bitmap)thumb;}else if(request==GALLERY&&data.getData()!=null){BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;try(InputStream in=a.getContentResolver().openInputStream(data.getData())){BitmapFactory.decodeStream(in,null,opts);}if(opts.outWidth<=0||opts.outHeight<=0)throw new IOException();int sample=1;while(Math.max(opts.outWidth,opts.outHeight)/sample>1600)sample*=2;opts.inJustDecodeBounds=false;opts.inSampleSize=sample;try(InputStream in=a.getContentResolver().openInputStream(data.getData())){b=BitmapFactory.decodeStream(in,null,opts);}}if(b==null)throw new IOException();pendingPhoto=b;if(photoPreview!=null){photoPreview.setImageBitmap(b);photoPreview.getLayoutParams().height=a.dp(140);photoPreview.requestLayout();photoStatus.setText(tr("m_photo_ready"));}}catch(Exception e){fail("m_camera_fail");}}
 void bill(MeterDb.Obj o){LinearLayout f=form();add(f,tx(o.address(),16,INK,true),0);add(f,tx("m_estimate_rule",14,MUTED,false),6);EditText provider=input(f,"provider","",TEXT),service=input(f,"service","",TEXT),unit=input(f,"unit","",TEXT),source=input(f,"source","",TEXT),from=input(f,"from","",TEXT),to=input(f,"to","",TEXT),month=input(f,"period",YearMonth.now().toString(),TEXT),qty=input(f,"qty","",NUM),rate=input(f,"rate","",NUM),billed=input(f,"billed","",NUM);TextView result=tx("",18,INK,true);add(f,result,12);add(f,action("calculate",()->{try{if(!o.country.equals("RU"))throw new IllegalArgumentException();o.address();TariffCheck.Result r=TariffCheck.check(o.country,o.region,o.city,val(provider),val(service),val(unit),val(source),val(from),val(to),val(month),val(qty),val(rate),val(billed));result.setText(tr("expected")+": "+a.money(r.expected)+"\n"+tr("delta")+": "+a.money(r.delta));}catch(Exception e){result.setText(tr("invalid"));}},PURPLE),14);new AlertDialog.Builder(a).setTitle(tr("m_bill")).setView(scroll(f)).setNegativeButton(tr("back"),null).show();}
}
