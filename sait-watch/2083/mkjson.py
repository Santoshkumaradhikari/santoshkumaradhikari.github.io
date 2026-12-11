import json, sys
sys.path.insert(0,'.')
from data import WD, DAYS, DASHAIN
# printed weekday disagrees with the calendar (checked with the Patro engine): keep the official date, warn
WARN = {("bibaha",3,14):1,("bibaha",3,15):2,("bratabandha",12,4):1,("bratabandha",10,21):1,("bratabandha",10,23):3,("pasni",10,25):3}
y = {"status":"ok","checked":"2026-12-11",
     "files":["https://npns.gov.np/pages/moments-9","https://npns.gov.np/"],
     "note":"Typed by hand from the NPNS 2083 muhurta tables and the Dashain 2083 saait notice. Each date's printed weekday was compared with the calendar; 'warn' lists the six dates where they disagree.",
     "warn":[]}
for k,v in WD.items():
    y[k] = sorted({(m,d) for m,d,w in v})
    y[k] = [list(x) for x in y[k]]
    for m,d,w in v:
        if (k,m,d) in WARN: y["warn"].append({"kind":k,"m":m,"d":d,"listed":w})
for k,v in DAYS.items():
    y[k] = [[m,d] for m in sorted(v) for d in v[m]]
y["dashain"] = [{"m":m,"d":d,"ne":ne,"time_ne":tn,"en":en,"time_en":te} for m,d,w,ne,tn,en,te in DASHAIN]
y["dashain"][0]["note_ne"] = "यो दिन चित्रा नक्षत्र र वैधृति योग परेकाले घटस्थापना गर्नुअघि यिनको शान्ति गरी घटस्थापना गर्नु शास्त्रसम्मत देखिन्छ।"
y["dashain"][0]["note_en"] = "This day has Chitra nakshatra and Vaidhriti yoga, so the committee advises a shanti (peace) puja for them before ghatasthapana."
y["dashain_note_ne"] = "सामान्यतया देवीको प्रसाद लगाउन साइतको आवश्यकता पर्दैन।"
y["dashain_note_en"] = "Usually no saait is needed to receive the goddess's prasad (tika)."
assert len(y["warn"])==6, y["warn"]
out = {"source":"Nepal Panchang Nirnayak Bikas Samiti, Government of Nepal (npns.gov.np)",
 "source_url":"https://npns.gov.np/pages/moments-9",
 "note":"Saait (muhurta) dates from the official NPNS list, typed and checked by hand. Dates are Bikram Sambat [month, day]. Kinds: bibaha (wedding), bratabandha, pasni (annaprashan), nwagi (navanna), grihapravesh, jag (griharambha, laying a foundation), muthi (dhanyachhedan), dokan (opening a shop), agni and rudri (days that suit a havan or a rudri puja), dashain (Dashain saait times).",
 "years":{"2083":y}}
s = json.dumps(out, ensure_ascii=False, separators=(",",":"))
s = s.replace('],"', '],\n"').replace('},"20', '},\n"20')
open(sys.argv[1],'w').write(s+"\n")
print({k:len(v) for k,v in y.items() if isinstance(v,list)})
