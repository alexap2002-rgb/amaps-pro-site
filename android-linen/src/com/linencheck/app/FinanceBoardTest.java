package com.linencheck.app;
import java.math.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
public class FinanceBoardTest{
 static int n;static void check(boolean v){if(!v)throw new AssertionError("case "+n);n++;}
 static BigDecimal b(String s){return new BigDecimal(s);}
 public static void main(String[] args)throws Exception{
 check(FlowMath.cash(b("100"),b("20")).compareTo(b("80"))==0);
 check(FlowMath.cash(b("0"),b("20")).compareTo(b("-20"))==0);
 check(FlowMath.remaining(b("100"),b("120")).compareTo(b("-20"))==0);
 check(FlowMath.remaining(b("100"),b("20")).compareTo(b("80"))==0);
 check(FlowMath.difference(b("12"),b("15")).compareTo(b("-3"))==0);
 check(FlowMath.afterBills(b("100"),b("20"),b("30")).compareTo(b("50"))==0);
 check(FlowMath.afterBills(b("100"),b("80"),b("30")).compareTo(b("-10"))==0);
 java.time.LocalDate jan=java.time.LocalDate.parse("2026-01-31"),feb=java.time.LocalDate.parse("2026-02-28"),mar=java.time.LocalDate.parse("2026-03-31");
 check(FlowMath.dueCount("a",jan,feb,"monthly",31,Collections.emptySet())==2);
 check(FlowMath.dueCount("a",jan,mar,"monthly",31,Collections.singleton("a@2026-02-28"))==2);
 check(FlowMath.dueCount("a",jan,feb,"once",31,Collections.emptySet())==1);
 check(FlowMath.dueCount("a",jan,feb,"once",31,Collections.singleton("a@2026-01-31"))==0);
 check(FlowMath.dueCount("a",mar,feb,"once",31,Collections.emptySet())==0);
 check(FlowMath.dueCount("a",jan,feb,"weekly",31,Collections.emptySet())==5);
 check(FlowMath.validLimitKey(FlowMath.limitKey("2026-12","custom:food")));
 check(!FlowMath.validLimitKey("limit:2026-13:food"));
 check(!FlowMath.validLimitKey("limit:2026-12:"));
 for(String key:new String[]{"fc_after_bills","fc_bill_reserve","fc_forecast_note","fc_forecast_shortfall","fc_forecast_error","fc_view_bills","fc_cat_limit","fc_cat_limits","fc_spent_of_limit","fc_change_limit","fc_limits_hint","fc_recent","fc_recent_hint","fc_save_plan","fc_save_expense","fc_erase","fc_decimal"})for(String lang:LocaleText.CODES)check(!LocaleText.tr(lang,key).equals(key)&&!LocaleText.tr(lang,key).isEmpty());
 for(String lang:LocaleText.CODES){String label=LocaleText.tr(lang,"p_note");check(!label.equals("p_note")&&!label.contains("\n")&&label.length()<=7);}
 for(String key:new String[]{"nav_expense","nav_income","nav_scan","nav_meter","nav_ops","nav_payments","nav_analytics","nav_profile","fc_home_note","fc_next_payment","scan_title","fc_edit_category","fc_scan_saved","fc_scan_category","fc_scan_local","fc_done","fc_barcode","fc_barcode_found","fc_barcode_no_price"})for(String lang:LocaleText.CODES)check(!LocaleText.tr(lang,key).equals(key)&&!LocaleText.tr(lang,key).isEmpty());
 check(PlanData.valid(-1)==0);check(PlanData.valid(10)==0);check(PlanData.valid(3)==3);
 for(String key:PlanData.KEYS)for(String lang:LocaleText.CODES)check(!LocaleText.tr(lang,key).equals(key));
 char[] pass="test-password-123".toCharArray();byte[] raw="journal 100 ₽".getBytes(StandardCharsets.UTF_8);byte[] enc=BackupCrypto.encrypt(raw,pass);
 check(Arrays.equals(raw,BackupCrypto.decrypt(enc,pass)));check(!Arrays.equals(enc,BackupCrypto.encrypt(raw,pass)));check(!new String(enc,StandardCharsets.UTF_8).contains("journal"));
 try{BackupCrypto.decrypt(enc,"wrong-pass-123".toCharArray());throw new AssertionError();}catch(java.security.GeneralSecurityException ok){n++;}
 enc[enc.length-1]^=1;try{BackupCrypto.decrypt(enc,pass);throw new AssertionError();}catch(java.security.GeneralSecurityException ok){n++;}
 try{BackupCrypto.encrypt(raw,"short".toCharArray());throw new AssertionError();}catch(java.security.GeneralSecurityException ok){n++;}
 System.out.println("PASS: "+n+" finance dashboard, tariff selection and encrypted backup scenarios");
 }
}
