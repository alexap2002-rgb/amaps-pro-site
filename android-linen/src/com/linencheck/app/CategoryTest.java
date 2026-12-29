package com.linencheck.app;
import java.util.*;
public class CategoryTest {
 static int count;static void check(boolean ok){if(!ok)throw new AssertionError("Category scenario "+count);count++;}
 public static void main(String[] args){
  List<String> p=CategoryData.groups(1);
  for(String g:new String[]{"ЖКХ","Продукты","Транспорт","Связь","Здоровье","Дом и семья","Прочее"})check(p.contains(g)&&CategoryData.existing(g).equals(g));
  check(CategoryData.existing("").equals("Прочее"));check(CategoryData.children(1,"Транспорт").containsAll(Arrays.asList("ui_fuel","ui_service","ui_repair")));
  check(CategoryData.children(1,"ui_personal_cat").containsAll(Arrays.asList("ui_restaurant","ui_entertainment","ui_gift","ui_clothes")));
  check(CategoryData.groups(2).equals(CategoryData.groups(3)));check(!CategoryData.groups(2).contains("ui_personal_cat"));
  check(CategoryData.custom("  Новое  ").equals("custom:Новое"));check(CategoryData.rawName("custom:Новое").equals("Новое"));check(CategoryData.existing("custom:Новое").equals("custom:Новое"));
  try{CategoryData.custom(" ");throw new AssertionError();}catch(IllegalArgumentException good){count++;}
  try{CategoryData.custom("bad"+((char)31)+"name");throw new AssertionError();}catch(IllegalArgumentException good){count++;}
  for(int mode=1;mode<=3;mode++)for(String group:CategoryData.groups(mode)){check(!CategoryData.icon(mode,group).isEmpty());for(String sub:CategoryData.children(mode,group)){check(!CategoryData.icon(mode,sub).isEmpty());if(sub.startsWith("ui_"))for(String lang:LocaleText.CODES)check(!LocaleText.tr(lang,sub).equals(sub));}}
  check(CategoryData.groups(1).contains("Здоровье"));check(CategoryData.groups(1).contains("ui_obligations"));check(CategoryData.children(1,"Здоровье").containsAll(Arrays.asList("ui_medicine","ui_doctor","ui_dental","ui_tests","ui_gym","ui_pool","ui_massage","ui_sports_sections","ui_medical_services")));
  check(CategoryData.icon(1,"ui_wash").equals("🚿"));for(String k:new String[]{"ui_wash","ui_gym","ui_pool","ui_massage","ui_sports_sections","ui_medical_services"})check(!CategoryData.drawnIcon(k).isEmpty());
  check(LocaleText.tr("ru","ui_obligations").equals("Финнагрузка"));check(LocaleText.tr("ru","Здоровье").equals("Здоровье и спорт"));
  for(String lang:LocaleText.CODES){check(!LocaleText.tr(lang,"ui_obligations").equals("ui_obligations"));check(!LocaleText.tr(lang,"Здоровье").isEmpty());}
  for(int w:new int[]{160,190,220,260,300,360,600})for(float scale:new float[]{1f,1.25f,1.5f,2f})for(float amount:new float[]{0f,55f,110f,220f})for(boolean personal:new boolean[]{false,true}){
    CategoryRowLayout g=new CategoryRowLayout(w,personal,amount*scale,20*scale);
    check(g.icon+g.marker+g.amount+g.label+(personal?3:2)*g.gap==w);check(g.label>=40);check(personal?g.amount>0:g.amount==0);check(g.height>=20*scale);check(g.height==new CategoryRowLayout(w,personal,200*scale,20*scale).height);
  }
  System.out.println("PASS: "+count+" category, legacy key and localization scenarios");
 }
}
