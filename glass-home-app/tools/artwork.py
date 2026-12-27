#!/usr/bin/env python3
"""Original Glass Home artwork. One set of shapes makes the app's drawables, Scenes.java and art.json (for previews).
Run from the project folder: python3 tools/artwork.py"""
import json, random
from pathlib import Path
RES=Path("app/src/main/res/drawable"); JAVA=Path("app/src/main/java/np/com/santoshkumaradhikari/glasshome/Scenes.java")
def disc(cx,cy,r): return f"M{cx-r},{cy}a{r},{r} 0 1,0 {2*r},0a{r},{r} 0 1,0 {-2*r},0Z"
def box(x,y,w,h,r): return f"M{x+r},{y}h{w-2*r}a{r},{r} 0 0,1 {r},{r}v{h-2*r}a{r},{r} 0 0,1 {-r},{r}h{-(w-2*r)}a{r},{r} 0 0,1 {-r},{-r}v{-(h-2*r)}a{r},{r} 0 0,1 {r},{-r}Z"
W="#FFFFFF"; INK="#1D2740"; SNOW="#FFF7EC"
CRIMSON,ROSE,GOLD,PINE,SKY,NAVY,PLUM,STONE,LEAF="#D3203F","#F0648C","#FFB52E","#0E8A6D","#2F8FE8","#26427E","#7A4BC2","#59657D","#6DBB45"
# each layer: (path, fill) or (path, None, stroke, width). 48 x 48, inside a full circle.
ICONS={
"phone":(PINE,[("M15.6,14.2l3.6,-1.5a1.6,1.6 0 0,1 2.1,0.9l1.6,4.1a1.6,1.6 0 0,1 -0.5,1.8l-2,1.6c1.500,3 3.700,5.200 6.700,6.700l1.600,-2a1.600,1.600 0 0,1 1.800,-0.500l4.100,1.600a1.600,1.600 0 0,1 0.900,2.100l-1.500,3.600a2.200,2.200 0 0,1 -2.300,1.300c-9,-1.200 -16.200,-8.400 -17.400,-17.400a2.200,2.200 0 0,1 1.300,-2.300Z",W)]),
"messages":(GOLD,[("M16,14h16a4,4 0 0,1 4,4v9a4,4 0 0,1 -4,4h-9l-6.500,5v-5h-0.500a4,4 0 0,1 -4,-4v-9a4,4 0 0,1 4,-4Z",W),(box(17,19,14,2.4,1.2),GOLD),(box(17,24,9,2.4,1.2),GOLD)]),
"contacts":(NAVY,[(disc(24,18.5,6),GOLD),("M12.500,35.500c1,-6.500 5.500,-9.500 11.500,-9.500s10.500,3 11.500,9.500a16.500,16.500 0 0,1 -23,0Z",W)]),
"camera":("#F6EFE3",[(disc(24,24,14),"#33415F"),(disc(24,24,10.5),SKY),(disc(24,24,6),INK),(disc(20.6,20.6,2.4),W),(disc(35.5,12.5,2.2),CRIMSON)]),
"gallery":("#8FD0F5",[(disc(32.5,15.5,4.2),GOLD),("M0,35.5L15,17.5l7.5,9.5l5,-5.5L48,36V48H0Z",NAVY),("M15,17.5l4.7,6l-3,-0.8l-2,2.3l-2.2,-2.2l-2.6,1.1Z",SNOW),("M0,34.5c9,-5 17,-4 24,-1.5s15,2 24,0.500V48H0Z",PINE)]),
"clock":(SNOW,[(disc(24,24,19),NAVY),("M24,24V12.500",None,W,2.6),("M24,24l8,5",None,W,2.6),("M24,24l-6.500,8.500",None,GOLD,1.6),(disc(24,24,2.3),GOLD)]),
"calendar":(W,[("M0,0h48v15.5h-48Z",CRIMSON)]),
"calculator":(STONE,[(box(13.5,11,21,26,4),W),(box(17,14.5,14,5.5,1.6),NAVY),(disc(19,25,1.8),STONE),(disc(24,25,1.8),STONE),(disc(29,25,1.8),GOLD),(disc(19,31.5,1.8),STONE),(disc(24,31.5,1.8),STONE),(disc(29,31.5,1.8),CRIMSON)]),
"files":(SKY,[("M12,17a2.500,2.500 0 0,1 2.500,-2.500h6l3,3.500h10a2.500,2.500 0 0,1 2.500,2.500v4H12Z","#CFE6FC"),(box(11,21.5,26,13.5,2.6),W)]),
"settings":("#E4E9F2",[(box(12,15,24,3,1.5),STONE),(box(12,22.5,24,3,1.5),STONE),(box(12,30,24,3,1.5),STONE),(disc(29.5,16.5,3.9),CRIMSON),(disc(18.5,24,3.9),NAVY),(disc(27,31.5,3.9),PINE)]),
"mail":(ROSE,[(box(11,15,26,18.5,3),W),("M12.500,17.500l11.500,8.500l11.500,-8.500",None,ROSE,2.4)]),
"browser":(PLUM,[(disc(24,24,13),W),("M24,11c-8,7.500 -8,18.500 0,26c8,-7.500 8,-18.500 0,-26M11,24h26",None,PLUM,2.2)]),
"music":(CRIMSON,[("M20,31.500V15.500l13,-3v16",None,W,2.8),(disc(17,31.7,3.9),W),(disc(30,28.9,3.9),W)]),
"weather":("#4AA7EE",[(disc(28.5,19,7),GOLD),("M16.500,34a6,6 0 0,1 -0.500,-12a7.500,7.500 0 0,1 14.200,1.800a5.200,5.200 0 0,1 0.300,10.200Z",W)]),
"recorder":(LEAF,[(box(20,11,8,16,4),W),("M15.500,23a8.500,8.500 0 0,0 17,0M24,31.500V36",None,W,2.6)]),
}
# scenery: sky colours from top to bottom, then ridges from far to near
def ridge(seed,base,rough,peaks):
    r=random.Random(seed); pts=[(0,base),(1000,base)]
    for x,h in peaks: pts.append((x,base-h))
    pts.sort()
    for step in range(5):
        out=[pts[0]]
        for a,b in zip(pts,pts[1:]):
            if b[0]-a[0]>14: out.append(((a[0]+b[0])/2,(a[1]+b[1])/2+r.uniform(-1,1)*rough*(b[0]-a[0])/100))
            out.append(b)
        pts=out
    return [int(round(v)) for p in pts for v in p]
FAR=ridge(4,560,9,[(120,60),(300,120),(430,215),(470,160),(520,250),(650,90),(840,150)])
MID=ridge(9,660,12,[(90,130),(260,60),(420,70),(610,120),(780,215),(930,110)])
LOW=ridge(15,770,9,[(160,110),(380,150),(560,60),(860,120)])
NEAR=ridge(23,880,6,[(60,60),(300,40),(620,110),(900,70)])
SCENES=[("Dawn",["#3A4C93","#A85C93","#F58F7C","#FFD3A0"],["#C9789B","#8A5490","#51407F","#2A2858"]),
        ("Rhododendron",["#7A1F4E","#CF3A5E","#F77A6A","#FFC79B"],["#D85870","#9C2F5C","#631F4F","#33143A"]),
        ("Lake",["#0D4A73","#15839B","#57BFB2","#CDEBC9"],["#3E9FA6","#1E7486","#125468","#0A3149"]),
        ("Night",["#080D22","#15204B","#2F3A78","#6A5C9E"],["#3D4580","#262F62","#171E45","#0A0F28"]),
        ("Nepal Red",["#5E0618","#B80F2E","#EA4150","#FFB49C"],["#C62A42","#8F1231","#3B1748","#0A1B4F"]),
        ("Himal Blue",["#06225E","#1449A8","#4C8FE0","#CFE6FA"],["#5C8FD0","#2A5CAB","#173E80","#0A2150"]),
        ("Marigold",["#7A3A08","#D07A10","#F8B63C","#FFE9B0"],["#D8902F","#A8611B","#713C18","#3A1D14"]),
        ("Forest",["#0B3B33","#1D7A55","#74BB7A","#E3F0BF"],["#4C9B70","#26704F","#154E3C","#0A2C27"])]
def main():
    RES.mkdir(parents=True,exist_ok=True)
    for name,(bg,layers) in ICONS.items():
        o=['<!-- Made by tools/artwork.py -->','<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="48dp" android:height="48dp" android:viewportWidth="48" android:viewportHeight="48">',
           f' <path android:fillColor="{bg}" android:pathData="M0,0h48v48h-48Z"/>']
        for l in layers:
            if l[1]: o.append(f' <path android:fillColor="{l[1]}" android:pathData="{l[0]}"/>')
            else: o.append(f' <path android:strokeColor="{l[2]}" android:strokeWidth="{l[3]}" android:strokeLineCap="round" android:strokeLineJoin="round" android:pathData="{l[0]}"/>')
        (RES/f"app_{name}.xml").write_text("\n".join(o+["</vector>",""]))
    hx=lambda c:"0xFF"+c[1:]
    arr=lambda a:"{"+",".join(map(str,a))+"}"
    JAVA.write_text("package np.com.santoshkumaradhikari.glasshome;\n\n/** Made by tools/artwork.py: original mountain scenery. Points are x,y pairs from 0 to 1000. */\nfinal class Scenes {\n"
      "    static final String[] NAMES={"+",".join(f'"{s[0]}"' for s in SCENES)+"};\n"
      "    static final int[][] SKY={"+",\n        ".join(arr(map(hx,s[1])) for s in SCENES)+"};\n"
      "    static final int[][] HILLS={"+",\n        ".join(arr(map(hx,s[2])) for s in SCENES)+"};\n"
      "    static final int[][] RIDGES={"+",\n        ".join(arr(r) for r in (FAR,MID,LOW,NEAR))+"};\n    private Scenes(){}\n}\n")
    Path("tools/art.json").write_text(json.dumps({"icons":ICONS,"scenes":SCENES,"ridges":[FAR,MID,LOW,NEAR]}))
if __name__=="__main__": main()
