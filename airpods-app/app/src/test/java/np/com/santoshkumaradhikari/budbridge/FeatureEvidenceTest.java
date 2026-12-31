package np.com.santoshkumaradhikari.budbridge;

import org.junit.Test;
import static org.junit.Assert.*;

public class FeatureEvidenceTest {
    @Test public void connectionWithoutReportDoesNotProveAnyControl() {
        PodState s = new PodState(); s.aapConnected = true; s.left = 60; s.source=PodState.Source.BLE;
        FeatureEvidence.Entry[] r = FeatureEvidence.rows(s,false,false,true,false,true,true,null);
        assertEquals("Estimated",r[0].status);
        assertEquals("Not seen",r[1].status);
        assertEquals("Needs connection",r[4].status);
        assertEquals("Needs connection",r[5].status);
        assertEquals("Needs connection",r[10].status);
    }
    @Test public void onlyNamedEvidenceIsReported() {
        PodState s = new PodState(); s.left=87; s.source=PodState.Source.AAP; s.exactBattery=true; s.listeningMode=Aap.MODE_ANC; s.firmware="1";
        FeatureEvidence.Entry[] r = FeatureEvidence.rows(s,false,true,true,false,true,true,"case notification posted");
        assertEquals("Posted",r[1].status);
        assertEquals("Reported",r[4].status);
        assertEquals("Reported",r[5].status);
        assertEquals("Awaiting data",r[6].status);
        assertEquals("Needs permission",r[9].status);
        assertEquals("Can request",r[10].status);
        assertEquals("Awaiting data",r[11].status);
    }
    @Test public void simulatorAndUnsupportedRowsAreUnambiguous() {
        FeatureEvidence.Entry[] r = FeatureEvidence.rows(new PodState(),true,true,false,false,false,false,"case overlay");
        for (int i=0; i<12; ++i) assertEquals("Simulated",r[i].status);
        for (int i=12; i<18; ++i) assertEquals("Not in app",r[i].status);
    }
    @Test public void aStaleCaseIsNotReportedAsCurrent() {
        PodState s=new PodState(); s.caseLevel=20; s.caseStale=true;
        assertTrue(FeatureEvidence.rows(s,false,false,true,false,false,true,null)[0].detail.contains("last seen"));
        assertEquals("Alert blocked",FeatureEvidence.rows(s,false,false,true,false,false,true,"notifications unavailable")[1].status);
        assertEquals("Requested",FeatureEvidence.rows(s,false,false,true,false,false,true,"lock-screen alert requested")[1].status);
    }
}
