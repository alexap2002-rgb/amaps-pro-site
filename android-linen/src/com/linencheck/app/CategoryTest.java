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
  System.out.println("PASS: "+count+" category, legacy key and localization scenarios");
 }
}
