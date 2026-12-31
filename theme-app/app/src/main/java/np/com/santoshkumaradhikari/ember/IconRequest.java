package np.com.santoshkumaradhikari.ember;
/** Does not enumerate apps; serialises only explicit selections supplied by the review dialog. */
final class IconRequest {
 private IconRequest(){}
 static String build(String[] labels,String[] components,boolean[] selected){
   if(labels.length!=components.length||labels.length!=selected.length)throw new IllegalArgumentException("Invalid selection");
   StringBuilder sb=new StringBuilder("Ember Icons: selected apps without an icon\n");int count=0;
   for(int j=0;j<selected.length;j++)if(selected[j]){
     count++;sb.append(labels[j].replace('\n',' ').replace('\r',' ')).append("  ComponentInfo{").append(components[j]).append("}\n");
     if(sb.length()>100000)throw new IllegalArgumentException("Select a smaller list");
   }
   return count==0?null:sb.toString();
 }
}
