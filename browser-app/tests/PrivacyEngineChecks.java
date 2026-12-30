package np.com.santoshkumaradhikari.browser.gecko;

public final class PrivacyEngineChecks {
    private static int checks;
    public static final class Fake {
        int mode=0, writes=0;
        String uri="https://engine-default.invalid/dns-query";
        Boolean fp=false, privateFp=true;
        String overrides="-DeviceSensors,+OtherTarget";
        boolean refuseMode, refuseFingerprint, badReadback, refuseExtremePrivate;
        public Integer getTrustedRecusiveResolverMode(){return mode;}
        public String getTrustedRecursiveResolverUri(){return uri;}
        public void setTrustedRecursiveResolverMode(int mode){if(refuseMode && mode==3)throw new IllegalStateException();this.mode=mode;writes++;}
        public void setTrustedRecursiveResolverUri(String uri){this.uri=uri;writes++;}
        public Boolean getFingerprintingProtection(){return fp;}
        public Boolean getFingerprintingProtectionPrivateBrowsing(){return privateFp;}
        public void setFingerprintingProtectionPrivateBrowsing(boolean enabled){if(refuseExtremePrivate&&overrides.contains("+Gamepad")) throw new IllegalArgumentException();privateFp=enabled;writes++;}
        public String getFingerprintingProtectionOverrides(){return overrides;}
        public void setFingerprintingProtectionOverrides(String value){overrides=value;writes++;}
        public void setFingerprintingProtection(boolean enabled){if(refuseFingerprint)throw new IllegalStateException();if(!badReadback)fp=enabled;writes++;}
    }
    public static final class Unset {
        Integer mode; String uri; boolean refuse;
        public int getTrustedRecusiveResolverMode(){return mode.intValue();}
        public String getTrustedRecursiveResolverUri(){return uri;}
        public void setTrustedRecursiveResolverMode(int m){if(refuse)throw new IllegalArgumentException();mode=m;}
        public void setTrustedRecursiveResolverUri(String u){uri=u;}
    }
    static void ok(boolean v){if(!v)throw new AssertionError("check "+(checks+1));checks++;}
    public static void main(String[] args){
        Fake f=new Fake();PrivacyEngineOptions p=new PrivacyEngineOptions(f);
        p.apply("default",false);ok(f.writes==0);ok(p.dnsStatus().contains("default"));ok(p.fingerprintStatus().contains("default"));
        p.apply("default",true);ok(Boolean.TRUE.equals(f.fp));ok(p.fingerprintStatus().contains("test required"));
        p.apply("default",false);ok(Boolean.FALSE.equals(f.fp));ok(p.fingerprintStatus().contains("restored"));
        p.apply("quad9",false);ok(f.mode==3);ok(f.uri.equals("https://dns.quad9.net/dns-query"));ok(p.dnsStatus().contains("leak test"));
        int writes=f.writes;p.apply("quad9",false);ok(f.writes==writes);
        p.apply("cloudflare",false);ok(f.mode==3);ok(f.uri.equals("https://cloudflare-dns.com/dns-query"));
        p.apply("system",false);ok(f.mode==5);ok(p.dnsStatus().contains("system DNS"));
        ok(!PrivacyEngineOptions.dnsAllowed("https://untrusted.invalid/"));ok(PrivacyEngineOptions.dnsAllowed("quad9"));
        Fake fail=new Fake();String before=fail.uri;fail.refuseMode=true;PrivacyEngineOptions failed=new PrivacyEngineOptions(fail);
        failed.apply("quad9",false);ok(fail.mode==0);ok(fail.uri.equals(before));ok(failed.dnsStatus().contains("restored"));
        // As the real engine behaves: the mode cannot be read until it has been set once.
        for(String id:new String[]{"system","quad9","cloudflare"}){
            Unset u=new Unset();PrivacyEngineOptions fresh=new PrivacyEngineOptions(u);ok(!fresh.systemDnsReady());
            fresh.apply(id,false);ok(u.mode==("system".equals(id)?5:3));ok(!fresh.dnsStatus().contains("failed"));ok(fresh.systemDnsReady()=="system".equals(id));
            fresh.apply("default",false);ok(u.mode==0);ok(fresh.dnsStatus().contains("restored"));
        }
        Unset refusing=new Unset();refusing.refuse=true;PrivacyEngineOptions stays=new PrivacyEngineOptions(refusing);
        stays.apply("system",false);ok(!stays.systemDnsReady());ok(stays.dnsStatus().contains("failed"));
        Fake noFp=new Fake();noFp.fp=null;PrivacyEngineOptions unsupported=new PrivacyEngineOptions(noFp);
        unsupported.apply("default",true);ok(noFp.writes==0);ok(unsupported.fingerprintStatus().contains("unavailable"));
        Fake initiallyOn=new Fake();initiallyOn.fp=true;PrivacyEngineOptions original=new PrivacyEngineOptions(initiallyOn);
        original.apply("default",true);original.apply("default",false);ok(initiallyOn.fp);
        Fake bad=new Fake();bad.badReadback=true;PrivacyEngineOptions b=new PrivacyEngineOptions(bad);
        b.apply("default",true);ok(b.fingerprintStatus().contains("failed"));ok(!bad.fp);
        PrivacyEngineOptions absent=new PrivacyEngineOptions(new Object());absent.apply("quad9",true);ok(absent.dnsStatus().contains("unavailable"));ok(absent.fingerprintStatus().contains("unavailable"));
        Fake strict=new Fake();strict.fp=null;strict.privateFp=null;strict.overrides=null;
        PrivacyEngineOptions hard=new PrivacyEngineOptions(strict);
        hard.apply("default",false,true);ok(Boolean.TRUE.equals(strict.fp));ok(Boolean.TRUE.equals(strict.privateFp));
        ok(strict.overrides.contains("+HttpUserAgent"));ok(strict.overrides.contains("+DeviceSensors"));
        ok(strict.overrides.contains("+AudioContext"));ok(strict.overrides.contains("+WebGLRenderInfo"));
        ok(strict.overrides.contains("+CanvasExtractionFromThirdPartiesIsBlocked"));
        ok(!strict.overrides.contains("+CanvasExtractionBeforeUserInputIsBlocked"));ok(strict.overrides.contains("+EfficientCanvasRandomization"));
        java.util.List<String> strictRules=java.util.Arrays.asList(strict.overrides.split(","));
        for(String addition:new String[]{"WebGLRandomization","EfficientCanvasRandomization","NavigatorHWConcurrency"}) {
            ok(java.util.Collections.frequency(strictRules,"+"+addition)==1);
            String previous="-"+addition+",+OtherTarget,+"+addition;
            java.util.List<String> replaced=java.util.Arrays.asList(PrivacyEngineOptions.strictOverrides(previous).split(","));
            ok(java.util.Collections.frequency(replaced,"+"+addition)==1);
            ok(!replaced.contains("-"+addition));
            ok(replaced.contains("+OtherTarget"));
        }
        for(String alternate:new String[]{"WebGLVendorRandomize","WebGLVendorSanitize","WebGLVendorConstant",
                "WebGLRendererConstant","NavigatorHWConcurrencyTiered","JSLocale","JSDateTimeUTC","ScreenRect"}) {
            ok(!strictRules.contains("+"+alternate));
        }
        ok(hard.strictStatus().contains("readback matches"));
        int beforeWrites=strict.writes;hard.apply("default",false,true);ok(strict.writes==beforeWrites);
        hard.apply("default",false,false);ok(Boolean.FALSE.equals(strict.fp));ok(Boolean.TRUE.equals(strict.privateFp));ok(strict.overrides.isEmpty());
        Fake preserved=new Fake();PrivacyEngineOptions restore=new PrivacyEngineOptions(preserved);
        restore.apply("default",false,true);ok(!preserved.overrides.contains("-DeviceSensors"));ok(preserved.overrides.contains("+OtherTarget"));
        restore.apply("default",false,false);ok(preserved.overrides.equals("-DeviceSensors,+OtherTarget"));
        Fake extra=new Fake();extra.overrides="-Gamepad,+MaxTouchPointsCollapse,+OtherTarget";
        PrivacyEngineOptions extreme=new PrivacyEngineOptions(extra);
        extreme.apply("default",false,false,true);
        ok(extra.writes==0);ok(!extra.fp);
        extreme.apply("default",false,true);
        String baseline=extra.overrides;
        ok(!baseline.contains("+Gamepad"));ok(baseline.contains("+MaxTouchPointsCollapse"));
        extreme.apply("default",false,true,true);
        ok(extra.fp);ok(extra.privateFp);ok(extreme.strictStatus().contains("Extreme targets requested"));
        java.util.List<String> extraRules=java.util.Arrays.asList(extra.overrides.split(","));
        for(String target:PrivacyEngineOptions.EXTREME_EXTRA) {
            ok(java.util.Collections.frequency(extraRules,"+"+target)==1);
            ok(!extraRules.contains("-"+target));
        }
        ok(extraRules.contains("-MaxTouchPointsCollapse"));ok(!extraRules.contains("+MaxTouchPointsCollapse"));
        ok(extraRules.contains("+OtherTarget"));ok(extraRules.contains("+WebGLRandomization"));
        for(String noNew:new String[]{"AllTargets","JSDateTimeUTC","JSLocale","ScreenRect","RoundWindowSize",
                "CSSPrefersReducedMotion","CSSPrefersColorScheme"}) ok(!extraRules.contains("+"+noNew));
        int extraWrites = extra.writes;
        extreme.apply("default",false,true,true);ok(extra.writes==extraWrites);
        extreme.apply("default",false,true);ok(extra.overrides.equals(baseline));
        extra.refuseExtremePrivate=true;
        extreme.apply("default",false,true,true);ok(extra.overrides.equals(baseline));
        ok(extreme.strictStatus().contains("previous rules restored"));
        extreme.apply("default",false,false);ok(extra.overrides.equals("-Gamepad,+MaxTouchPointsCollapse,+OtherTarget"));ok(!extra.fp);
        for(int mask=0;mask<16;mask++){
            boolean v=(mask&1)!=0,a=(mask&2)!=0,c=(mask&4)!=0,m=(mask&8)!=0;
            ok(PrivacyEngineOptions.blocksMedia(v,a,c,m)==((v&&c)||(a&&m)));
        }
        for(int mask=0;mask<8;mask++){
            boolean c=(mask&1)!=0,m=(mask&2)!=0,l=(mask&4)!=0;
            ok(PrivacyEngineOptions.blocksAndroidPermission("android.permission.CAMERA",c,m,l)==c);
            ok(PrivacyEngineOptions.blocksAndroidPermission("android.permission.RECORD_AUDIO",c,m,l)==m);
            ok(PrivacyEngineOptions.blocksAndroidPermission("android.permission.ACCESS_FINE_LOCATION",c,m,l)==l);
            ok(PrivacyEngineOptions.blocksAndroidPermission("android.permission.ACCESS_COARSE_LOCATION",c,m,l)==l);
            ok(!PrivacyEngineOptions.blocksAndroidPermission("android.permission.INTERNET",c,m,l));
            ok(!PrivacyEngineOptions.blocksAndroidPermission(null,c,m,l));
        }
        System.out.println(checks+" privacy engine option checks passed (fake engine; no network).");
    }
}
