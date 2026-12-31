package np.com.santoshkumaradhikari.budbridge;

import org.junit.Test;
import static org.junit.Assert.*;

public class EvidenceIntegrityTest {
    @Test public void wrongEchoCannotConfirmLatestRequest(){
        ControlLedger l=new ControlLedger();
        int old=l.request(Aap.C_LISTENING_MODE,Aap.MODE_ANC,0);
        int newer=l.request(Aap.C_LISTENING_MODE,Aap.MODE_TRANSPARENCY,0);
        assertFalse(l.pending(Aap.C_LISTENING_MODE,old));
        assertFalse(l.report(Aap.C_LISTENING_MODE,Aap.MODE_TRANSPARENCY,0));
        l.wrote(Aap.C_LISTENING_MODE,newer);
        assertFalse(l.report(Aap.C_LISTENING_MODE,Aap.MODE_ANC,0));
        assertTrue(l.pending(Aap.C_LISTENING_MODE,newer));
        assertTrue(l.timeout(Aap.C_LISTENING_MODE,newer));
        assertEquals(ControlLedger.Status.DIFFERENT,l.status(Aap.C_LISTENING_MODE));
        assertFalse(l.report(Aap.C_LISTENING_MODE,Aap.MODE_TRANSPARENCY,0));
    }
    @Test public void matchingReadbackAndOtherControlAreIndependent(){
        ControlLedger l=new ControlLedger();
        int t=l.request(Aap.C_HOLD_MODE,1,5);
        l.wrote(Aap.C_HOLD_MODE,t);
        assertFalse(l.report(Aap.C_HOLD_MODE,1,1));
        assertFalse(l.report(Aap.C_LISTENING_MODE,2,0));
        assertTrue(l.pending(Aap.C_HOLD_MODE,t));
        assertTrue(l.report(Aap.C_HOLD_MODE,1,5));
        assertEquals(ControlLedger.Status.MATCHED,l.status(Aap.C_HOLD_MODE));
        assertEquals(ControlLedger.Status.NOT_TOUCHED,l.status(Aap.C_LISTENING_MODE));
        l.clear(); assertEquals(ControlLedger.Status.NOT_TOUCHED,l.status(Aap.C_HOLD_MODE));
    }
    @Test public void unansweredOrFailedWritesDoNotBecomeConfirmed(){
        ControlLedger l=new ControlLedger();
        int a=l.request(Aap.C_CONVO,1,0);
        assertTrue(l.timeout(Aap.C_CONVO,a));
        assertEquals(ControlLedger.Status.NO_REPLY,l.status(Aap.C_CONVO));
        int b=l.request(Aap.C_CONVO,2,0);
        assertTrue(l.writeFailed(Aap.C_CONVO,b));
        assertEquals(ControlLedger.Status.WRITE_FAILED,l.status(Aap.C_CONVO));
    }
    @Test public void unknownAndMalformedReportsNotAccepted(){
        PodState s=new PodState();s.adaptiveLevel=25;s.caEnabled=0;s.holdLeft=1;s.holdRight=1;
        assertNull(Aap.apply(Aap.control(0x7f,1),s));
        assertNull(Aap.apply(Aap.control(Aap.C_ADAPTIVE_LEVEL,101),s));
        assertNull(Aap.apply(Aap.control(Aap.C_CONVO,3),s));
        assertNull(Aap.apply(Aap.control(Aap.C_HOLD_MODE,5,99),s));
        assertNull(Aap.apply(Aap.control(Aap.C_CYCLE,0xf0),s));
        assertNull(Aap.apply(Aap.control(Aap.C_ALLOW_OFF,0),s));
        assertNull(Aap.apply(Aap.hex("04 00 04 00 09 00 0D 02 00"),s));
        assertEquals(25,s.adaptiveLevel);assertEquals(0,s.caEnabled);assertEquals(1,s.holdLeft);assertEquals(1,s.holdRight);
    }
    @Test public void nearbyEvidenceNeverBecomesExactControl(){
        PodState s=new PodState(), b=new PodState();b.source=PodState.Source.BLE;b.left=70;
        FeatureEvidence.Entry[] r=FeatureEvidence.rows(s,b,false,true,true,true,true,true,null,-1,new ControlLedger(),true);
        assertEquals("Estimated",r[0].status);assertTrue(r[0].detail.contains("Unverified"));
        assertEquals("Awaiting data",r[4].status);assertEquals("Awaiting data",r[5].status);
    }
    @Test public void missingTimestampAndFutureBatteryNotDisplayed(){
        PodState s=new PodState(),b=new PodState();s.source=PodState.Source.AAP;s.left=77;
        assertEquals(-1,BatteryDisplay.choose(s,b,1000).left);
        s.batterySeen=2000;assertEquals(-1,BatteryDisplay.choose(s,b,1000).left);
        s.batterySeen=500;assertEquals(77,BatteryDisplay.choose(s,b,1000).left);
    }
    @Test public void requestedSettingOnlyReportedWhenMatched(){
        PodState s=new PodState();s.listeningMode=Aap.MODE_ANC;
        ControlLedger l=new ControlLedger();int id=l.request(Aap.C_LISTENING_MODE,Aap.MODE_TRANSPARENCY,0);
        FeatureEvidence.Entry[] r=FeatureEvidence.rows(s,s,false,true,true,true,true,true,null,-1,l,true);
        assertEquals("Pending",r[5].status);assertTrue(r[5].detail.contains("Noise cancellation"));
        l.timeout(Aap.C_LISTENING_MODE,id);
        assertEquals("Unconfirmed",FeatureEvidence.rows(s,s,false,true,true,true,true,true,null,-1,l,true)[5].status);
        assertEquals(Aap.MODE_ANC,s.listeningMode);
    }
}
