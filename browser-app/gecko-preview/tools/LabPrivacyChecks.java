package np.com.santoshkumaradhikari.browser.gecko;
final class LabPrivacyChecks {
  private static int count;
  static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); count++; }
  public static void main(String[] args) {
    for (String key : new String[]{"https_only","block_location","block_camera","block_mic","secure_regular","fp_farble_strict"})
      check(LabPrivacy.defaultBoolean(key,false),key);
    for (String key : new String[]{"allow_fb","allow_x","allow_linkedin"})
      check(!LabPrivacy.defaultBoolean(key,true),key);
    check(LabPrivacy.defaultBoolean("save_history",true),"existing ordinary settings retained");
    for(String u : new String[]{"https://www.facebook.com/tr/?id=1","https://www.google-analytics.com/g/collect?v=2","https://region1.google-analytics.com/collect","https://analytics.tiktok.com/api/v2/pixel","https://px.ads.linkedin.com/collect","https://ct.pinterest.com/v3/","https://www.googleadservices.com/pagead/conversion/123"})
      check(LabPrivacy.beacon(u,"xmlhttprequest"),u);
    for(String u : new String[]{"https://www.facebook.com/travel","https://www.facebook.com/api/graphql","https://www.facebook.com/login","https://www.facebook.com/tracker-image","https://graph.facebook.com/v1/foo","https://www.facebook.com.evil.example/tr","https://www.facebook.com@evil.example/tr","https://www.instagram.com/reels","https://www.youtube.com/watch?v=example","https://cdn.example/video.mp4","https://www.google-analytics.com/analytics.js","https://analytics.tiktok.com/api/v2/pixelation","not-a-url"})
      check(!LabPrivacy.beacon(u,"xmlhttprequest"),u);
    check(!LabPrivacy.beacon("https://www.facebook.com/tr","main_frame"),"no navigation blocking");
    check(!LabPrivacy.beacon("https://www.facebook.com/tr","media"),"no media blocking");
    check(!LabPrivacy.beacon("https://www.facebook.com/tr","script"),"no script blocking");
    check(LabPrivacy.refreshMillis("uboquick")==86400000L,"daily quickfix");
    check(LabPrivacy.refreshMillis("easylist")==604800000L,"weekly normal list");
    check(LabPrivacy.safeListRedirect("https://github.com/release","https://release-assets.githubusercontent.com/asset"),"github assets");
    check(LabPrivacy.safeListRedirect("https://easylist.to/a","https://easylist.to/b"),"same origin");
    check(!LabPrivacy.safeListRedirect("https://easylist.to/a","http://easylist.to/b"),"downgrade");
    check(!LabPrivacy.safeListRedirect("https://easylist.to/a","https://evil.example/b"),"foreign host");
    check(!LabPrivacy.safeListRedirect("https://github.com/a","https://release-assets.githubusercontent.com.evil/b"),"lookalike");
    check(!LabPrivacy.safeListRedirect("https://easylist.to/a","https://user@easylist.to/b"),"userinfo");
    check(!LabPrivacy.safeListRedirect("https://easylist.to/a","https://easylist.to:8443/b"),"foreign port");
    check(LabPrivacy.socialSelectors("https://www.facebook.com/").length==2,"Facebook cosmetic fallback");
    check(LabPrivacy.socialSelectors("https://www.instagram.com/").length==1,"Instagram explicit ad marker");
    check(LabPrivacy.socialSelectors("https://www.facebook.com.evil.example/").length==0,"lookalike scope");
    check(LabPrivacy.socialSelectors("https://www.youtube.com/").length==0,"ordinary video not covered by fallback");
    System.out.println("Lab endpoint, defaults, lists and cosmetic scope: "+count+" checks passed");
  }
}
