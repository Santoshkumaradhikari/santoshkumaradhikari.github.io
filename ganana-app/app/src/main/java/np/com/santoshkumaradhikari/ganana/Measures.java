package np.com.santoshkumaradhikari.ganana;

/**
 * Nepali land, gold and grain measures. Land factors are the standard ones used by the Department of
 * Land Management and Archive (Malpot) and in survey maps:
 *   Hills: 1 ropani = 16 aana = 64 paisa = 256 dam; 1 ropani = 74 ft x 74 ft = 5,476 sq ft.
 *   Terai: 1 bigha = 20 kattha = 400 dhur; 1 bigha = 72,900 sq ft (1 kattha = 3,645 sq ft, 1 dhur = 182.25 sq ft).
 *   1 sq ft = 0.09290304 square metre exactly (1 ft = 0.3048 m).
 */
public final class Measures {
    private Measures() {}

    public static final double SQFT_M2 = 0.09290304;
    public static final double ROPANI = 5476, AANA = 342.25, PAISA = 85.5625, DAM = 21.390625;
    public static final double BIGHA = 72900, KATTHA = 3645, DHUR = 182.25;
    public static final double ACRE = 43560, HECTARE_M2 = 10000;

    public static double ropaniToSqft(double r, double a, double p, double d) { return r * ROPANI + a * AANA + p * PAISA + d * DAM; }
    public static double bighaToSqft(double b, double k, double dh) { return b * BIGHA + k * KATTHA + dh * DHUR; }

    /** Split square feet into ropani-aana-paisa-dam; dam keeps decimals. */
    public static double[] sqftToRopani(double sqft) {
        long totalDam = (long) Math.floor(sqft / DAM + 1e-9);
        double restDam = sqft / DAM - totalDam;
        long r = totalDam / 256, a = totalDam % 256 / 16, p = totalDam % 16 / 4, d = totalDam % 4;
        return new double[]{r, a, p, d + restDam};
    }

    public static double[] sqftToBigha(double sqft) {
        long totalDhur = (long) Math.floor(sqft / DHUR + 1e-9);
        double rest = sqft / DHUR - totalDhur;
        return new double[]{totalDhur / 400, totalDhur % 400 / 20, totalDhur % 20 + rest};
    }

    // Gold and silver: 1 tola = 11.6638038 g (180 grains), 1 tola = 100 lal. Troy ounce = 31.1034768 g.
    public static final double TOLA_G = 11.6638038, LAL_G = TOLA_G / 100, TROY_OZ_G = 31.1034768;

    // Grain (customary, they vary by district): 1 muri = 20 pathi, 1 pathi = 8 mana. 1 mana is about 0.57 litre.
    public static final double MANA_L = 0.568, PATHI_MANA = 8, MURI_PATHI = 20;
}
