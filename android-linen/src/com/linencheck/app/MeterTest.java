package com.linencheck.app;
import java.time.*;
final class MeterTest {
 static int n=0;static void ok(boolean v){n++;if(!v)throw new AssertionError("Meter case "+n);}
 static void bad(Runnable r){n++;try{r.run();}catch(RuntimeException e){return;}throw new AssertionError("Accepted invalid case "+n);}
 public static void main(String[] args){
 LocalDate today=LocalDate.of(2026,12,18);String last="2026-12-01",date="2026-12-18";
 ok(MeterLogic.address("ru","Region","City","Street","12","4").equals("RU, Region, City, Street, 12, 4"));
 bad(()->MeterLogic.address("RU","Region","City","","12",""));bad(()->MeterLogic.address("RU","Region","City","Street","",""));bad(()->MeterLogic.country("XX"));bad(()->MeterLogic.email("x@"));
 ok(MeterLogic.email("x@example.org").equals("x@example.org"));ok(!MeterLogic.identity("A","cold","01").equals(MeterLogic.identity("B","cold","01")));ok(!MeterLogic.identity("A","cold","01").equals(MeterLogic.identity("A","hot","01")));
 ok(MeterLogic.read(null,null,"123,456",date,today).usage==null);
 MeterLogic.Result r=MeterLogic.read("100.01",last,"106.27",date,today);ok(r.usage.toPlainString().equals("6.26"));
 ok(MeterLogic.read("100",last,"100",date,today).usage.signum()==0);
 bad(()->MeterLogic.read("100",last,"99",date,today));bad(()->MeterLogic.read("100",last,"101",last,today));bad(()->MeterLogic.read("100",last,"101","2026-11-30",today));bad(()->MeterLogic.read("100",last,"101","2026-12-19",today));bad(()->MeterLogic.read(null,null,"-1",date,today));bad(()->MeterLogic.read(null,null,"1.0001",date,today));bad(()->MeterLogic.read(null,null,"1","2026-02-30",today));
 ok(MeterLogic.estimate("A","A","cold","cold","Provider","Decision","7.12345",last,date,last,r).toPlainString().equals("44.59"));
 bad(()->MeterLogic.estimate("A","B","cold","cold","Provider","Decision","7",last,date,last,r));
 bad(()->MeterLogic.estimate("A","A","cold","hot","Provider","Decision","7",last,date,last,r));
 bad(()->MeterLogic.estimate("A","A","cold","cold","Provider","","7",last,date,last,r));
 bad(()->MeterLogic.estimate("A","A","cold","cold","Provider","Decision","7","2026-12-02",date,last,r));
 bad(()->MeterLogic.estimate("A","A","cold","cold","Provider","Decision","7",last,"2026-12-17",last,r));
 bad(()->MeterLogic.estimate("A","A","cold","cold","Provider","Decision","7",last,date,date,r));
 bad(()->MeterLogic.estimate("A","A","cold","cold","Provider","Decision","7",last,date,last,MeterLogic.read(null,null,"10",date,today)));
 ok(MeterLogic.unit("electric").equals("kWh")&&MeterLogic.unit("gas").equals("m³"));
 System.out.println("PASS: "+n+" meter, address, date, and tariff scenarios");
 }
}
