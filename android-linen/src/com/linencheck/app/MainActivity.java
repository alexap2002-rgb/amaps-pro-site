package com.linencheck.app;
import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.database.Cursor;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.*;
import java.nio.charset.*;
import java.math.BigDecimal;

public final class MainActivity extends Activity {
 static final int GREEN=0xff145b4a,DARK=0xff172c28,MUTED=0xff526860,BG=0xffeff4f1,WHITE=0xffffffff,ALERT=0xff8a4023;
 final String[] files=new String[3], names=new String[3];
 final String[] labels={"Тарифы","Подтверждённые накладные","Счёт / акт"};
 LinearLayout root, results; TextView status; Button export; final TextView[] fileLabels=new TextView[3]; Audit.Result report; boolean demo; String exportText;
 @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setStatusBarColor(GREEN);getWindow().setNavigationBarColor(GREEN);build();}
 int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
 TextView text(String s,int size,int c,boolean bold){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(c);if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return v;}
 GradientDrawable bg(int c){GradientDrawable b=new GradientDrawable();b.setColor(c);b.setCornerRadius(dp(14));return b;}
 LinearLayout col(){LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.VERTICAL);return v;}
 void add(LinearLayout p,View v,int gap){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(gap);p.addView(v,lp);}
 LinearLayout card(LinearLayout p){LinearLayout c=col();c.setPadding(dp(16),dp(15),dp(16),dp(15));c.setBackground(bg(WHITE));add(p,c,12);return c;}
 Button button(String s,Runnable action,boolean primary){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextColor(primary?WHITE:GREEN);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(primary?GREEN:0xffe1eee7));b.setOnClickListener(v->action.run());return b;}
 void build(){
  ScrollView sc=new ScrollView(this);sc.setFillViewport(true);sc.setBackgroundColor(BG);root=col();root.setPadding(dp(18),dp(22),dp(18),dp(32));sc.addView(root);setContentView(sc);
  add(root,text("LINENCHECK",15,GREEN,true),0);add(root,text("Контроль расходов",30,DARK,true),8);add(root,text("Сверьте счета с тарифами и фактическими объёмами. Документы не отправляются в интернет.",16,MUTED,false),6);
  LinearLayout in=card(root);add(in,text("Документы",21,DARK,true),0);
  for(int i=0;i<3;i++){final int k=i;add(in,text(labels[i],16,DARK,true),14);fileLabels[i]=text("Файл не выбран",14,MUTED,false);add(in,fileLabels[i],2);add(in,button("Выбрать CSV",()->pick(k),false),4);add(in,button("Сохранить шаблон",()->save("linencheck-"+k+".csv","\uFEFF"+Audit.HEAD[k]+"\n"),false),0);}
  add(in,button("Проверить документы",()->runAudit(false),true),14);add(in,button("Демонстрация",()->runAudit(true),false),4);add(in,button("Очистить данные",()->clear(),false),4);
  status=text("Загрузите три CSV или откройте демонстрацию.",15,MUTED,false);add(in,status,8);
  LinearLayout hint=card(root);add(hint,text("Формат данных",17,DARK,true),0);add(hint,text("CSV UTF-8, разделитель ;. Скачайте шаблоны. Период YYYY-MM. Код товара и поставщика должны совпадать, единица кг или шт. Одинаковая валюта и база НДС; все накладные за период должны быть включены. Скидки/доплаты вне тарифа отдельно.",14,MUTED,false),6);
  results=card(root);render();
 }
 void clear(){for(int i=0;i<3;i++){files[i]=null;names[i]=null;fileLabels[i].setText("Файл не выбран");}report=null;demo=false;exportText=null;status.setText("Данные очищены.");render();}
 void pick(int k){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,100+k);}
 String filename(Uri u){try(Cursor c=getContentResolver().query(u,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst())return c.getString(0);}catch(Exception ignored){}return "CSV";}
 String read(Uri u)throws Exception{try(InputStream in=getContentResolver().openInputStream(u);ByteArrayOutputStream o=new ByteArrayOutputStream()){if(in==null)throw new IOException("Файл не открыт");byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(o.size()+n>5000000)throw new IOException("Максимум 5 МБ");o.write(b,0,n);}return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(o.toByteArray())).toString();}}
 void save(String name,String value){exportText=value;Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("text/csv");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_TITLE,name);startActivityForResult(i,200);}
 @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(result!=RESULT_OK||data==null||data.getData()==null){if(request==200)exportText=null;return;}Uri u=data.getData();
  try{if(request>=100&&request<103){int k=request-100;report=null;demo=false;files[k]=null;names[k]=null;fileLabels[k].setText("Файл не выбран");render();String content=read(u);Audit.parse(content,k);files[k]=content;names[k]=filename(u);fileLabels[k].setText(names[k]);status.setText("Файл принят. Запустите сверку.");}
  else if(request==200&&exportText!=null){try(OutputStream out=getContentResolver().openOutputStream(u,"w")){if(out==null)throw new IOException("Запись недоступна");out.write(exportText.getBytes(StandardCharsets.UTF_8));}exportText=null;status.setText("CSV сохранён.");}}
  catch(Exception e){exportText=null;status.setText("Ошибка: "+e.getMessage());}
 }
 void runAudit(boolean useDemo){report=null;demo=useDemo;render();try{report=Audit.check(useDemo?Audit.SAMPLE:files);status.setText(useDemo?"Синтетические данные: не реальная экономия.":"Сверка выполнена.");render();}catch(Exception e){status.setText("Сверка не выполнена: "+e.getMessage());}}
 String money(BigDecimal n){return n==null?"—":n.setScale(2).toPlainString().replace('.',',')+" ₽";}
 void render(){results.removeAllViews();add(results,text("Результат сверки",21,DARK,true),0);if(report==null){add(results,text("Нет отчёта. Начните с демонстрации или загрузите документы.",15,MUTED,false),8);return;}
  if(demo)add(results,text("ДЕМО • Синтетические данные",14,ALERT,true),4);
  add(results,text(money(report.over),32,GREEN,true),14);add(results,text("Положительные отклонения, не подтверждённая переплата",14,MUTED,false),0);
  add(results,text("Начислено: "+money(report.billed)+"\nОжидалось: "+money(report.expected)+"\nОтрицательные отклонения: "+money(report.under),16,DARK,false),12);
  add(results,text("Сопоставлено "+report.comparable+" из "+report.lines.size()+" • требуют внимания "+report.issues+"\nНесопоставимые строки не входят в денежные итоги.",14,MUTED,false),8);
  add(results,button("Сохранить полный отчёт CSV",()->save(demo?"LinenCheck-demo.csv":"LinenCheck-report.csv",Audit.export(report,demo)),true),10);
  int count=0;for(Audit.Line a:report.lines){if(++count>200)break;LinearLayout c=col();c.setPadding(dp(12),dp(12),dp(12),dp(12));c.setBackground(bg(0xffedf4ef));add(results,c,8);add(c,text(a.item,17,DARK,true),0);add(c,text(a.supplier+" • "+a.period,13,MUTED,false),3);add(c,text(a.status,15,a.status.equals("Совпадает")?GREEN:ALERT,true),5);add(c,text("Начислено "+money(a.billed)+" | ожидалось "+money(a.expected)+"\nРазница "+money(a.delta),14,DARK,false),5);add(c,text(a.refs,12,MUTED,false),5);}
  if(report.lines.size()>200)add(results,text("Показано 200 позиций. Все позиции доступны в отчёте.",14,MUTED,false),8);
  add(results,text("Не оплачивает счета и не направляет претензии. Расхождения проверяет ответственный сотрудник.",13,MUTED,false),12);
 }
}
