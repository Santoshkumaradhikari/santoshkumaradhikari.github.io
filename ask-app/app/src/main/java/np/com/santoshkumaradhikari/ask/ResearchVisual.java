package np.com.santoshkumaradhikari.ask;

import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Bounded data-only visual specification. No model-generated HTML, code, SVG or executable content. */
final class ResearchVisual {
    static final String PROMPT = "\nFor complex research, distinguish sourced facts, assumptions, estimates and unknowns. Show units, date, methodology, calculations and limitations. Never fabricate sources or values; if evidence is unavailable say so. For a visual, append at most two fenced nepal-visual JSON blocks with title, note (data provenance and units), and type. For table: columns (2–6 strings), rows (up to 30 arrays of strings/numbers). For bar, line or pie: labels (2–20 strings), values (same length, finite numbers; pie nonnegative). For map: points (up to 20 objects with label, lat and lon in degrees; no invented coordinates). For diagram: labels in reading order (2–12 steps). These are local charts, coordinate plots or flow diagrams, not generated photographs. Provide the important results in plain text as well.\n"
            + "Example:\n```nepal-visual\n{\"type\":\"bar\",\"title\":\"Example only\",\"note\":\"Hypothetical values, units: kg\",\"labels\":[\"A\",\"B\"],\"values\":[3,5]}\n```";
    static final Pattern BLOCK = Pattern.compile("(?m)^\\s*```nepal-visual[ \\t]*\\r?\\n([\\s\\S]*?)^\\s*```[ \\t]*(?:\\r?\\n|$)");
    final String type,title,note;
    final List<String> labels=new ArrayList<>();
    final List<Double> values=new ArrayList<>(), lats=new ArrayList<>(), lons=new ArrayList<>();
    final List<List<String>> rows=new ArrayList<>();
    private ResearchVisual(String type,String title,String note){this.type=type;this.title=title;this.note=note;}
    static String str(Object x,int max){
        if(!(x instanceof String||x instanceof Number))throw new IllegalArgumentException("Expected text or number");
        String s=x.toString().trim(); if(s.isEmpty()||s.length()>max)throw new IllegalArgumentException("Text length");return s;
    }
    static double num(Object x){
        if(!(x instanceof Number))throw new IllegalArgumentException("Expected numeric data");
        double v=((Number)x).doubleValue(); if(!Double.isFinite(v)||Math.abs(v)>1e100)throw new IllegalArgumentException("Numeric range");return v;
    }
    static JSONArray array(JSONObject j,String key,int min,int max)throws Exception{
        JSONArray a=j.getJSONArray(key);if(a.length()<min||a.length()>max)throw new IllegalArgumentException("Array length");return a;
    }
    static ResearchVisual parse(String json)throws Exception{
        if(json.length()>24000)throw new IllegalArgumentException("Visual size");
        JSONObject j=new JSONObject(json);String t=j.getString("type");ResearchVisual v=new ResearchVisual(t,str(j.get("title"),160),str(j.get("note"),600));
        switch(t){
            case "table":{
                JSONArray cols=array(j,"columns",2,6),rs=array(j,"rows",1,30);
                for(int i=0;i<cols.length();i++)v.labels.add(str(cols.get(i),80));
                for(int i=0;i<rs.length();i++){JSONArray r=rs.getJSONArray(i);if(r.length()!=cols.length())throw new IllegalArgumentException("Column count");List<String> row=new ArrayList<>();for(int k=0;k<r.length();k++)row.add(str(r.get(k),300));v.rows.add(row);}break;}
            case "bar":case "line":case "pie":{
                JSONArray a=array(j,"labels",2,20),b=array(j,"values",2,20);if(a.length()!=b.length())throw new IllegalArgumentException("Length mismatch");
                double total=0;for(int i=0;i<a.length();i++){v.labels.add(str(a.get(i),100));double n=num(b.get(i));if(t.equals("pie")&&n<0)throw new IllegalArgumentException("Negative pie");v.values.add(n);total+=n;}
                if(t.equals("pie")&&total<=0)throw new IllegalArgumentException("Empty pie");break;}
            case "map":{
                JSONArray a=array(j,"points",1,20);
                for(int i=0;i<a.length();i++){JSONObject p=a.getJSONObject(i);double lat=num(p.get("lat")),lon=num(p.get("lon"));if(Math.abs(lat)>90||Math.abs(lon)>180)throw new IllegalArgumentException("Coordinates");v.labels.add(str(p.get("label"),100));v.lats.add(lat);v.lons.add(lon);}break;}
            case "diagram":{
                JSONArray a=array(j,"labels",2,12);for(int i=0;i<a.length();i++)v.labels.add(str(a.get(i),160));break;}
            default:throw new IllegalArgumentException("Unsupported visual");
        }
        return v;
    }
    static List<ResearchVisual> extract(String answer){
        List<ResearchVisual> out=new ArrayList<>(); if(answer.length()>120000)return out;
        Matcher m=BLOCK.matcher(answer);int tries=0;while(m.find()&&tries++<2){try{out.add(parse(m.group(1)));}catch(Exception ignored){}}return out;
    }
    static String plain(String answer){
        if(answer.length()>120000)return answer;
        Matcher m=BLOCK.matcher(answer);StringBuffer b=new StringBuffer();int count=0;
        while(m.find()){String replacement; try{if(count++>=2)throw new IllegalArgumentException();parse(m.group(1));replacement="\n";}catch(Exception e){replacement="\n[Visual data could not be validated; no chart was drawn.]\n";}m.appendReplacement(b,Matcher.quoteReplacement(replacement));}
        m.appendTail(b);return b.toString().trim();
    }
    double total(){double n=0;for(double x:values)n+=x;return n;}
    static String fmt(double n){return java.text.NumberFormat.getNumberInstance(java.util.Locale.US).format(n);}
}
