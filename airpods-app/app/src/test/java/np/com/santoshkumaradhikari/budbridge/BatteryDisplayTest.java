package np.com.santoshkumaradhikari.budbridge;
import org.junit.Test;
import static org.junit.Assert.*;
public class BatteryDisplayTest {
    @Test public void nearbyRemainsSeparateWhileControlPending() {
        PodState control = new PodState(); control.aapConnected = true; control.address = "paired";
        PodState ble = new PodState(); ble.source = PodState.Source.BLE; ble.left = 80; ble.batterySeen = 1000;
        PodState shown = BatteryDisplay.choose(control, ble, 1100);
        assertEquals(-1, shown.left); assertEquals("paired",shown.address); assertTrue(shown.aapConnected);
        assertEquals(-1, control.left);
        assertEquals(-1, BatteryDisplay.choose(control, ble, 50000).left);
        control.left = 77; control.batterySeen = 1200; control.source = PodState.Source.AAP;
        assertEquals(77, BatteryDisplay.choose(control, ble, 1300).left);
    }
    @Test public void invalidNoiseReportDoesNotChangeState() {
        PodState s = new PodState(); s.listeningMode = Aap.MODE_ANC;
        assertNull(Aap.apply(Aap.control(Aap.C_LISTENING_MODE, 99, 0), s));
        assertEquals(Aap.MODE_ANC, s.listeningMode);
    }
}
