package com.linencheck.app;
import android.content.*;
import android.database.*;
import android.database.sqlite.*;
import java.util.*;
import java.time.*;
import java.io.*;
import java.math.*;
final class MeterDb extends SQLiteOpenHelper {
 static class Obj{final String id,name,country,region,city,street,house,unit;
 Obj(String[] x){id=x[0];name=x[1];country=x[2];region=x[3];city=x[4];street=x[5];house=x[6];unit=x[7];}
 String address(){return MeterLogic.address(country,region,city,street,house,unit);}
 }
 static class Meter{final String id,object,type,serial,channel;Meter(String[] x){id=x[0];object=x[1];type=x[2];serial=x[3];channel=x[4];}}
 static class Reading{final String date,value,usage,cost,provider,source,rate,from,to,photo;Reading(String[] x){date=x[0];value=x[1];usage=x[2];cost=x[3];provider=x[4];source=x[5];rate=x[6];from=x[7];to=x[8];photo=x[9];}}
 MeterDb(Context c){super(c,"fincontrol_meters.db",null,2);}
 @Override public void onConfigure(SQLiteDatabase db){db.setForeignKeyConstraintsEnabled(true);}
 @Override public void onCreate(SQLiteDatabase db){
 db.execSQL("CREATE TABLE objects(id TEXT PRIMARY KEY, name TEXT NOT NULL, country TEXT NOT NULL, region TEXT NOT NULL, city TEXT NOT NULL, street TEXT NOT NULL, house TEXT NOT NULL, unit TEXT NOT NULL)");
 db.execSQL("CREATE TABLE meters(id TEXT PRIMARY KEY, object_id TEXT NOT NULL REFERENCES objects(id), type TEXT NOT NULL, serial TEXT COLLATE NOCASE NOT NULL, channel TEXT COLLATE NOCASE NOT NULL, UNIQUE(object_id,type,serial,channel))");
 db.execSQL("CREATE TABLE readings(meter_id TEXT NOT NULL REFERENCES meters(id), date TEXT NOT NULL, value TEXT NOT NULL, usage TEXT NOT NULL, cost TEXT NOT NULL, provider TEXT NOT NULL, source TEXT NOT NULL, rate TEXT NOT NULL, valid_from TEXT NOT NULL, valid_to TEXT NOT NULL, photo TEXT NOT NULL, PRIMARY KEY(meter_id,date))");
 db.execSQL("CREATE INDEX IF NOT EXISTS idx_reading_date ON readings(date)");
 }
 @Override public void onUpgrade(SQLiteDatabase d,int old,int now){if(old==1&&now==2){d.execSQL("CREATE INDEX IF NOT EXISTS idx_reading_date ON readings(date)");return;}throw new IllegalStateException("Unsupported migration");}
 static String[] row(Cursor c){String[] a=new String[c.getColumnCount()];for(int i=0;i<a.length;i++)a[i]=c.getString(i);return a;}
 List<Obj> objects(){List<Obj> list=new ArrayList<>();try(Cursor c=getReadableDatabase().rawQuery("SELECT id,name,country,region,city,street,house,unit FROM objects ORDER BY name,id",null)){while(c.moveToNext())list.add(new Obj(row(c)));}return list;}
 Obj object(String id){try(Cursor c=getReadableDatabase().rawQuery("SELECT id,name,country,region,city,street,house,unit FROM objects WHERE id=?",new String[]{id})){if(c.moveToFirst())return new Obj(row(c));}throw new IllegalArgumentException("Object not found");}
 String addObject(String name,String country,String region,String city,String street,String house,String unit){
 MeterLogic.address(country,region,city,street,house,unit);ContentValues v=new ContentValues();String id=UUID.randomUUID().toString();v.put("id",id);v.put("name",MeterLogic.required(name));v.put("country",MeterLogic.country(country));v.put("region",MeterLogic.required(region));v.put("city",MeterLogic.required(city));v.put("street",MeterLogic.required(street));v.put("house",MeterLogic.required(house));v.put("unit",unit.trim());getWritableDatabase().insertOrThrow("objects",null,v);return id;
 }
 List<Meter> meters(String id,String type){List<Meter> list=new ArrayList<>();try(Cursor c=getReadableDatabase().rawQuery("SELECT id,object_id,type,serial,channel FROM meters WHERE object_id=? AND type=? ORDER BY serial,channel",new String[]{id,type})){while(c.moveToNext())list.add(new Meter(row(c)));}return list;}
 Meter meter(String id){try(Cursor c=getReadableDatabase().rawQuery("SELECT id,object_id,type,serial,channel FROM meters WHERE id=?",new String[]{id})){if(c.moveToFirst())return new Meter(row(c));}throw new IllegalArgumentException("Meter missing");}
 void addMeter(String object,String type,String serial,String channel){object(object).address();MeterLogic.identity(object,type,serial);ContentValues v=new ContentValues();v.put("id",UUID.randomUUID().toString());v.put("object_id",object);v.put("type",type);v.put("serial",MeterLogic.required(serial));v.put("channel",channel.trim());getWritableDatabase().insertOrThrow("meters",null,v);}
 List<Reading> history(String id){List<Reading> list=new ArrayList<>();try(Cursor c=getReadableDatabase().rawQuery("SELECT date,value,usage,cost,provider,source,rate,valid_from,valid_to,photo FROM readings WHERE meter_id=? ORDER BY date DESC LIMIT 200",new String[]{id})){while(c.moveToNext())list.add(new Reading(row(c)));}return list;}
 Reading last(String id){List<Reading> r=history(id);return r.isEmpty()?null:r.get(0);}
 void cleanupPhotos(File folder){
  if(!folder.isDirectory())return;
  Set<String> used=new HashSet<>();try(Cursor c=getReadableDatabase().rawQuery("SELECT photo FROM readings WHERE photo<>''",null)){while(c.moveToNext())used.add(c.getString(0));}
  File[] files=folder.listFiles();if(files==null)return;
  for(File f:files)if(f.isFile()&&f.getName().matches("[0-9a-f-]{36}\\.jpg")&&!used.contains(f.getName()))f.delete();
 }
 void save(Meter m,String val,String date,String rate,String provider,String source,String from,String to,String photo){
 SQLiteDatabase d=getWritableDatabase();d.beginTransaction();try{
 Meter actual=meter(m.id);if(!actual.object.equals(m.object)||!actual.type.equals(m.type))throw new IllegalArgumentException("Wrong meter");Obj o=object(m.object);o.address();
 Reading prev=last(m.id);
 MeterLogic.Result r=MeterLogic.read(prev==null?null:prev.value,prev==null?null:prev.date,val,date,LocalDate.now());
 BigDecimal cost=null;
 if(!rate.isEmpty()){if(!o.country.equals("RU"))throw new IllegalArgumentException("RUB estimate available only for RU objects");cost=MeterLogic.estimate(o.id,m.object,m.type,m.type,provider,source,rate,from,to,prev==null?"":prev.date,r);}
 ContentValues v=new ContentValues();v.put("meter_id",m.id);v.put("date",r.date.toString());v.put("value",r.current.toPlainString());v.put("usage",r.usage==null?"":r.usage.toPlainString());v.put("cost",cost==null?"":cost.toPlainString());v.put("provider",cost==null?"":provider);v.put("source",cost==null?"":source);v.put("rate",cost==null?"":rate);v.put("valid_from",cost==null?"":from);v.put("valid_to",cost==null?"":to);v.put("photo",photo);d.insertOrThrow("readings",null,v);d.setTransactionSuccessful();
 }finally{d.endTransaction();}
 }
}
