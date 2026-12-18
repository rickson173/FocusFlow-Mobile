package io.github.dcckaue.focusflow.mobile;
import java.nio.file.*;
import java.util.*;
import java.io.*;
public class CategoryExchangeSelfTest {
 static int checks;
 static void ok(boolean val){checks++;if(!val)throw new AssertionError("check "+checks);}
 static CategoryExchange.Entry item(String id,String title){return new CategoryExchange.Entry(id,title,"tag","#123456",false,null);}
 public static void main(String[] args)throws Exception{
  var base=CategoryExchange.defaults();var pc=new TreeMap<>(base);var phone=new TreeMap<>(base);
  String a="cat-"+UUID.randomUUID(),b="cat-"+UUID.randomUUID();
  pc.put(a,item(a,"PC custom"));phone.put(b,item(b,"Phone custom"));
  var merged=CategoryExchange.merge(base,pc,phone);ok(merged.size()==12);ok(merged.get(a).equals(pc.get(a)));ok(merged.get(b).equals(phone.get(b)));
  ok(CategoryExchange.decode(CategoryExchange.encode(merged)).equals(merged));
  var pc2=new TreeMap<>(merged);var phone2=new TreeMap<>(merged);pc2.put(a,item(a,"Renamed PC"));phone2.put(b,item(b,"Renamed Android"));
  var later=CategoryExchange.merge(merged,pc2,phone2);ok(later.get(a).name.equals("Renamed PC"));ok(later.get(b).name.equals("Renamed Android"));
  phone2.put(a,item(a,"Conflict Android"));try{CategoryExchange.merge(merged,pc2,phone2);throw new AssertionError();}catch(CategoryExchange.Conflict expected){checks++;}
  phone2.put(a,merged.get(a));pc2.put(a,CategoryExchange.Entry.alias(a,CategoryExchange.NONE));later=CategoryExchange.merge(merged,pc2,phone2);ok(CategoryExchange.resolve(later,a).equals(CategoryExchange.NONE));
  phone2.remove(a);ok(CategoryExchange.merge(merged,pc2,phone2).get(a).to.equals(CategoryExchange.NONE));
  Path folder=Files.createTempDirectory("category-exchange"),f=folder.resolve("catalog.properties");
  CategoryExchange.atomic(f,CategoryExchange.encode(pc));byte[] before=Files.readAllBytes(f);
  var bad=new TreeMap<>(phone);bad.put(a,item(a,"Conflicting local"));
  try{CategoryExchange.exchange(f,CategoryExchange.encode(base),CategoryExchange.encode(bad));throw new AssertionError();}catch(CategoryExchange.Conflict expected){checks++;}
  ok(Arrays.equals(before,Files.readAllBytes(f)));byte[] result=CategoryExchange.exchange(f,CategoryExchange.encode(base),CategoryExchange.encode(phone));
  ok(CategoryExchange.decode(result).equals(merged));ok(Arrays.equals(before,Files.readAllBytes(f.resolveSibling("catalog.properties.sync-backup"))));
  ok(CategoryExchange.decode(CategoryExchange.exchange(f,CategoryExchange.encode(merged),result)).equals(merged));
  var corrupt=new TreeMap<>(base);corrupt.put(a,CategoryExchange.Entry.alias(a,b));corrupt.put(b,CategoryExchange.Entry.alias(b,a));
  try{CategoryExchange.encode(corrupt);throw new AssertionError();}catch(IOException expected){checks++;}
  for(Path p:Files.newDirectoryStream(folder))Files.delete(p);Files.delete(folder);
  System.out.println("CategoryExchange: "+checks+" checks passed");
 }
}
