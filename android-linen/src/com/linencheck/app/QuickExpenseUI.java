package com.linencheck.app;
import android.app.*;
import android.view.*;
import android.widget.*;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import org.json.*;
import java.util.*;
import java.time.*;
import java.math.*;
final class QuickExpenseUI {
 final MainActivity a;final int mode;final boolean planned;String group,sub,amount="",note="",date=LocalDate.now().toString(),period="monthly";
 final CategoryUI cat;
 QuickExpenseUI(MainActivity a,int mode,String g,String s,boolean planned){this.a=a;this.mode=mode;this.planned=planned;cat=new CategoryUI(a,mode);group=cat.groups().contains(g)?g:cat.groups().get(0);sub=cat.subs(group).contains(s)?s:"";}
 String displayDate(){return LocalDate.parse(date).format((a.language().equals("ru")?DateTimeFormatter.ofPattern("dd.MM.yyyy",Locale.forLanguageTag("ru")):DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(Locale.forLanguageTag(a.language()))));}
 void compact(TextView v){v.setMaxLines(1);v.setHorizontallyScrolling(false);v.setEllipsize(TextUtils.TruncateAt.END);v.setPadding(a.dp(8),0,a.dp(8),0);v.setAutoSizeTextTypeUniformWithConfiguration(12,17,1,TypedValue.COMPLEX_UNIT_SP);}
 void open(){
 Dialog d=new Dialog(a,android.R.style.Theme_Material_NoActionBar);LinearLayout outer=a.col();outer.setBackgroundColor(MainActivity.BG);outer.setPadding(a.dp(16),a.dp(8),a.dp(16),a.dp(8));
 LinearLayout header=Visuals.row(a);TextView back=a.button("‹",d::dismiss,false);back.setContentDescription(a.tr("back"));back.setTextSize(28);back.setPadding(0,0,0,0);header.addView(back,new LinearLayout.LayoutParams(a.dp(48),a.dp(48)));TextView h=a.t(planned?"p_new":"ui_add_expense",23,MainActivity.INK,true);h.setPadding(a.dp(10),0,0,0);h.setMaxLines(1);h.setHorizontallyScrolling(false);h.setEllipsize(TextUtils.TruncateAt.END);h.setAutoSizeTextTypeUniformWithConfiguration(14,23,1,TypedValue.COMPLEX_UNIT_SP);h.setGravity(Gravity.CENTER_VERTICAL);header.addView(h,new LinearLayout.LayoutParams(0,a.dp(48),1));a.add(outer,header,0);
 ScrollView scroll=new ScrollView(a);scroll.setFillViewport(false);LinearLayout content=a.col();scroll.addView(content);outer.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
 TextView value=a.t("0 ₽",38,MainActivity.INK,true);value.setGravity(Gravity.CENTER);value.setPadding(0,a.dp(8),0,a.dp(8));a.add(content,value,0);
 TextView[] choices=new TextView[2];Runnable refresh=()->{choices[0].setText(cat.decorated(group)+"  ›");choices[1].setText((sub.isEmpty()?a.tr("ui_subcategory"):cat.label(group,sub))+"  ›");};
 choices[0]=a.button("",()->{List<String> gs=cat.groups();String[] labels=new String[gs.size()];for(int i=0;i<gs.size();i++)labels[i]=cat.decorated(gs.get(i));new AlertDialog.Builder(a).setTitle(a.tr("Категория")).setItems(labels,(x,n)->{group=gs.get(n);sub="";refresh.run();}).show();},false);
 choices[1]=a.button("",()->{List<String> ss=cat.subs(group);ss.add(0,"");String[] labels=new String[ss.size()];for(int i=0;i<ss.size();i++)labels[i]=ss.get(i).isEmpty()?a.tr("ui_unspecified"):cat.label(group,ss.get(i));new AlertDialog.Builder(a).setTitle(a.tr("ui_subcategory")).setItems(labels,(x,n)->{sub=ss.get(n);refresh.run();}).setNeutralButton(a.tr("ui_add_own"),(x,n)->cat.addDialog(group,refresh)).show();},false);
 a.add(content,choices[0],3);a.add(content,choices[1],3);refresh.run();
 TextView[] dateBtn=new TextView[1],noteBtn=new TextView[1];dateBtn[0]=a.button(displayDate(),()->{LocalDate dt=LocalDate.parse(date);DatePickerDialog picker=new DatePickerDialog(a,(v,y,m,day)->{date=LocalDate.of(y,m+1,day).toString();dateBtn[0].setText(displayDate());},dt.getYear(),dt.getMonthValue()-1,dt.getDayOfMonth());if(!planned)picker.getDatePicker().setMaxDate(System.currentTimeMillis());picker.show();},false);
 noteBtn[0]=a.button("p_note",()->{EditText e=a.field("p_note",note,InputType.TYPE_CLASS_TEXT);AlertDialog x=new AlertDialog.Builder(a).setTitle(a.tr("p_note")).setView(e).setNegativeButton(a.tr("cancel"),null).setPositiveButton(a.tr("save"),null).create();x.setOnShowListener(v->x.getButton(-1).setOnClickListener(w->{String n=e.getText().toString().trim();if(n.length()>150){e.setError(a.tr("invalid"));return;}note=n;noteBtn[0].setText(a.tr("p_note")+(note.isEmpty()?"":" ✓"));noteBtn[0].setContentDescription(note.isEmpty()?a.tr("p_note"):a.tr("p_note")+": "+note);x.dismiss();}));x.show();x.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);},false);
 LinearLayout pair=Visuals.row(a);compact(dateBtn[0]);compact(noteBtn[0]);dateBtn[0].setMinHeight(a.dp(48));noteBtn[0].setMinHeight(a.dp(48));LinearLayout.LayoutParams dl=new LinearLayout.LayoutParams(0,a.dp(48),1),nl=new LinearLayout.LayoutParams(0,a.dp(48),1);dl.setMarginEnd(a.dp(4));nl.setMarginStart(a.dp(4));pair.addView(dateBtn[0],dl);pair.addView(noteBtn[0],nl);a.add(content,pair,6);
 if(planned){Spinner sp=new Spinner(a);String[] labels=new String[4];for(int i=0;i<4;i++)labels[i]=a.tr("p_"+PaymentMath.PERIODS[i]);sp.setAdapter(new ArrayAdapter<String>(a,android.R.layout.simple_spinner_dropdown_item,labels));sp.setSelection(2);sp.setMinimumHeight(a.dp(48));a.add(content,sp,4);sp.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onNothingSelected(android.widget.AdapterView<?> x){}public void onItemSelected(android.widget.AdapterView<?> x,View v,int pos,long id){period=PaymentMath.PERIODS[pos];}});}
 String[] keys={"1","2","3","4","5","6","7","8","9",".","0","⌫"};for(int i=0;i<12;i+=3){LinearLayout row=Visuals.row(a);for(int j=i;j<i+3;j++){String k=keys[j];TextView b=a.button(k,()->{amount=PaymentMath.digit(amount,k);value.setText((amount.isEmpty()?"0":amount.replace('.',','))+" ₽");},false);b.setTextSize(23);Visuals.metalButton(a,b,false,12);if(k.equals("⌫"))b.setContentDescription(a.tr("fc_erase"));if(k.equals("."))b.setContentDescription(a.tr("fc_decimal"));b.setPadding(0,a.dp(5),0,a.dp(5));b.setMinHeight(a.dp(48));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(a.dp(2),a.dp(2),a.dp(2),0);row.addView(b,lp);}a.add(content,row,0);}
 TextView err=a.t("",13,MainActivity.AMBER,true);a.add(outer,err,0);a.add(outer,a.button(planned?"fc_save_plan":"fc_save_expense",()->{try{BigDecimal sum=Finance.amount(amount);if(sum.signum()<=0)throw new IllegalArgumentException();String title=note.isEmpty()?(sub.isEmpty()?cat.label(group):cat.label(group,sub)):note;
 JSONObject r=new JSONObject().put("id",UUID.randomUUID().toString()).put("title",title).put("category",group).put("subcategory",sub).put("sum",sum.toPlainString()).put("date",Finance.date(date)).put("paid",!planned);
 if(planned){r.put("period",period).put("anchor",LocalDate.parse(date).getDayOfMonth());if(!new PlannedUI(a).append(r))throw new IllegalStateException();}else{FeatureUI f=a.feature(mode);JSONArray rows=f.list();rows.put(r);if(!f.save(rows))throw new IllegalStateException();if(mode==MainActivity.PERSONAL)a.personalMonth=date.substring(0,7);}
 d.dismiss();a.show(planned?MainActivity.PLANNED:mode);}catch(Exception ex){err.setText(a.tr("invalid"));}},true),4);
 d.setContentView(outer);d.show();d.getWindow().setLayout(-1,-1);d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
 }
}
