package np.com.santoshkumaradhikari.budbridge;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;
public class GuidedTest {
    private static byte[] join(byte[]... all){java.io.ByteArrayOutputStream o=new java.io.ByteArrayOutputStream();for(byte[] b:all)o.write(b,0,b.length);return o.toByteArray();}
    private static NextStep step(int row,PodState s,NextStep.Facts f,boolean ear,boolean phone,boolean head){
        FeatureEvidence.Entry[] r=FeatureEvidence.rows(s,s,f.demo,f.control,true,phone,ear,true,null,-1,new ControlLedger(),head);
        return NextStep.of(row,r[row],s,s,f);
    }
    private static NextStep.Facts control(){NextStep.Facts f=new NextStep.Facts();f.control=true;return f;}
    @Test public void partialBatteryReportKeepsTheOtherEarbud(){
        PodState s=new PodState();
        Aap.apply(Aap.packet(Aap.OP_BATTERY,3,4,1,82,2,1,2,1,78,2,1,8,1,50,2,1),s);
        Aap.Event e=Aap.apply(Aap.packet(Aap.OP_BATTERY,1,2,1,77,2,1),s);
        assertEquals(2,e.components);assertEquals(82,s.left);assertEquals(77,s.right);assertEquals(50,s.caseLevel);
    }
    @Test public void disconnectedEarbudIsNamedAsSuch(){
        PodState s=new PodState();s.source=PodState.Source.AAP;
        Aap.apply(Aap.packet(Aap.OP_BATTERY,3,4,1,0,4,1,2,1,78,2,1,8,1,0,4,1),s);
        assertEquals(-1,s.left);assertTrue(s.leftAway);assertFalse(s.rightAway);
        NextStep.Facts f=control();f.lastLeft=80;f.lastLeftAge=180;
        NextStep n=step(0,s,f,true,true,true);
        assertEquals("Reported",n.status);assertTrue(n.detail,n.detail.contains("Left not connected (was 80%, 3 min ago)"));assertTrue(n.detail.contains("Right 78%"));
    }
    @Test public void oldPartIsDropped(){
        PodState s=new PodState();s.left=80;s.leftSeen=1000;s.right=70;s.rightSeen=ReadingPolicy.CONTROL_TTL_MS;
        ReadingPolicy.ageParts(s,1000+ReadingPolicy.CONTROL_TTL_MS);assertEquals(-1,s.left);assertEquals(70,s.right);
    }
    @Test public void joinedReportsAreAllRead(){
        byte[] bat=Aap.packet(Aap.OP_BATTERY,1,4,1,60,2,1),ear=Aap.packet(Aap.OP_EAR,0,1),a=Aap.control(Aap.C_HOLD_MODE,1,5),b=Aap.listeningMode(3);
        List<byte[]> l=Aap.split(join(bat,ear,a,b));assertEquals(4,l.size());
        assertArrayEquals(bat,l.get(0));assertArrayEquals(ear,l.get(1));assertArrayEquals(a,l.get(2));assertArrayEquals(b,l.get(3));
        assertEquals(1,Aap.split(a).size());assertEquals(1,Aap.split(new byte[]{1,2,3}).size());
        assertEquals(1,Aap.split(join(a,new byte[]{9,9})).size());
    }
    @Test public void onlyOurOwnBroadcastFillsGaps(){
        PodState s=new PodState();s.source=PodState.Source.AAP;s.right=78;s.batterySeen=1000;
        PodState n=new PodState();n.source=PodState.Source.BLE;n.left=80;n.right=70;n.caseLevel=50;n.batterySeen=1100;
        assertEquals(-1,BatteryDisplay.choose(s,n,1200).left);
        n.ours=true;PodState d=BatteryDisplay.choose(s,n,1200);
        assertEquals(80,d.left);assertTrue(d.leftEstimated);assertEquals(78,d.right);assertFalse(d.rightEstimated);assertEquals(50,d.caseLevel);assertEquals(-1,s.left);
        assertEquals(-1,BatteryDisplay.choose(s,n,1100+ReadingPolicy.BLE_TTL_MS).left);
    }
    @Test public void everyWaitingRowSaysWhatToDo(){
        PodState s=new PodState();s.source=PodState.Source.AAP;NextStep.Facts f=control();
        assertEquals("Take one out",step(2,s,f,true,true,true).status);
        assertEquals(NextStep.TURN_ON_EAR,step(2,s,f,false,true,true).action);
        assertEquals(NextStep.HOLD,step(8,s,f,true,true,true).action);
        assertEquals("Tap to allow",step(9,s,f,true,false,true).status);
        assertEquals(NextStep.GESTURES,step(9,s,f,true,false,true).action);
        assertEquals("Nothing heard",step(1,s,f,true,true,true).status);
        f.adverts=5;assertEquals("Try it",step(1,s,f,true,true,true).status);
        f.caseAdverts=f.ownAdverts=2;assertEquals("Ready",step(1,s,f,true,true,true).status);
        assertEquals("Android limit",step(12,s,f,true,true,true).status);
        for(int i=13;i<18;i++){NextStep n=step(i,s,f,true,true,true);assertEquals("Apple only",n.status);assertEquals(NextStep.NONE,n.action);}
    }
    @Test public void leftOrRightIsNotGuessed(){
        PodState s=new PodState();s.source=PodState.Source.AAP;s.confirmedEarReport=true;s.leftInEar=true;
        assertTrue(step(2,s,control(),true,true,true).detail.startsWith("One earbud in, one out"));
        s.primaryKnown=true;assertTrue(step(2,s,control(),true,true,true).detail.startsWith("Left in ear, right out"));
    }
    @Test public void packetLogKeepsNoPrivateContent(){
        PacketLog l=new PacketLog();l.add(Aap.hex(Sim.SAMPLES[4][1]),true);l.add(Aap.packet(Aap.OP_KEYS,1,1,0,16,0,1,2,3),true);l.add(Aap.control(Aap.C_HOLD_MODE,7,7),false);l.add(Aap.rename("Secret"),true);
        String t=l.toString();assertFalse(t.contains("41 69 72"));assertFalse(t.contains("53 65 63"));assertTrue(t.contains("setting 16: seen 1, understood 0, last 16 07 07"));
        assertEquals(1,l.seen(Aap.C_HOLD_MODE));assertEquals(0,l.seenOp(Aap.OP_EAR));l.clear();assertEquals("none\n",l.toString());
    }
    @Test public void keyRequestFallbackUsesKnownForm(){assertEquals("04 00 04 00 30 00 05 00",Aap.toHex(Aap.requestKeysCombined()));}
}
