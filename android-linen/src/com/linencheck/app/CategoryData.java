package com.linencheck.app;
import java.util.*;
final class CategoryData {
 static final String CUSTOM="custom:";
 static final String[][] PERSONAL={
  {"ЖКХ","🏠","m_electric:⚡","m_cold:💧","m_hot:♨️","m_gas:🔥","ui_heating:🌡️","ui_household:🛠️","ui_internet:🌐"},
  {"Продукты","🛒","ui_shop:🛒","ui_market:🥕","ui_delivery:📦"},
  {"Транспорт","🚗","ui_fuel:⛽","ui_service:🔧","ui_repair:🛠️","ui_wash:🚿","ui_parking:🅿️","ui_insurance:🛡️","ui_taxi:🚕"},
  {"Связь","📱","ui_phone:📱","ui_internet:🌐","ui_subscriptions:🎬"},
  {"Здоровье","❤️","ui_medicine:💊","ui_doctor:🩺","ui_dental:🦷","ui_tests:🧪","ui_gym:🏋️","ui_pool:🏊","ui_massage:💆","ui_sports_sections:🏃","ui_medical_services:🏥"},
  {"Дом и семья","👪","ui_education:🎓","ui_kids:🧸","ui_furniture:🛋️","ui_pets:🐾"},
  {"ui_personal_cat","🛍️","ui_restaurant:🍽️","ui_entertainment:🎭","ui_gift:🎁","ui_clothes:👕","ui_shoes:👟","ui_beauty:🧴"},
  {"ui_travel","✈️","ui_ticket:🎫","ui_hotel:🏨","ui_tours:🗺️","ui_rent:🚘"},
  {"ui_obligations","🏦","ui_loans:💳","ui_mortgage:🏠","ui_taxes:🧾","ui_insurance:🛡️","ui_fees:💸"},
  {"Прочее","📁","ui_othercost:📌"}
 };
 static final String[][] BUSINESS={
  {"ui_materials","📦","ui_raw:🧱","ui_components:⚙️","ui_tools:🔧"},
  {"ui_staff","👥","ui_salary:💵","ui_contributions:🧾","ui_training:🎓"},
  {"ui_office","🏢","ui_rent:🔑","ui_household:🛠️","ui_internet:🌐","ui_furniture:🪑"},
  {"ui_advertising","📣","ui_ads:📣","ui_sales:🤝","ui_fees:💸"},
  {"ui_logistics","🚚","ui_freight:🚚","ui_fuel:⛽","ui_service:🔧","ui_repair:🛠️","ui_storage:📦"},
  {"ui_services","🤝","ui_accounting:🧮","ui_legal:⚖️","ui_software:💻"},
  {"ui_obligations","🏦","ui_taxes:🧾","ui_loans:💳","ui_insurance:🛡️","ui_fees:💸"},
  {"Прочее","📁","ui_othercost:📌"}
 };
 static String[][] rows(int mode){return mode==1?PERSONAL:BUSINESS;}
 static String rawName(String s){return s.startsWith(CUSTOM)?s.substring(CUSTOM.length()):s;}
 static String custom(String s){String n=s.trim();if(n.isEmpty()||n.length()>60||n.chars().anyMatch(Character::isISOControl))throw new IllegalArgumentException();return CUSTOM+n;}
 static List<String> groups(int mode){List<String> out=new ArrayList<>();for(String[] r:rows(mode))out.add(r[0]);return out;}
 static List<String> children(int mode,String group){List<String> out=new ArrayList<>();for(String[] r:rows(mode))if(r[0].equals(group))for(int j=2;j<r.length;j++)out.add(r[j].split(":",2)[0]);return out;}
 static String icon(int mode,String key){for(String[] r:rows(mode)){if(r[0].equals(key))return r[1];for(int i=2;i<r.length;i++){String[] s=r[i].split(":",2);if(s[0].equals(key))return s[1];}}return "📌";}
 // Native artwork for symbols that must be readable even on old Android emoji fonts.
 static String drawnIcon(String key){switch(key){case "ui_wash":return "wash";case "ui_gym":return "gym";case "ui_pool":return "pool";case "ui_massage":return "massage";case "ui_sports_sections":return "sport";case "ui_medical_services":return "medical";default:return "";}}
 static String existing(String raw){return raw==null||raw.trim().isEmpty()?"Прочее":raw;}
}
