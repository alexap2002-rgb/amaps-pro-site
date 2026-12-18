package com.linencheck.app;
import java.time.*;
final class PaymentTest {
 static int n=0;static void eq(Object a,Object b){if(!java.util.Objects.equals(a,b))throw new AssertionError(a+" != "+b);n++;}
 public static void main(String[] args){LocalDate d=LocalDate.of(2026,1,31);eq(PaymentMath.next(d,"monthly",31),LocalDate.of(2026,2,28));eq(PaymentMath.next(LocalDate.of(2026,2,28),"monthly",31),LocalDate.of(2026,3,31));eq(PaymentMath.next(LocalDate.of(2024,2,29),"yearly",29),LocalDate.of(2025,2,28));eq(PaymentMath.next(d,"weekly",31),d.plusDays(7));eq(PaymentMath.next(d,"once",31),null);eq(PaymentMath.key("id","2026-01-31"),"id@2026-01-31");eq(PaymentMath.digit("","."),"0.");eq(PaymentMath.digit("0","5"),"5");eq(PaymentMath.digit("12.34","5"),"12.34");eq(PaymentMath.digit("12.34","⌫"),"12.3");eq(PaymentMath.digit("123456789012","3"),"123456789012");eq(PaymentMath.digit("4.5","."),"4.5");System.out.println("PASS "+n+" payment and keypad checks");}
}
