package np.com.santoshkumaradhikari.budbridge;
import static org.junit.Assert.*;
import org.junit.Test;
public class LiveBatteryTest {
    static PodState aap(long t) {
        PodState s=new PodState();s.source=PodState.Source.AAP;s.aapConnected=true;s.address="paired";
        s.left=77;s.right=81;s.caseLevel=40;s.batterySeen=s.leftSeen=s.rightSeen=s.caseSeen=t;return s;
    }
    static PodState ble(long t) {
        PodState s=new PodState();s.source=PodState.Source.BLE;s.ours=true;s.address="paired";
        s.left=80;s.right=80;s.caseLevel=50;s.batterySeen=s.leftSeen=s.rightSeen=s.caseSeen=t;return s;
    }
    @Test public void moreRecentChargingChangeWins() {
        PodState a=aap(1000), b=ble(3000); b.leftCharging=true;
        PodState d=BatteryDisplay.choose(a,b,3500);
        assertEquals(80,d.left);assertTrue(d.leftCharging);assertTrue(d.leftEstimated);
        assertEquals(81,d.right);assertFalse(d.rightEstimated);assertEquals(77,a.left);
    }
    @Test public void recentFineGradePreferredOverCoarse() {
        PodState d=BatteryDisplay.choose(aap(1000),ble(1100),1200);
        assertEquals(77,d.left);assertFalse(d.leftEstimated);
    }
    @Test public void staleFineGradeReplacedByFreshOwnedEstimate() {
        PodState d=BatteryDisplay.choose(aap(1000),ble(60_000),61_000);
        assertEquals(80,d.left);assertTrue(d.leftEstimated);assertFalse(d.leftRecent);
    }
    @Test public void unrelatedAndFutureBroadcastRejected() {
        PodState b=ble(60000);b.address="other";b.leftCharging=true;
        assertFalse(BatteryDisplay.choose(aap(1000),b,61000).leftCharging);
        b.address="paired";assertEquals(77,BatteryDisplay.choose(aap(1000),b,2000).left);
        b.ours=false;assertEquals(77,BatteryDisplay.choose(aap(1000),b,61000).left);
    }
    @Test public void partialReportsCannotRefreshOldSlots() {
        PodState a=aap(1000);a.rightSeen=a.batterySeen=60000;a.leftCharging=true;a.caseCharging=true;
        PodState d=BatteryDisplay.choose(a,new PodState(),61000);
        assertTrue(d.leftRecent);assertFalse(d.leftCharging);assertFalse(d.rightRecent);
        assertTrue(d.caseRecent);assertFalse(d.caseCharging);
        d=BatteryDisplay.choose(a,new PodState(),601000);assertEquals(-1,d.left);assertEquals(-1,d.caseLevel);assertEquals(81,d.right);
    }
    @Test public void zeroIsValidAndMissingIsNotZero() {
        PodState a=aap(1000);a.left=0;a.right=-1;
        assertEquals(0,BatteryDisplay.choose(a,new PodState(),1200).left);
        assertEquals(-1,BatteryDisplay.choose(a,new PodState(),1200).right);
    }
    @Test public void staleCaseBroadcastNeverRevivesCharge() {
        PodState a=aap(1000),b=ble(60000);b.caseStale=true;b.caseCharging=true;
        PodState d=BatteryDisplay.choose(a,b,61000);assertTrue(d.caseRecent);assertFalse(d.caseCharging);assertEquals(40,d.caseLevel);
    }
    @Test public void pendingSocketDoesNotBorrowUnknownNearby() {
        PodState a=new PodState();a.address="paired";a.aapConnected=true; PodState b=ble(1000);b.ours=false;
        assertEquals(-1,BatteryDisplay.choose(a,b,1200).left);
    }
    @Test public void intervalsBoundedAndFastFirstRetry(){
        assertEquals(350,LiveCadence.reconnectDelay(0));assertEquals(120000,LiveCadence.reconnectDelay(999));
        assertEquals(10000,LiveCadence.refreshInterval(true,0));assertEquals(30000,LiveCadence.refreshInterval(false,0));
        assertEquals(120000,LiveCadence.refreshInterval(false,999));
    }
    @Test public void changeOnlyFromTwoValidRecentReports(){
        assertEquals(-2,BatteryDisplay.delta(81,79,1000,3000));
        assertEquals(3,BatteryDisplay.delta(81,84,1000,3000));
        assertEquals(PodState.UNKNOWN_DELTA,BatteryDisplay.delta(-1,0,1000,3000));
        assertEquals(PodState.UNKNOWN_DELTA,BatteryDisplay.delta(81,79,1000,601000));
        PodState a=aap(1000);a.leftDelta=-2;assertTrue(BatteryDisplay.direction(a).contains("Left -2 pts"));
        a.leftEstimated=true;assertFalse(BatteryDisplay.direction(a).contains("-2"));
    }
    @Test public void displayedAgeIsMonotonic(){
        assertEquals("No report",BatteryDisplay.age(1000,999));assertEquals("Just received",BatteryDisplay.age(1000,2000));
        assertEquals("15s ago",BatteryDisplay.age(1000,16000));assertEquals("2m ago",BatteryDisplay.age(1000,121000));
    }
    @Test public void silentControlRequiresBothAgeAndUnansweredRefreshes(){
        assertFalse(LiveCadence.silent(179999,2));assertFalse(LiveCadence.silent(180000,1));
        assertTrue(LiveCadence.silent(180000,2));
    }
    @Test public void multipleBondedDevicesRequireSelection(){
        java.util.Map<String,Integer> devices=new java.util.LinkedHashMap<>();devices.put("a",1);devices.put("b",2);
        assertNull(LiveCadence.choose(devices,null,null));
        assertEquals(Integer.valueOf(2),LiveCadence.choose(devices,"b","a"));
        assertNull(LiveCadence.choose(devices,"unconnected","a"));
        assertEquals(Integer.valueOf(1),LiveCadence.choose(devices,null,"a"));
        devices.remove("a");assertEquals(Integer.valueOf(2),LiveCadence.choose(devices,null,null));
    }
}
