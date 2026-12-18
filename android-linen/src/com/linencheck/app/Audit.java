package com.linencheck.app;
import java.math.*;
import java.util.*;

public final class Audit {
 static final String[] HEAD={"supplier;period;item;unit;rate","supplier;period;item;unit;row_id;qty","supplier;period;item;unit;row_id;qty;rate;amount"};
 static final String[] SAMPLE={
 HEAD[0]+"\nЛаванда;2026-11;простыни;кг;70\nЛаванда;2026-11;полотенца;кг;80\nЛаванда;2026-11;халаты;шт;100",
 HEAD[1]+"\nЛаванда;2026-11;простыни;кг;Н1-1;100\nЛаванда;2026-11;полотенца;кг;Н1-2;40\nЛаванда;2026-11;халаты;шт;Н2-1;10",
 HEAD[2]+"\nЛаванда;2026-11;простыни;кг;С1-1;105;75;7875\nЛаванда;2026-11;полотенца;кг;С1-2;40;80;3200\nЛаванда;2026-11;халаты;кг;С1-3;10;100;1000"};
 static final BigDecimal ZERO=BigDecimal.ZERO.setScale(2);
 static BigDecimal num(String s,int scale) { s=s.replace(',','.'); if(!s.matches("[0-9]{1,9}(\\.[0-9]{1,"+scale+"})?"))throw new IllegalArgumentException("Некорректное число: "+s);return new BigDecimal(s);}
 static BigDecimal amount(BigDecimal q,BigDecimal r){return q.multiply(r).setScale(2,RoundingMode.HALF_UP);}
 static List<String[]> parse(String raw,int type){
  if(raw==null||raw.length()>5000000)throw new IllegalArgumentException("Нет файла или больше 5 МБ");
  if(raw.startsWith("\uFEFF"))raw=raw.substring(1);
  List<String[]> out=new ArrayList<>();List<String> row=new ArrayList<>();StringBuilder f=new StringBuilder();boolean quote=false,closed=false;
  for(int i=0;i<raw.length();i++){char c=raw.charAt(i);
   if(quote){if(c=='"'&&i+1<raw.length()&&raw.charAt(i+1)=='"'){f.append('"');i++;}else if(c=='"'){quote=false;closed=true;}else f.append(c);continue;}
   if(c=='"'&&f.length()==0&&!closed){quote=true;continue;}
   if(c==';'||c=='\n'||c=='\r'){row.add(f.toString().trim());f.setLength(0);closed=false;if(c!=';'){if(c=='\r'&&i+1<raw.length()&&raw.charAt(i+1)=='\n')i++;add(out,row);row=new ArrayList<>();}continue;}
   if(closed||c=='"')throw new IllegalArgumentException("Ошибка кавычек CSV");f.append(c);
  }
  if(quote)throw new IllegalArgumentException("Незакрытые кавычки CSV");row.add(f.toString().trim());add(out,row);
  if(out.isEmpty()||!String.join(";",out.remove(0)).equals(HEAD[type]))throw new IllegalArgumentException("Неверные заголовки: "+HEAD[type]);
  if(out.size()>20000)throw new IllegalArgumentException("Больше 20 000 строк");
  int cols=HEAD[type].split(";").length;
  for(String[] r:out)if(r.length!=cols)throw new IllegalArgumentException("Неверное количество колонок");
  return out;
 }
 static void add(List<String[]> out,List<String> row){for(String s:row)if(!s.isEmpty()){out.add(row.toArray(new String[0]));return;}}
 static final class Group{
  final String supplier,period,item;final Set<String> units=new LinkedHashSet<>(),errors=new LinkedHashSet<>();
  final List<BigDecimal> rates=new ArrayList<>(),invoiceRates=new ArrayList<>();
  final List<String> deliveries=new ArrayList<>(),invoices=new ArrayList<>();
  BigDecimal delivered=ZERO,billedQty=ZERO,billed=ZERO;
  Group(String[] r){supplier=r[0];period=r[1];item=r[2];}
 }
 public static final class Line {
  public String supplier,period,item,status,refs; public BigDecimal billed,expected,delta;
 }
 public static final class Result {
  public final List<Line> lines=new ArrayList<>();public BigDecimal billed=ZERO,expected=ZERO,over=ZERO,under=ZERO;public int comparable,issues;
 }
 public static Result check(String[] files){
  Map<List<String>,Group> groups=new LinkedHashMap<>();
  Map<List<String>,Group> deliveries=new HashMap<>(),invoices=new HashMap<>();
  for(int type=0;type<3;type++)for(String[] row:parse(files[type],type)){
   if(row[0].isEmpty()||row[2].isEmpty()||!row[1].matches("[0-9]{4}-(0[1-9]|1[0-2])"))throw new IllegalArgumentException("Нужны поставщик, позиция, период YYYY-MM");
   List<String> k=Arrays.asList(row[0],row[1],row[2]);Group g=groups.get(k);if(g==null){g=new Group(row);groups.put(k,g);}
   g.units.add(row[3]);if(!Arrays.asList("кг","шт","л","м","м²","м³","ч","усл","компл").contains(row[3]))g.errors.add("Неизвестная единица");
   try{
    if(type==0){g.rates.add(num(row[4],2));continue;}
    String id=row[4];if(id.isEmpty())throw new IllegalArgumentException("Нет ID строки");
    (type==1?g.deliveries:g.invoices).add(id);
    Map<List<String>,Group> seen=type==1?deliveries:invoices;List<String> dk=Arrays.asList(row[0],row[1],id);
    Group old=seen.put(dk,g);if(old!=null){old.errors.add("Повтор ID "+id);g.errors.add("Повтор ID "+id);}
    BigDecimal q=num(row[5],3);if(row[3].equals("шт")&&q.remainder(BigDecimal.ONE).signum()!=0)throw new IllegalArgumentException("Дробное количество в штуках");
    if(type==1)g.delivered=g.delivered.add(q);
    else {BigDecimal r=num(row[6],2),a=num(row[7],2);g.invoiceRates.add(r);g.billedQty=g.billedQty.add(q);g.billed=g.billed.add(a);if(amount(q,r).compareTo(a)!=0)g.errors.add("Ошибка умножения в счёте "+id);}
   }catch(IllegalArgumentException ex){g.errors.add(ex.getMessage());}
  }
  Result res=new Result();
  for(Group g:groups.values()){
   if(g.deliveries.isEmpty()&&g.invoices.isEmpty()&&g.errors.isEmpty())continue;
   if(g.rates.size()!=1)g.errors.add(g.rates.isEmpty()?"Нет тарифа":"Несколько тарифов");
   if(g.deliveries.isEmpty())g.errors.add("Нет подтверждённой накладной");if(g.invoices.isEmpty())g.errors.add("Нет строки счёта");
   if(g.units.size()!=1)g.errors.add("Единицы различаются");
   Line a=new Line();a.supplier=g.supplier;a.period=g.period;a.item=g.item;a.refs="Накладные: "+String.join(", ",g.deliveries)+"; счёт: "+String.join(", ",g.invoices);
   if(!g.errors.isEmpty()){a.status="Проверить: "+String.join("; ",g.errors);res.issues++;}
   else{
    a.billed=g.billed;a.expected=amount(g.delivered,g.rates.get(0));a.delta=a.billed.subtract(a.expected);res.comparable++;res.billed=res.billed.add(a.billed);res.expected=res.expected.add(a.expected);
    if(a.delta.signum()>0)res.over=res.over.add(a.delta);if(a.delta.signum()<0)res.under=res.under.subtract(a.delta);
    List<String> flags=new ArrayList<>();if(g.delivered.compareTo(g.billedQty)!=0)flags.add("объём");
    for(BigDecimal r:g.invoiceRates)if(r.compareTo(g.rates.get(0))!=0){flags.add("тариф");break;}
    if(a.delta.signum()!=0)flags.add("сумма");a.status=flags.isEmpty()?"Совпадает":"Расхождение: "+String.join(", ",flags);if(!flags.isEmpty())res.issues++;
   }res.lines.add(a);
  }return res;
 }
 static String cell(String s){if(s==null)return "\"\"";if(s.matches("^[=+@\\-\\t\\r].*")&&!s.matches("-?[0-9]+\\.[0-9]{2}"))s="'"+s;return "\""+s.replace("\"","\"\"")+"\"";}
 static String number(BigDecimal n){return n==null?"":n.setScale(2).toPlainString();}
 static String export(Result r,boolean demo){StringBuilder s=new StringBuilder("\uFEFFРежим;Поставщик;Период;Позиция;Начислено RUB;Ожидалось RUB;Разница RUB;Статус;Источники\n");for(Line a:r.lines){String[] row={demo?"ДЕМО":"Пользовательские данные",a.supplier,a.period,a.item,number(a.billed),number(a.expected),number(a.delta),a.status,a.refs};for(int i=0;i<row.length;i++){if(i>0)s.append(';');s.append(cell(row[i]));}s.append('\n');}return s.toString();}
}
