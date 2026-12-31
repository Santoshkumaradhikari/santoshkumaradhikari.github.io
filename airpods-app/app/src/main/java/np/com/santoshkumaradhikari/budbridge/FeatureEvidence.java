package np.com.santoshkumaradhikari.budbridge;

/** Plain Java presentation policy. Do not equate capability, reported state and proven action. */
final class FeatureEvidence {
    static final class Entry {
        final String name,status,detail;
        Entry(String n,String s,String d){name=n;status=s;detail=d;}
    }
    private static Entry row(String n,String s,String d){return new Entry(n,s,d);}
    static boolean level(int v){return v>=0&&v<=100;}
    private static String battery(int v,boolean charge){return level(v)?v+"%"+(charge?" charging":""):"not reported";}
    private static String status(boolean demo,boolean present,boolean verified){
        return demo?"Simulated":verified?(present?"Reported":"Awaiting data"):"Needs connection";
    }
    private static String controlStatus(boolean demo,boolean present,boolean verified,ControlLedger l,int id){
        if(demo||!verified)return status(demo,present,verified);
        switch(l.status(id)){
            case WAITING:return "Pending";
            case MATCHED:return "Readback matched";
            case DIFFERENT:return "Different value";
            case NO_REPLY:return "Unconfirmed";
            case WRITE_FAILED:return "Write failed";
            default:return status(false,present,true);
        }
    }
    private static String mode(int v){
        switch(v){case Aap.MODE_OFF:return "Off";case Aap.MODE_ANC:return "Noise cancellation";case Aap.MODE_TRANSPARENCY:return "Transparency";case Aap.MODE_ADAPTIVE:return "Adaptive";default:return "not reported";}
    }
    private static String hold(int v){return v==Aap.HOLD_NOISE?"Noise Control":v==Aap.HOLD_ASSISTANT?"Assistant":"not reported";}
    static Entry[] rows(PodState s,boolean demo,boolean control,boolean scan,boolean phone,boolean autoEar,boolean popup,String lastPopup){
        return rows(s,s,demo,control,scan,phone,autoEar,popup,lastPopup,-1,new ControlLedger(),false);
    }
    static Entry[] rows(PodState s,PodState b,boolean demo,boolean control,boolean scan,boolean phone,
                        boolean autoEar,boolean popup,String lastPopup,long popupAge,ControlLedger ledger,boolean headEnabled){
        boolean battery=(b.source!=PodState.Source.NONE)&&(level(b.left)||level(b.right)||level(b.caseLevel));
        String batterySource=demo?"Simulation":b.source==PodState.Source.AAP&&control?"Control report":b.source==PodState.Source.BLE?(b.ours?"Matched nearby estimate":"Unverified nearby estimate"):"No current source";
        String popupStatus=demo?"Simulated":!popup?"Off":!scan?"Needs permission":lastPopup==null?"Not seen":lastPopup.equals("notifications unavailable")?"Alert blocked":lastPopup.contains("requested")||lastPopup.contains("queued")?"Requested":lastPopup.contains("posted")?"Posted":"Card displayed";
        return new Entry[]{
            row("Battery: left, right, case",demo?"Simulated":battery?(b.source==PodState.Source.BLE?"Estimated":control?"Reported":"Last reported"):scan?"Awaiting data":"Needs permission",
                batterySource+" · Left "+battery(b.left,b.leftCharging)+" · Right "+battery(b.right,b.rightCharging)+" · Case "+battery(b.caseLevel,b.caseCharging)+(b.caseStale?" (last seen).":".")+" Values are earbud estimates."),
            row("Case-open pop-up",popupStatus,lastPopup==null||demo?"Waiting for a real case broadcast; the in-app test checks only the display.":"Last case alert: "+lastPopup+(popupAge>=0?" ("+popupAge+"s ago)":"")+". Posted does not prove Android showed a banner."),
            row("Ear detection and auto pause/play",demo?"Simulated":!autoEar?"Off":s.confirmedEarReport&&control?"Sensor reported":"Not verified",
                "Left "+(s.confirmedEarReport?(s.leftInEar?"in ear":"out of ear"):"unknown")+", right "+(s.confirmedEarReport?(s.rightInEar?"in ear":"out of ear"):"unknown")+". Media response requires an actual playback test."),
            row("Model detection",demo?"Simulated":s.model!=Models.UNKNOWN_MODEL&&!s.model.name.startsWith("Apple audio (")?"Identified":"Unknown","Model: "+s.model.name+". Nearby identification is not ownership."),
            row("1-point battery reports",status(demo,s.exactBattery&&(level(s.left)||level(s.right)||level(s.caseLevel)),control),"Individual percentage points from the earbuds, when available; not a ±1% accuracy guarantee."),
            row("Noise control",controlStatus(demo,s.listeningMode>=Aap.MODE_OFF&&s.listeningMode<=Aap.MODE_ADAPTIVE,control,ledger,Aap.C_LISTENING_MODE),
                "Reported mode: "+mode(s.listeningMode)+ledger.detail(Aap.C_LISTENING_MODE)+". Other modes must be tested separately."),
            row("Conversational Awareness",controlStatus(demo,s.caEnabled>=0||s.caVolumeLevel>=1,control,ledger,Aap.C_CONVO),
                "Setting: "+(s.caEnabled==1?"On":s.caEnabled==0?"Off":"not reported")+ledger.detail(Aap.C_CONVO)+". Speech-triggered volume change needs opt-in and a real playback test."),
            row("Adaptive Audio level",controlStatus(demo,level(s.adaptiveLevel),control,ledger,Aap.C_ADAPTIVE_LEVEL),"Reported level: "+(level(s.adaptiveLevel)?s.adaptiveLevel+"%":"not reported")+ledger.detail(Aap.C_ADAPTIVE_LEVEL)+"."),
            row("Press and hold: left and right",controlStatus(demo,Aap.validHold(s.holdLeft)&&Aap.validHold(s.holdRight),control,ledger,Aap.C_HOLD_MODE),
                "Left "+hold(s.holdLeft)+" · right "+hold(s.holdRight)+ledger.detail(Aap.C_HOLD_MODE)+" · mode cycle"+ledger.detail(Aap.C_CYCLE)+". Test each stem."),
            row("Head gestures for calls",demo?"Simulated":!control?"Needs connection":!phone?"Needs permission":!headEnabled?"Off":s.confirmedHeadReport?"Motion reported":"Not verified",
                "Motion samples are not proof of successful call handling. Test only with consent and compatible earbuds."),
            row("Rename",demo?"Simulated":control?"Can request":"Needs connection","Request a rename; confirm the name after disconnect and reconnect in Bluetooth settings."),
            row("Firmware and serial number",status(demo,s.firmware!=null&&!s.firmware.isEmpty()&&s.serial!=null&&!s.serial.isEmpty(),control),"Firmware: "+(s.firmware==null?"not reported":s.firmware)+". Serial "+(s.serial==null?"not reported":"received (hidden here)")+". No firmware updates."),
            row("Battery in Android Bluetooth settings","Not in app","Android system Bluetooth UI is outside BudBridge’s control. Use the app widget and notification."),
            row("Hearing aid, transparency tuning, loud sound reduction","Not in app","Require supported Apple setup and hardware. Do not spoof device identity or imitate medical hearing features."),
            row("Head-tracked spatial audio","Not in app","Motion data is not spatial rendering. BudBridge does not implement it."),
            row("Find My and case sound","Not in app","Requires Apple's supported Find My service; no locator is implemented."),
            row("Automatic switching across Apple devices","Not in app","Apple account/device integration is unavailable in this app. Switch manually."),
            row("Firmware updates","Not in app","Use a supported Apple device or Apple Authorised Service Provider.")
        };
    }
}
