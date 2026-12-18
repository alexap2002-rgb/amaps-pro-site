package com.linencheck.app;

import android.app.*;
import android.os.Bundle;
import android.content.*;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.database.Cursor;
import android.view.*;
import android.widget.*;
import android.text.InputType;
import org.json.*;
import java.io.*;
import java.nio.*;
import java.nio.charset.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;

public final class MainActivity extends Activity {
 static final int NAVY=0xff35415b, INK=0xff252d33, MUTED=0xff626b69, BG=0xfff7f5ef, WHITE=0xffffffff, GREEN=0xff514896, TEAL=0xffeeecf8, BLUE=0xff6047a5, PALE=0xffeee8fa, AMBER=0xff984724;
 static final int HOME=0,PERSONAL=1,SMALL=2,MEDIUM=3,PACKAGES=4,TAX=5,METERS=6,ANALYSIS=7;
 int page=HOME, pickingMode=SMALL, scanMode=PERSONAL; Runnable locationContinuation; MeterUI meterUI; FinanceBoard board; JournalBackup backup; LinearLayout root; String exportText;
 final Business[] spaces={new Business(),new Business()};
 static final class Business {final String[] data=new String[3], names=new String[3]; Audit.Result report;boolean demo;String note="Выберите три CSV или откройте демонстрацию.";}
 final String[] fileTitles={"Договор / тарифы","Накладные","Счёт / акт"};
 final String[] categories={"ЖКХ","Продукты","Транспорт","Связь","Здоровье","Дом и семья","Прочее"};
 String personalMonth=YearMonth.now().toString();
 @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|(android.os.Build.VERSION.SDK_INT>=26?View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR:0));if(b!=null){page=b.getInt("page",HOME);pickingMode=b.getInt("pick",SMALL);scanMode=b.getInt("scanMode",PERSONAL);personalMonth=b.getString("month",personalMonth);}meterUI=new MeterUI(this);board=new FinanceBoard(this);backup=new JournalBackup(this);show(page);}
 @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putInt("page",page);b.putInt("pick",pickingMode);b.putInt("scanMode",scanMode);b.putString("month",personalMonth);}
 String language(){return getSharedPreferences("settings_v3",MODE_PRIVATE).getString("language","ru");}
 String tr(String s){return LocaleText.tr(language(),s);}
 FeatureUI feature(int mode){return new FeatureUI(this,mode);}
 @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(r==MeterUI.PERMISSION&&meterUI!=null){if(g.length>0&&g[0]==android.content.pm.PackageManager.PERMISSION_GRANTED)meterUI.takePhoto();else Toast.makeText(this,tr("m_camera_fail"),Toast.LENGTH_LONG).show();return;}if(r==302){Runnable cb=locationContinuation;locationContinuation=null;if(g.length>0&&g[0]==android.content.pm.PackageManager.PERMISSION_GRANTED&&cb!=null)cb.run();else Toast.makeText(this,tr("loc_fail"),Toast.LENGTH_LONG).show();}}
 @Override public void onBackPressed(){if(page==HOME)super.onBackPressed();else if(page==METERS){if(!meterUI.back())show(PERSONAL);}else show(page==TAX?MEDIUM:page==SMALL||page==MEDIUM?PACKAGES:HOME);}
 int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
 TextView t(String s,int size,int c,boolean bold){TextView v=new TextView(this);v.setText(tr(s));v.setTextSize(size);v.setTextColor(c);v.setIncludeFontPadding(true);v.setLineSpacing(dp(2),1.0f);v.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",Typeface.NORMAL));return v;}
 GradientDrawable bg(int color,int radius){GradientDrawable b=new GradientDrawable();b.setColor(color);b.setCornerRadius(dp(radius));return b;}
 LinearLayout col(){LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.VERTICAL);return v;}
 void add(LinearLayout p,View v,int gap){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(gap);p.addView(v,lp);}
 LinearLayout card(LinearLayout p,int color){LinearLayout c=col();c.setPadding(dp(17),dp(17),dp(17),dp(17));c.setBackground(Visuals.surface(this,color,color==WHITE?0xffe6e5df:0,22));add(p,c,12);return c;}
 TextView button(String title,Runnable action,boolean primary){TextView b=t(title,17,primary?WHITE:GREEN,true);b.setGravity(Gravity.CENTER);b.setPadding(dp(12),dp(13),dp(12),dp(13));b.setMinHeight(dp(54));Visuals.ripple(this,b,primary?Visuals.gradient(this,0xff514896,0xff7264b2,16):Visuals.surface(this,TEAL,0,16));b.setAccessibilityDelegate(new View.AccessibilityDelegate(){@Override public void onInitializeAccessibilityNodeInfo(View host,android.view.accessibility.AccessibilityNodeInfo info){super.onInitializeAccessibilityNodeInfo(host,info);info.setClassName("android.widget.Button");}});b.setOnClickListener(v->action.run());return b;}
 void line(LinearLayout p,String label,String val,int color){LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setOrientation(LinearLayout.HORIZONTAL);TextView l=t(label,14,MUTED,false),r=t(val,16,color,true);l.setPadding(0,0,dp(8),0);row.addView(l,new LinearLayout.LayoutParams(0,-2,1));r.setGravity(Gravity.END);row.addView(r,new LinearLayout.LayoutParams(-2,-2));add(p,row,10);}
 void show(int target){page=target;ScrollView sc=new ScrollView(this);sc.setFillViewport(true);sc.setBackgroundColor(BG);root=col();root.setPadding(dp(18),dp(14),dp(18),dp(30));sc.addView(root);setContentView(sc);dashboardHeader();
  if(target!=HOME){TextView back=button(target==TAX?"‹ Средний бизнес":target==METERS?"back":target==SMALL||target==MEDIUM?"fc_compare":"fc_back_home",()->{if(target==METERS){if(!meterUI.back())show(PERSONAL);}else show(target==TAX?MEDIUM:target==SMALL||target==MEDIUM?PACKAGES:HOME);},false);back.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);back.setTextSize(15);back.setMinHeight(dp(48));back.setPadding(dp(12),dp(8),dp(12),dp(8));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2);root.addView(back,p);}
  switch(target){case PERSONAL:personal();break;case SMALL:case MEDIUM:business(target);break;case TAX:tax();break;case PACKAGES:packages();break;case METERS:meterUI.show();break;case ANALYSIS:board.analysis();break;default:home();}
 }
 void heading(String title,String summary){add(root,t(title,30,INK,true),14);add(root,t(summary,15,MUTED,false),5);}
 static final class Spend {BigDecimal paid=BigDecimal.ZERO,unpaid=BigDecimal.ZERO;final LinkedHashMap<String,BigDecimal> group=new LinkedHashMap<>();int count=0;BigDecimal total(){return paid.add(unpaid);}}
 Spend spend(JSONArray data,String month){Spend z=new Spend();for(int i=0;i<data.length();i++){JSONObject x=data.optJSONObject(i);if(x==null||!x.optString("date").startsWith(month+"-"))continue;try{BigDecimal price=Finance.amount(x.getString("sum"));if(x.optBoolean("paid"))z.paid=z.paid.add(price);else z.unpaid=z.unpaid.add(price);String k=CategoryData.existing(x.optString("category"));z.group.put(k,z.group.getOrDefault(k,BigDecimal.ZERO).add(price));z.count++;}catch(Exception ignored){}}return z;}
 int selectedPlan(){return PlanData.valid(getSharedPreferences("profile_local_v4",0).getInt("plan",0));}
 void choosePlan(int index){if(getSharedPreferences("profile_local_v4",0).edit().putInt("plan",PlanData.valid(index)).commit())show(PACKAGES);else Toast.makeText(this,tr("invalid"),Toast.LENGTH_SHORT).show();}
 void dashboardHeader(){LinearLayout r=Visuals.row(this);LinearLayout wallet=Visuals.iconBadge(this,"wallet",0xff514896,0xffeeecf8,27);wallet.setMinimumHeight(dp(48));wallet.setContentDescription(tr("ui_menu"));Visuals.ripple(this,wallet,bg(0xffeeecf8,15));wallet.setOnClickListener(v->walletMenu(wallet));r.addView(wallet,new LinearLayout.LayoutParams(dp(54),dp(48)));
 TextView title=t("ФинКонтроль",23,INK,true);title.setGravity(Gravity.CENTER);r.addView(title,new LinearLayout.LayoutParams(0,-2,1));LinearLayout profile=Visuals.iconBadge(this,"profile",0xff514896,0xffeeecf8,24);profile.setContentDescription(tr("m_profile"));Visuals.ripple(this,profile,bg(0xffeeecf8,15));profile.setOnClickListener(v->meterUI.profile());r.addView(profile,new LinearLayout.LayoutParams(dp(48),dp(48)));add(root,r,0);}
 void walletMenu(View anchor){PopupMenu menu=new PopupMenu(this,anchor,Gravity.START);
 String[] keys={"m_profile","fc_back_home","Личное","m_meters","scan","fc_analysis","fc_compare","language","fc_export_backup","ui_help"};
 String[] icons={"👤","🏠","💳","🏡","📷","📊","⭐","🌐","🔒","❔"};
 for(int i=0;i<keys.length;i++)menu.getMenu().add(0,i,0,icons[i]+"  "+tr(keys[i]));
 menu.setOnMenuItemClickListener(item->{switch(item.getItemId()){
 case 0:meterUI.profile();break;case 1:show(HOME);break;case 2:show(PERSONAL);break;case 3:meterUI.reset();show(METERS);break;case 4:feature(PERSONAL).scanMenu();break;case 5:show(ANALYSIS);break;case 6:show(PACKAGES);break;case 7:feature(PERSONAL).language();break;case 8:backup.menu();break;
 default:new AlertDialog.Builder(this).setTitle(tr("ui_help")).setMessage(tr("ui_menu_help")).setPositiveButton(tr("cancel"),null).show();
 }return true;});menu.show();}
 void spendHero(LinearLayout parent,Spend z,String month,boolean home){
  LinearLayout hero=Visuals.hero(this,parent,0xff4b4288,0xff6960a8);LinearLayout top=Visuals.row(this);TextView title=t("ui_month_spend",15,0xfff6f2ff,true);top.addView(title,new LinearLayout.LayoutParams(0,-2,1));LinearLayout icon=Visuals.iconBadge(this,"wallet",WHITE,0xff8175b7,27);top.addView(icon,new LinearLayout.LayoutParams(dp(48),dp(48)));add(hero,top,0);
  add(hero,t(month,13,0xffe5defa,false),2);add(hero,t(money(z.total()),35,WHITE,true),9);
  Visuals.indicator(this,hero,z.paid,z.unpaid,0xffb6ded0,0xfff3bd83);
  LinearLayout metrics=Visuals.row(this);metrics.setGravity(Gravity.TOP);Visuals.metric(this,metrics,"ui_paid",money(z.paid),0xff155c4a,0xffd9eee5);Visuals.metric(this,metrics,"ui_due",money(z.unpaid),0xff874c2a,0xffffead3);add(hero,metrics,12);
  if(z.count==0)add(hero,t("ui_empty_month",14,0xfff6f2ff,false),12);
 }
 void home(){String month=YearMonth.now().toString();add(root,t("ui_welcome",27,INK,true),18);board.hero(root,month);
 Visuals.actionPair(this,root,"ui_add_expense","plus",this::personalDialog,"scan","scan",()->feature(PERSONAL).scanMenu());
 Visuals.actionPair(this,root,"m_meters","meter",()->{meterUI.reset();show(METERS);},"fc_analysis","chart",()->{personalMonth=month;show(ANALYSIS);});
 board.budgetCard(root,month);board.trend(root,month,false);board.insights(root,month);Visuals.section(this,root,"Личное","ui_personal_desc","home",GREEN,TEAL,()->show(PERSONAL));
 LinearLayout account=card(root,WHITE);add(account,t("m_profile",20,INK,true),0);String em=getSharedPreferences("profile_local_v4",0).getString("email","");add(account,t(em.isEmpty()?"fc_not_registered":em,15,MUTED,false),5);line(account,"fc_plan",tr(PlanData.KEYS[selectedPlan()]),GREEN);add(account,t("fc_trial",13,MUTED,false),5);add(account,button("fc_compare",()->show(PACKAGES),false),8);
 add(root,t("ui_pilot",13,MUTED,false),12);}
 void segment(String title,String sub,String detail,int target,int color,int pale){Visuals.section(this,root,title,sub,"chart",color,pale,()->show(target));}
 String money(BigDecimal n){return n==null?"—":n.setScale(2).toPlainString().replace('.',',')+" ₽";}
 JSONArray personalData(){try{return new JSONArray(getSharedPreferences("personal_v2",MODE_PRIVATE).getString("expenses","[]"));}catch(Exception e){return new JSONArray();}}
 boolean savePersonal(JSONArray a){return getSharedPreferences("personal_v2",MODE_PRIVATE).edit().putString("expenses",a.toString()).commit();}
 void personal(){heading("Личные расходы","ui_personal_desc");JSONArray a=personalData();Spend z=spend(a,personalMonth);
  spendHero(root,z,personalMonth,false);
  Visuals.actionPair(this,root,"ui_add_expense","plus",this::personalDialog,"scan","scan",()->feature(PERSONAL).scanMenu());
  Visuals.actionPair(this,root,"m_meters","meter",()->{meterUI.reset();show(METERS);},"ui_month_pick","chart",this::monthDialog);
  add(root,button("fc_analysis",()->show(ANALYSIS),false),8);new CategoryUI(this,PERSONAL).render(root);
  if(z.total().signum()>0){LinearLayout c=card(root,WHITE);add(c,t("ui_categories",22,INK,true),0);
    List<String> keys=new ArrayList<>();for(String k:z.group.keySet())if(z.group.get(k).signum()>0)keys.add(k);
    BigDecimal[] vals=new BigDecimal[keys.size()];int[] colors=new int[keys.size()];CategoryUI cat=new CategoryUI(this,PERSONAL);
    for(int k=0;k<keys.size();k++){vals[k]=z.group.get(keys.get(k));colors[k]=Visuals.CATEGORY[k%Visuals.CATEGORY.length];}
    Visuals.donut(this,c,vals,colors,money(z.total()),"ui_total");
    for(int k=0;k<keys.size();k++){int pct=vals[k].multiply(BigDecimal.valueOf(100)).divide(z.total(),0,java.math.RoundingMode.HALF_UP).intValue();Visuals.legend(this,c,cat.decorated(keys.get(k)),money(vals[k])+" · "+pct+"%",colors[k]);}}
  YearMonth chosen=YearMonth.parse(personalMonth);BigDecimal[] months=new BigDecimal[6];String[] ticks=new String[6];boolean has=false;for(int i=0;i<6;i++){YearMonth m=chosen.minusMonths(5-i);months[i]=spend(a,m.toString()).total();ticks[i]=String.format(java.util.Locale.ROOT,"%02d/%02d",m.getMonthValue(),m.getYear()%100);has|=months[i].signum()>0;}
  if(has){LinearLayout trend=card(root,WHITE);add(trend,t("ui_trend",22,INK,true),0);Visuals.bars(this,trend,months,ticks,new int[]{0xffa5cec0,0xffa5cec0,0xffa5cec0,0xffa5cec0,0xffa5cec0,GREEN});for(int i=0;i<6;i++)Visuals.legend(this,trend,ticks[i],money(months[i]),i==5?GREEN:0xffa5cec0);}
  add(root,button("m_profile",()->meterUI.profile(),false),10);
  add(root,t("Операции",21,INK,true),20);int found=0;for(int i=a.length()-1;i>=0;i--){JSONObject x=a.optJSONObject(i);if(x==null||!x.optString("date").startsWith(personalMonth+"-"))continue;found++;final String id=x.optString("id");LinearLayout c=card(root,WHITE);add(c,t(new CategoryUI(this,PERSONAL).decorated(CategoryData.existing(x.optString("category")))+(x.optString("subcategory").isEmpty()?"":" / "+new CategoryUI(this,PERSONAL).label(CategoryData.existing(x.optString("category")),x.optString("subcategory")))+"  •  "+x.optString("title"),16,INK,true),0);line(c,x.optString("date"),money(Finance.amount(x.optString("sum"))),INK);if(!x.optString("objectAddress").isEmpty())add(c,t(x.optString("objectAddress"),13,MUTED,false),5);boolean isPaid=x.optBoolean("paid");add(c,t(isPaid?"Оплачено (ручная отметка)":"Ожидает оплаты",14,isPaid?GREEN:AMBER,true),7);add(c,button(isPaid?"Отменить отметку":"Отметить оплачено",()->changePersonal(id,false),false),6);TextView del=t("Удалить запись",13,MUTED,false);del.setPadding(0,dp(10),0,dp(6));del.setOnClickListener(v->new AlertDialog.Builder(this).setTitle(tr("Удалить расход?")).setMessage(tr("Запись исчезнет из личного журнала. Банковская операция не изменится.")).setNegativeButton(tr("Отмена"),null).setPositiveButton(tr("Удалить"),(dialog,n)->changePersonal(id,true)).show());add(c,del,0);}
  if(found==0){LinearLayout c=card(root,WHITE);add(c,t("Нет записей за этот месяц",16,MUTED,false),0);}
  add(root,t("Это личный журнал, не платёжный сервис. Хранение локальное, без облака.",13,MUTED,false),16);
 }
 EditText field(String hint,String initial,int type){EditText e=new EditText(this);e.setSingleLine(true);e.setTextColor(INK);e.setTextSize(16);e.setHintTextColor(0xff777f79);e.setHint(tr(hint));e.setText(initial);e.setInputType(type);e.setBackground(Visuals.surface(this,0xfffafaf7,0xffd9dfd9,14));e.setMinHeight(dp(52));e.setPadding(dp(13),dp(11),dp(13),dp(11));return e;}
 void monthDialog(){EditText m=field("ГГГГ-ММ",personalMonth,InputType.TYPE_CLASS_TEXT);AlertDialog dialog=new AlertDialog.Builder(this).setTitle(tr("Месяц")).setView(m).setNegativeButton(tr("Отмена"),null).setPositiveButton(tr("Показать"),null).create();dialog.setOnShowListener(v->dialog.getButton(-1).setOnClickListener(b->{try{personalMonth=YearMonth.parse(m.getText()).toString();dialog.dismiss();show(page==ANALYSIS?ANALYSIS:PERSONAL);}catch(Exception x){m.setError("ГГГГ-ММ");}}));dialog.show();}
 void personalDialog(){expenseDialog(PERSONAL,"Прочее","");}
 void expenseDialog(int mode,String group,String sub){LinearLayout f=col();f.setPadding(dp(20),dp(8),dp(20),dp(8));CategoryUI cat=new CategoryUI(this,mode);CategoryUI.Selection selected=cat.new Selection(f,group,sub);
 EditText title=field("Название, например Электроэнергия",sub.isEmpty()?"":cat.label(group,sub),InputType.TYPE_CLASS_TEXT),sum=field("Сумма, ₽","",InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL),date=field("ГГГГ-ММ-ДД",LocalDate.now().toString(),InputType.TYPE_CLASS_TEXT);
 add(f,title,8);add(f,sum,8);add(f,date,8);CheckBox paid=new CheckBox(this);paid.setText(tr("Уже оплачено"));add(f,paid,6);TextView err=t("",14,AMBER,true);add(f,err,6);
 ScrollView scroll=new ScrollView(this);scroll.addView(f);AlertDialog d=new AlertDialog.Builder(this).setTitle(tr("Новая запись")).setView(scroll).setNegativeButton(tr("Отмена"),null).setPositiveButton(tr("Сохранить"),null).create();
 d.setOnShowListener(v->d.getButton(-1).setOnClickListener(b->{try{String n=title.getText().toString().trim();if(n.isEmpty()||n.length()>150)throw new IllegalArgumentException();String dt=Finance.date(date.getText().toString());BigDecimal price=Finance.amount(sum.getText().toString());
 JSONObject record=new JSONObject().put("id",UUID.randomUUID().toString()).put("title",n).put("category",selected.group()).put("subcategory",selected.sub()).put("sum",price.toPlainString()).put("date",dt).put("paid",paid.isChecked());
 FeatureUI ff=feature(mode);JSONArray items=ff.list();items.put(record);if(!ff.save(items))throw new IOException();if(mode==PERSONAL)personalMonth=dt.substring(0,7);d.dismiss();show(mode);}catch(Exception e){err.setText(tr("invalid"));}}));d.show();}
 void changePersonal(String id,boolean delete){try{JSONArray a=personalData(),b=new JSONArray();for(int i=0;i<a.length();i++){JSONObject x=a.getJSONObject(i);if(id.equals(x.optString("id"))){if(delete)continue;x.put("paid",!x.optBoolean("paid"));}b.put(x);}if(!savePersonal(b))throw new IOException("Не удалось сохранить");show(PERSONAL);}catch(Exception e){Toast.makeText(this,"Ошибка сохранения",Toast.LENGTH_LONG).show();}}
 Business state(int p){return spaces[p-SMALL];}
 void business(int mode){Business b=state(mode);heading(mode==SMALL?"Малый бизнес":"Средний бизнес","ui_business_desc");
  Visuals.actionPair(this,root,"scan","scan",()->feature(mode).scanMenu(),"tax_region","profile",()->feature(mode).region());add(root,t(feature(mode).regionLabel(),14,MUTED,false),4);feature(mode).inbox(root);new CategoryUI(this,mode).render(root);add(root,button("ui_add_expense",()->expenseDialog(mode,"Прочее",""),true),8);
  if(mode==MEDIUM){LinearLayout taxCard=card(root,PALE);add(taxCard,t("НДС и налоги",21,INK,true),0);add(taxCard,t("Расчёт суммы по заданной ставке. Не декларация.",14,MUTED,false),6);add(taxCard,button("Открыть калькуляторы",()->show(TAX),true),10);}
  LinearLayout docs=card(root,WHITE);add(docs,t("Сверка документов",22,INK,true),0);int loaded=0;for(String v:b.data)if(v!=null)loaded++;add(docs,t(tr("ui_files_loaded")+" "+loaded+" / 3",15,MUTED,true),6);Visuals.indicator(this,docs,BigDecimal.valueOf(loaded),BigDecimal.valueOf(3-loaded),GREEN,0xffe6e8e2);for(int i=0;i<3;i++){final int k=i;add(docs,t(fileTitles[i],16,INK,true),14);add(docs,t(b.names[i]==null?"Не загружен":b.names[i],14,MUTED,false),3);add(docs,button("Выбрать CSV",()->pick(mode,k),false),5);TextView template=t("Скачать шаблон",14,GREEN,true);template.setPadding(0,dp(10),0,dp(5));template.setOnClickListener(v->save("fincontrol-template-"+k+".csv","\uFEFF"+Audit.HEAD[k]+"\n"));add(docs,template,0);}
  add(docs,button("Проверить документы",()->audit(mode,false),true),15);add(docs,button("Демонстрация",()->audit(mode,true),false),6);add(docs,button("Очистить только этот раздел",()->{spaces[mode-SMALL]=new Business();show(mode);},false),6);add(docs,t(b.note,14,AMBER,false),9);
  if(b.report!=null)report(mode,b);LinearLayout hint=card(root,WHITE);add(hint,t("Требования к CSV",17,INK,true),0);add(hint,t("UTF-8; разделитель ;. Одинаковые коды, период YYYY-MM, единицы кг, шт, л, м, м², м³, ч, усл или компл, валюта и база НДС. Скидки и доплаты вне тарифа отдельно. Сверка пока только по структурированным данным.",14,MUTED,false),8);
 }
 void audit(int mode,boolean demo){Business b=state(mode);b.report=null;b.demo=demo;try{b.report=Audit.check(demo?Audit.SAMPLE:b.data);b.note=demo?"Демо: синтетические данные, не реальная экономия.":"Сверка выполнена.";}catch(Exception e){b.note="Не выполнено: "+e.getMessage();}show(mode);}
 void report(int mode,Business b){Audit.Result r=b.report;LinearLayout c=Visuals.hero(this,root,0xff584397,0xff7555a8);add(c,t(b.demo?"ui_demo_diff":"ui_positive_diff",15,0xfff6f0ff,true),0);add(c,t(money(r.over),35,WHITE,true),9);add(c,t("ui_not_proven",14,0xfff6f0ff,false),4);
  LinearLayout stats=Visuals.row(this);stats.setGravity(Gravity.TOP);Visuals.metric(this,stats,"ui_compared",Integer.toString(r.comparable),0xff4c367e,0xfff0eafa);Visuals.metric(this,stats,"ui_review",Integer.toString(r.issues),0xff874524,0xffffe8d8);add(c,stats,14);
  LinearLayout compare=card(root,WHITE);add(compare,t("ui_comparison",22,INK,true),0);BigDecimal max=r.billed.max(r.expected);Visuals.horizontal(this,compare,"Начислено",money(r.billed),r.billed,max,0xff9b83ce);Visuals.horizontal(this,compare,"Ожидалось",money(r.expected),r.expected,max,0xff68aa95);add(compare,t(tr("ui_negative")+": "+money(r.under),14,MUTED,false),12);
  if(!r.lines.isEmpty()){LinearLayout review=card(root,WHITE);add(review,t("ui_check_results",22,INK,true),0);BigDecimal good=BigDecimal.valueOf(Math.max(0,r.lines.size()-r.issues)),issues=BigDecimal.valueOf(r.issues);Visuals.donut(this,review,new BigDecimal[]{good,issues},new int[]{0xff68aa95,0xffe09a69},Integer.toString(r.lines.size()),"ui_rows");Visuals.legend(this,review,"ui_no_issues",good.toPlainString(),0xff68aa95);Visuals.legend(this,review,"ui_review",issues.toPlainString(),0xffe09a69);}
  add(root,button("Сохранить отчёт CSV",()->save("fincontrol-"+(mode==SMALL?"small":"medium")+(b.demo?"-demo":"-report")+".csv",Audit.export(r,b.demo)),true),10);
  int n=0;for(Audit.Line a:r.lines){if(++n>200)break;LinearLayout x=card(root,WHITE);add(x,t(a.item,17,INK,true),0);add(x,t(a.supplier+" • "+a.period,13,MUTED,false),3);add(x,t(a.status,15,a.status.equals("Совпадает")?GREEN:AMBER,true),7);line(x,"Начислено",money(a.billed),INK);line(x,"Ожидалось",money(a.expected),INK);line(x,"Разница",money(a.delta),AMBER);add(x,t(a.refs,12,MUTED,false),10);}if(r.lines.size()>200)add(root,t("Показано 200 позиций, все позиции в CSV.",13,MUTED,false),6);
 }
 void tax(){heading("НДС и налоги","Арифметический сценарий по введённым данным. Ставку и налоговую базу определяет пользователь или бухгалтер.");
  add(root,button("tax_region",()->feature(MEDIUM).region(),false),8);add(root,t(feature(MEDIUM).regionLabel(),14,MUTED,false),4);add(root,t("tax_warning",14,AMBER,false),6);
  LinearLayout v=card(root,WHITE);add(v,t("НДС",22,INK,true),0);Spinner method=new Spinner(this);method.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{tr("Начислить НДС сверху"),tr("Выделить НДС из суммы")}));add(v,method,10);EditText sum=field("Сумма, ₽","",InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL),rate=field("Применимая ставка, %","",InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);add(v,sum,8);add(v,rate,8);TextView result=t("Введите сумму и ставку.",16,INK,true);add(v,button("Рассчитать НДС",()->{try{BigDecimal[] a=Finance.vat(Finance.amount(sum.getText().toString()),Finance.rate(rate.getText().toString()),method.getSelectedItemPosition()==1);result.setText("Без НДС: "+money(a[0])+"\nНДС: "+money(a[1])+"\nС НДС: "+money(a[2]));}catch(Exception e){result.setText("Ошибка: "+e.getMessage());}},true),12);add(v,result,12);
  LinearLayout n=card(root,WHITE);add(n,t("Оценка налоговой нагрузки",22,INK,true),0);EditText base=field("Налоговая база, ₽","",InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL),nr=field("Применимая ставка, %","",InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);add(n,base,8);add(n,nr,8);TextView out=t("Введите базу и ставку.",16,INK,true);add(n,button("Оценить нагрузку",()->{try{out.setText("Расчётная сумма: "+money(Finance.mul(Finance.amount(base.getText().toString()),Finance.rate(nr.getText().toString()))));}catch(Exception e){out.setText("Ошибка: "+e.getMessage());}},true),12);add(n,out,10);
  add(root,t("Не рассчитывает итоговые обязательства, вычеты, льготы, авансы и декларации. Проверяйте применимость ставки и базы. Отправки в ФНС нет.",14,AMBER,false),16);
 }
 void packages(){heading("fc_compare","fc_plan_info");int selected=selectedPlan();
 for(int i=0;i<PlanData.KEYS.length;i++){final int ix=i;LinearLayout c=card(root,selected==i?PALE:WHITE);add(c,t(PlanData.KEYS[i],23,INK,true),0);if(selected==i)add(c,t("fc_selected",14,GREEN,true),4);add(c,t(PlanData.PRICES[i]+(i==0?"":" / "+tr("fc_month")),30,GREEN,true),7);add(c,t(PlanData.DESC[i],15,INK,false),8);add(c,t("fc_trial",13,MUTED,false),6);if(selected!=i)add(c,button("fc_choose",()->choosePlan(ix),true),8);add(c,button("fc_open",()->{if(ix==0)show(PERSONAL);else if(ix==1){meterUI.reset();show(METERS);}else show(ix==2?SMALL:MEDIUM);},false),7);}
 }
 void pick(int mode,int k){pickingMode=mode;Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,100+k);}
 String filename(Uri u){try(Cursor c=getContentResolver().query(u,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst())return c.getString(0);}catch(Exception ignored){}return "CSV";}
 String read(Uri u)throws Exception{try(InputStream in=getContentResolver().openInputStream(u);ByteArrayOutputStream o=new ByteArrayOutputStream()){if(in==null)throw new IOException("Файл не открыт");byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(o.size()+n>5000000)throw new IOException("Максимум 5 МБ");o.write(b,0,n);}return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(o.toByteArray())).toString();}}
 void save(String name,String value){exportText=value;Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("text/csv");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_TITLE,name);startActivityForResult(i,200);}
 @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==JournalBackup.EXPORT||request==JournalBackup.IMPORT){if(result==RESULT_OK&&data!=null&&data.getData()!=null)backup.result(request,data.getData());return;}if(request==MeterUI.CAMERA||request==MeterUI.GALLERY){if(meterUI!=null)meterUI.photoResult(request,result,data);return;}if(request==301){if(result==RESULT_OK&&data!=null)feature(scanMode).receive(data.getStringExtra("qr"));return;}if(result!=RESULT_OK||data==null||data.getData()==null){if(request==200)exportText=null;return;}Uri u=data.getData();
  try{if(request>=100&&request<103){int k=request-100;Business b=state(pickingMode);b.report=null;b.demo=false;b.data[k]=null;b.names[k]=null;String csv=read(u);Audit.parse(csv,k);b.data[k]=csv;b.names[k]=filename(u);b.note="Файл принят. Запустите сверку.";show(pickingMode);}
   else if(request==200&&exportText!=null){try(OutputStream out=getContentResolver().openOutputStream(u,"w")){if(out==null)throw new IOException("Запись недоступна");out.write(exportText.getBytes(StandardCharsets.UTF_8));}exportText=null;Toast.makeText(this,"CSV сохранён",Toast.LENGTH_SHORT).show();}}
  catch(Exception e){exportText=null;if(request>=100&&request<103){state(pickingMode).note="Ошибка: "+e.getMessage();show(pickingMode);}else Toast.makeText(this,"Ошибка: "+e.getMessage(),Toast.LENGTH_LONG).show();}
 }
}
