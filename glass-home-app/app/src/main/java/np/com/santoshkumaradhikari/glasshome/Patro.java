package np.com.santoshkumaradhikari.glasshome;

/** Bikram Sambat dates, worked out on the phone. Month lengths come from patro/data.js on santoshkumaradhikari.com.np. */
final class Patro {
    static final int FIRST=2080,LAST=2110;
    /** Days since 1970-01-01 of 1 Baisakh 2080 (2023-04-14). */
    private static final long START=19461L;
    /** One digit a month: its length minus 29. */
    private static final String LENGTHS="232321110011232321110102223222101011223222101011232321110012132321110102223222101011223321101011232321110012132321110102223222101011223321101011232321110012222322011002223222101011223321101011232321110012222322011011223222101011223321101011232321110012222322011011223222101011232321101011232321110102222322101011223222101011232321110011232321110102222322101011223222101011";
    static final String[] MONTHS={"बैशाख","जेठ","असार","साउन","भदौ","असोज","कात्तिक","मंसिर","पुस","माघ","फागुन","चैत"};
    static final String[] MONTHS_EN={"Baisakh","Jestha","Asar","Saun","Bhadau","Asoj","Kattik","Mangsir","Poush","Magh","Falgun","Chait"};
    static final String[] DAYS={"आइतबार","सोमबार","मंगलबार","बुधबार","बिहीबार","शुक्रबार","शनिबार"};
    static final String[] SHORT={"आ","सो","मं","बु","बि","शु","श"};

    static int length(int year,int month){return 29+LENGTHS.charAt((year-FIRST)*12+month)-'0';}
    /** Year, month (0 to 11) and day for a day number since 1970, or null outside the table. */
    static int[] date(long day){
        long left=day-START;if(left<0)return null;
        for(int y=FIRST;y<=LAST;y++)for(int m=0;m<12;m++){int n=length(y,m);if(left<n)return new int[]{y,m,(int)left+1};left-=n;}
        return null;
    }
    /** 0 is Sunday. */
    static int weekday(long day){return (int)Math.floorMod(day+4,7L);}
    /** Today in Nepal, as days since 1970. */
    static long today(long millis){return Math.floorDiv(millis+20700000L,86400000L);}
    static String digits(int n){
        StringBuilder b=new StringBuilder();for(char c:String.valueOf(n).toCharArray())b.append((char)('०'+c-'0'));return b.toString();
    }
    private Patro(){}
}
