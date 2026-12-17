package np.com.santoshkumaradhikari.ganana;

import static org.junit.Assert.*;

import org.junit.Test;

/** New 0.2.0 calculations, checked against hand-worked examples from the sources each rate cites. */
public class EverydayTest {
    static final double E = 0.005;

    @Test public void incomeTaxSlabs() {
        // IRD example as reported: Rs 60 lakh taxable -> Rs 12,45,000 (with the 1 % band).
        assertEquals(1_245_000, Money.incomeTax(6_000_000, false, false).total, E);
        assertEquals(10_000, Money.incomeTax(1_000_000, false, false).total, E);
        assertEquals(0, Money.incomeTax(1_000_000, true, false).total, E);           // SSF member: no 1 % SST
        assertEquals(60_000, Money.incomeTax(1_500_000, false, false).total, E);
        assertEquals(260_000, Money.incomeTax(2_500_000, false, false).total, E);
        assertEquals(665_000, Money.incomeTax(4_000_000, false, false).total, E);
        assertEquals(54_000, Money.incomeTax(1_500_000, false, true).total, E);       // 10 % rebate
        assertEquals(29, Money.incomeTax(4_000_001, false, false).marginalPct, E);
        assertEquals(500_000, Money.retirementDeduction(900_000, 3_000_000), E);
        assertEquals(400_000, Money.retirementDeduction(900_000, 1_200_000), E);
    }

    @Test public void neaBill() {
        assertEquals(295, Money.nea(0, 45).subtotal, E);   // worked example: 60 + 65 + 120 + 50
        assertEquals(30, Money.nea(0, 20).total, E);       // 5 A, 20 units: service charge only
        assertEquals(116.5, Money.nea(0, 21).total, E);    // first 20 at Rs 3 once over 20
        assertEquals(835, Money.nea(0, 100).subtotal, E);
        Money.Bill b = Money.nea(1, 180);                  // 15 A: 80+65+160+475+760 = 1540, service 125
        assertEquals(1540, b.energy, E);
        assertEquals(125, b.service, E);
        assertEquals(2.85, b.vat, E);                      // 1% × 30 × Rs 9.50
        assertEquals(61.75, Money.nea(1, 180, true).vat, E); // earlier 5% × (130 × 9.50)
        assertEquals(0, Money.nea(1, 150).vat, E);
        assertEquals(0.095, Money.nea(1, 151).vat, 1e-9);
        assertEquals(9.50, Money.nea(1, 250).vat, E);
        assertEquals(9.61, Money.nea(1, 251).vat, E);
        assertEquals(0, Money.nea(2, 50).vat, E);
    }

    @Test public void savings() {
        assertEquals(12_000, Money.savingsFv(0, 1000, 0, 12), E);
        double fv = Money.savingsFv(0, 1000, 12, 12);      // annuity due at 1 %/month: 1000 * 12.6825 * 1.01
        assertEquals(12_809.33, fv, 0.01);
        assertEquals(1000, Money.savingsNeeded(fv, 0, 12, 12), 0.01);
        assertEquals(13_000, Money.savingsFv(1000, 1000, 1e-12, 12), E);
        assertEquals(1000, Money.savingsNeeded(13_000, 1000, 1e-12, 12), E);
        double monthlyBalance = 4000;
        for (int i = 0; i < 24; i++) monthlyBalance = (monthlyBalance + 500) * 0.99;
        assertEquals(monthlyBalance, Money.savingsFv(4000, 500, -12, 24), E);
        assertEquals(500, Money.savingsNeeded(monthlyBalance, 4000, -12, 24), E);
        assertEquals(2000, Money.emi(24_000, 1e-12, 12), E);
    }

    @Test public void bonusAndDividend() {
        assertEquals(500, Money.bonusAdjusted(600, 20), E);
        assertEquals(233.333, Money.rightAdjusted(300, 50, 100), 0.001);
        Money.Dividend d = Money.dividend(100, 10, 10, 100, 5);
        assertEquals(1000, d.cash, E);
        assertEquals(50, d.cashTax, E);
        assertEquals(10, d.bonusShares, E);
        assertEquals(50, d.bonusTax, E);
        assertEquals(900, d.netCash, E);
        assertEquals(1.05263, Money.cashToCoverBonusTax(20, 5), 0.0001); // the "1.05264 %" cash seen in notices
    }

    @Test public void body() {
        assertEquals(23.875, Everyday.bmi(65, 165), 0.001);
        assertEquals("Increased risk", Everyday.bmiAsian(23.9));
        assertEquals("Healthy weight", Everyday.bmiWho(23.9));
        assertEquals(1536.25, Everyday.bmr(65, 165, 30, true), 0.001); // 650 + 1031.25 - 150 + 5
    }

    @Test public void grades() {
        assertEquals("A+", Everyday.GRADE[Everyday.grade(90)]);
        assertEquals("A", Everyday.GRADE[Everyday.grade(89.99)]);
        assertEquals("D", Everyday.GRADE[Everyday.grade(35)]);
        assertEquals(-1, Everyday.grade(34.9));
        assertEquals(3.4, Everyday.gpa(new double[]{85, 75}, new double[]{4, 4}), E);
        assertTrue(Double.isNaN(Everyday.gpa(new double[]{85, 30}, new double[]{4, 4})));
        assertEquals(280, Everyday.dueDays(28));
        assertEquals(282, Everyday.dueDays(30));
    }
}
