package np.com.santoshkumaradhikari.ganana;

import static org.junit.Assert.*;

import java.math.BigDecimal;
import java.util.List;

import org.junit.Test;

public class MoneyTest {
    @Test public void emi() {
        assertEquals(13215.07, Money.emi(1_000_000, 10, 120), 0.01);
        assertEquals(1000, Money.emi(12_000, 0, 12), 1e-9);
        List<Money.Row> s = Money.schedule(1_000_000, 10, 120);
        assertEquals(120, s.size());
        assertEquals(0, s.get(119).balance, 1e-6);
        double paid = 0; for (Money.Row r : s) paid += r.principal;
        assertEquals(1_000_000, paid, 1e-4);
        assertEquals(8333.33, s.get(0).interest, 0.01);
    }

    @Test public void flatRateIsDearer() {
        double r = Money.flatToReducing(10, 12);
        assertEquals(18.0, r, 0.3); // a 10 % flat one-year loan costs about 18 % on a reducing balance
    }

    @Test public void interest() {
        assertEquals(12000, Money.simple(100_000, 12, 1), 1e-9);
        assertEquals(112682.50, Money.compoundAmount(100_000, 12, 1, 12), 0.01);
        assertEquals(12.55, Money.effective(12, 4), 0.01);
    }

    @Test public void fixedDeposit() {
        Money.Fd f = Money.fd(100_000, 8, 12, 6, true);
        // four quarters of 2 %, 6 % tax taken each time: net quarterly rate 1.88 %
        assertEquals(100_000 * Math.pow(1.0188, 4), f.maturity, 0.01);
        assertEquals(f.grossInterest * 0.06, f.tds, 1e-6);
        Money.Fd payout = Money.fd(100_000, 8, 12, 6, false);
        assertEquals(8000, payout.grossInterest, 1e-6);
        assertEquals(7520, payout.netInterest, 1e-6);
        Money.Fd odd = Money.fd(100_000, 8, 7, 0, false); // 2 quarters + 1 month
        assertEquals(100_000 * 0.08 * 7 / 12, odd.grossInterest, 1e-6);
    }

    @Test public void shares() {
        assertEquals(0.36, Money.brokerRate(50_000), 0);
        assertEquals(0.33, Money.brokerRate(50_001), 0);
        assertEquals(10, Money.commission(1000), 0);          // minimum Rs 10
        Money.Trade b = Money.buy(500, 200, false, 25);         // Rs 1,00,000
        assertEquals(330, b.commission, 1e-9);
        assertEquals(15, b.sebon, 1e-9);
        assertEquals(100_370, b.total, 1e-9);
        Money.Sale s = Money.sell(b.total, 600, 200, 25, 5);   // Rs 1,20,000
        assertEquals(396, s.sell.commission, 1e-9);
        assertEquals(18, s.sell.sebon, 1e-9);
        assertEquals(120_000 - 396 - 18 - 25, s.sell.total, 1e-9);
        assertEquals((s.sell.total - 100_370) * 0.05, s.cgt, 1e-9);
        Money.Trade ipo = Money.buy(100, 10, true, 25);
        assertEquals(1000, ipo.total, 0);
        Money.Sale loss = Money.sell(100_370, 400, 200, 25, 5);
        assertEquals(0, loss.cgt, 0);
    }

    @Test public void villageLending() {
        assertEquals(24, Money.annualPct(2, Money.Per.MONTH), 0);
        assertEquals(36.5, Money.annualPct(0.1, Money.Per.DAY), 1e-9);
        Money.Village v = Money.village(100_000, 3, Money.Per.MONTH, 24, 12, 10);
        assertEquals(36, v.annualPct, 0);
        assertEquals(3000, v.monthlyInterest, 1e-9);
        assertEquals(72_000, v.simpleInterest, 1e-9);
        assertEquals(100_000 * 1.36 * 1.36, v.compoundTotal, 1e-6);
        assertEquals(20_000, v.legalInterest, 1e-9);
        assertEquals(52_000, v.overLegal, 1e-9);
        assertFalse(v.interestOverPrincipal);
        assertEquals(Money.emi(100_000, 10, 24) * 24 - 100_000, v.bankInterest, 1e-6);
        assertEquals(50, Money.monthsToDouble(24), 1e-9);
        Money.Village long5 = Money.village(100_000, 5, Money.Per.MONTH, 36, 12, 10);
        assertTrue(long5.interestOverPrincipal);
        assertEquals(30_000, long5.legalInterest, 1e-9);
    }

    @Test public void land() {
        assertEquals(508.737, Measures.ROPANI * Measures.SQFT_M2, 0.001);
        assertEquals(6772.63, Measures.BIGHA * Measures.SQFT_M2, 0.01);
        assertEquals(Measures.ROPANI, 16 * Measures.AANA, 0);
        assertEquals(Measures.AANA, 4 * Measures.PAISA, 0);
        assertEquals(Measures.PAISA, 4 * Measures.DAM, 0);
        assertEquals(Measures.BIGHA, 20 * Measures.KATTHA, 0);
        assertEquals(Measures.KATTHA, 20 * Measures.DHUR, 0);
        double sq = Measures.ropaniToSqft(2, 5, 3, 1.5);
        assertArrayEquals(new double[]{2, 5, 3, 1.5}, Measures.sqftToRopani(sq), 1e-9);
        assertArrayEquals(new double[]{1, 7, 12.5}, Measures.sqftToBigha(Measures.bighaToSqft(1, 7, 12.5)), 1e-9);
    }

    @Test public void words() {
        assertEquals("एक लाख पच्चीस हजार", Nepali.wordsNe(125_000));
        assertEquals("दुई करोड तीन लाख चार हजार पाँच सय छ", Nepali.wordsNe(20_304_506));
        assertEquals("one crore twenty-three lakh forty-five thousand six hundred and seventy-eight", Nepali.wordsEn(12_345_678));
        assertEquals("Rupees one thousand and fifty paisa only", Nepali.rupeesEn(new BigDecimal("1000.50")));
        assertEquals("रुपैयाँ उनान्सय र पचास पैसा मात्र", Nepali.rupeesNe(new BigDecimal("99.50")));
        assertEquals("12,34,567.89", Nepali.group(1234567.891, 2));
        assertEquals("999", Nepali.group(999, 0));
        assertEquals("२०८३", Nepali.digits(2083));
        assertEquals("2083", Nepali.ascii("२०८३"));
    }
}
