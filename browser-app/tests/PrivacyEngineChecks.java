package np.com.santoshkumaradhikari.browser.gecko;

public final class PrivacyEngineChecks {
    private static int checks;
    public static final class Fake {
        int mode=0, writes=0;
        String uri="https://engine-default.invalid/dns-query";
        Boolean fp=false;
        boolean refuseMode, refuseFingerprint, badReadback;
        public Integer getTrustedRecusiveResolverMode(){return mode;}
        public String getTrustedRecursiveResolverUri(){return uri;}
        public void setTrustedRecursiveResolverMode(int mode){if(refuseMode && mode==3)throw new IllegalStateException();this.mode=mode;writes++;}
        public void setTrustedRecursiveResolverUri(String uri){this.uri=uri;writes++;}
        public Boolean getFingerprintingProtection(){return fp;}
        public void setFingerprintingProtection(boolean enabled){if(refuseFingerprint)throw new IllegalStateException();if(!badReadback)fp=enabled;writes++;}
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
        Fake noFp=new Fake();noFp.fp=null;PrivacyEngineOptions unsupported=new PrivacyEngineOptions(noFp);
        unsupported.apply("default",true);ok(noFp.writes==0);ok(unsupported.fingerprintStatus().contains("unavailable"));
        Fake initiallyOn=new Fake();initiallyOn.fp=true;PrivacyEngineOptions original=new PrivacyEngineOptions(initiallyOn);
        original.apply("default",true);original.apply("default",false);ok(initiallyOn.fp);
        Fake bad=new Fake();bad.badReadback=true;PrivacyEngineOptions b=new PrivacyEngineOptions(bad);
        b.apply("default",true);ok(b.fingerprintStatus().contains("failed"));ok(!bad.fp);
        PrivacyEngineOptions absent=new PrivacyEngineOptions(new Object());absent.apply("quad9",true);ok(absent.dnsStatus().contains("unavailable"));ok(absent.fingerprintStatus().contains("unavailable"));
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
