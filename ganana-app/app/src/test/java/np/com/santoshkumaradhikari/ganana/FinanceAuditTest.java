package np.com.santoshkumaradhikari.ganana;

import static org.junit.Assert.*;
import org.junit.BeforeClass;
import org.junit.Test;

public class FinanceAuditTest {
    @BeforeClass public static void load() throws Exception { CatalogTest.load(); }
    @Test public void cannotRankInvalidRemittanceQuotes() {
        assertNotNull(CatalogTest.run("remit", "send", 50, "fa", 50, "fb", 60, "fc", -1).error);
        Calc.Out o = CatalogTest.run("remit", "send", 1000, "fa", 1000, "fb", -1);
        assertEquals("Best: service C", o.heroLabel);
        assertEquals("Rs 36,200.00", o.heroBig);
    }
    @Test public void feesCannotConsumeTheWholePrincipal() {
        assertNotNull(CatalogTest.run("apr", "loan", 100000, "fees", 100000).error);
        assertNotNull(CatalogTest.run("ratesolver", "loan", 100, "months", 12, "pay", 10000).error);
        assertEquals(0, CalcFinance.rateFor(100, 10, 10), 0);
    }
    @Test public void goalsAndPaidDayInputsDoNotProduceImpossibleResults() {
        assertEquals("Rs 0.00", CatalogTest.run("commission", "goal", 20000, "base", 25000).get("Sales needed for your goal"));
        assertNotNull(CatalogTest.run("salaryconv", "days", 5, "off", 260).error);
        assertEquals("Rs 10,40,000.00", CatalogTest.run("salaryconv", "amt", 500, "per", 0, "days", 5, "hours", 8).heroBig);
    }
    @Test public void retirementMeasuresFullyFundedStartOfMonthWithdrawals() {
        Calc.Out o = CatalogTest.run("retire", "age", 60, "rage", 61, "life", 62, "saved", 1000, "monthly", 0,
                "ret", 0, "infl", 0, "need", 800);
        assertEquals("Short by", o.heroLabel);
        assertEquals("Rs 8,600.00", o.heroBig);
        assertEquals("about 0 y 1 m (1 months)", o.get("Money lasts"));
    }
}
