package np.com.santoshkumaradhikari.browser;

import org.json.JSONArray;
import org.json.JSONObject;

public final class SponsorSegmentsChecks {
    static JSONObject segment(String kind,String action,double from,double to,double duration) throws Exception {
        return new JSONObject().put("category",kind).put("actionType",action)
                .put("segment",new JSONArray().put(from).put(to)).put("videoDuration",duration);
    }
    static void check(boolean required) { if (!required) throw new AssertionError(); }
    public static void main(String[] args) throws Exception {
        int[] modes={2,1,0,0,1,0,0,1,2};
        JSONArray options=new JSONArray()
                .put(segment("sponsor","skip",5,9,100))
                .put(segment("intro","skip",0,3,100))
                .put(segment("outro","skip",90,99,100))
                .put(segment("selfpromo","skip",20,20.4,100))
                .put(segment("poi_highlight","poi",33,33,100))
                .put(segment("filler","skip",1,99,100))
                .put(segment("filler","mute",30,38,100))
                .put(segment("filler","skip",100,120,100));
        JSONArray fixture=new JSONArray().put(new JSONObject().put("videoID","other123456").put("segments",options))
                .put(new JSONObject().put("videoID","abcdefghijk").put("segments",options));
        JSONArray ranges=new JSONArray(SponsorSegments.parse("abcdefghijk",fixture.toString(),modes,1));
        check(ranges.length()==3);
        check(ranges.getJSONArray(0).getBoolean(4));
        check(!ranges.getJSONArray(1).getBoolean(4) && ranges.getJSONArray(1).getInt(3)==1);
        check(!ranges.getJSONArray(2).getBoolean(4) && ranges.getJSONArray(2).getInt(3)==7);
        check(new JSONArray(SponsorSegments.parse("unknown1234",fixture.toString(),modes,1)).length()==0);
        check(new JSONArray(SponsorSegments.parse("abcdefghijk",fixture.toString(),modes,5)).length()==1);
        check(SponsorSegments.video("https://m.youtube.com/watch?v=abcdefghijk").equals("abcdefghijk"));
        check(SponsorSegments.video("https://m.youtube.com.evil/watch?v=abcdefghijk")==null);
        check(SponsorSegments.video("https://www.youtube.com/watch?v=abcdefghijk&v=other123456")==null);
        check(SponsorSegments.prefix("abcdefghijk").matches("[0-9a-f]{4}"));
        System.out.println("10 SponsorBlock parser and lookup-policy checks passed");
    }
}
