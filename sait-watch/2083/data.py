# Transcribed from the NPNS 2083 muhurta pages (images sent by the user). (month, day, weekday 0=Sun..6=Sat)
Su,Mo,Tu,We,Th,Fr,Sa = range(7)
B,J,A,S,BH,AS,K,MG,P,MA,F,C = range(1,13)
WD = {
 "bibaha": [(B,7,Mo),(B,8,Tu),(B,22,Tu),(B,23,We),(B,24,Th),(B,25,Fr),(B,30,We),(B,31,Th),
            (A,9,Tu),(A,13,Sa),(A,14,Mo),(A,15,Tu),(A,17,We),(A,18,Th),(A,23,Tu),
            (MG,9,We),(MG,10,Th),(MG,16,We),(MG,17,Th),(MG,19,Sa),(MG,24,Th),(MG,25,Fr),(MG,26,Sa),
            (MA,4,Mo),(MA,12,Tu),(MA,15,Fr),(MA,19,Tu),(MA,20,We),(MA,27,We),
            (F,3,Mo),(F,4,Tu),(F,11,Tu),(F,12,We),(F,15,Sa),(F,16,Su),(F,17,Mo),(F,18,Tu),(F,20,Th),(F,25,Tu),(F,26,We),(F,30,Su)],
 "bratabandha": [(B,20,Su),(B,21,Mo),(B,23,We),(A,10,We),(C,3,We),(C,4,Mo),(C,10,We),(C,25,Th),(C,28,Su),
                 (MA,25,Mo),(MA,21,Mo),(MA,23,We),(F,10,Mo),(F,13,Th),(F,26,We)],
 "pasni": [(B,7,Mo),(B,10,Th),(B,21,Mo),(J,4,Mo),(J,7,Th),(J,22,Fr),(A,3,We),(A,10,We),(A,17,We),(A,18,Th),
           (S,4,Mo),(S,8,Fr),(S,15,Fr),(S,18,Mo),(S,20,We),(BH,1,Mo),(BH,3,We),(BH,10,We),(BH,29,Mo),
           (AS,5,Mo),(AS,26,Mo),(K,13,Fr),(K,30,Mo),(MG,10,Th),(MG,17,Th),(P,1,We),(P,15,We),(MA,15,Fr),(MA,25,We),
           (F,7,Fr),(F,13,Th),(F,26,We),(C,3,We),(C,10,We),(C,18,Th),(C,25,Th)],
 "nwagi": [(MG,6,Su),(MG,10,Th),(MG,20,Su)],
 "grihapravesh": [(B,31,Th),(F,20,Th)],
 "muthi": [(BH,28,Su),(AS,2,Fr),(AS,5,Mo),(K,26,Th),(K,29,Su),(MG,3,Th),(MG,10,Th)],
 "jag": [(B,21,Mo),(MG,5,Sa),(MG,9,We),(MG,10,Th),(P,1,We),(P,4,Sa),(P,11,Sa),(F,7,Fr),(F,13,Th)],
 "dokan": [(B,7,Mo),(B,21,Mo),(B,25,Fr),(B,31,Th),(A,10,We),(A,13,Sa),(A,18,Th),
           (BH,1,Mo),(BH,4,Th),(BH,14,Su),(BH,16,Tu),(BH,19,Fr),(BH,28,Su),(BH,29,Mo),(AS,1,Th),(AS,5,Mo),
           (K,15,Su),(K,16,Mo),(K,19,Th),(K,29,Su),(MG,5,Sa),(MG,6,Su),(MG,9,We),(MG,10,Th),(MG,13,Su),(MG,17,Th),(MG,19,Sa),(MG,26,Sa),
           (P,4,Sa),(P,11,Sa),(P,15,We),(P,25,Sa),(MA,9,Sa),(MA,14,Th),(MA,29,Fr),(F,7,Fr),(F,13,Th),(F,20,Th),(F,26,We),
           (C,4,Th),(C,10,We),(C,18,Th),(C,25,Th),(C,28,Su),(C,29,Mo)],
}
# day lists without weekdays
DAYS = {
 "agni": {B:[1,3,6,8,11,13,15,17,19,20,22,23,25,28,30], J:[1], A:[3,5,8,10,12,14,16,18,20,22,24,27], S:[28,30],
          BH:[1,3,5,8,9,11,13,14,16,18,20,21,23,25,28,30], AS:[1,3,4,6,8,10,25], K:[15,17,19,27,29],
          MG:[1,3,5,6,8,10,12,14,15,17,19,21,24,26,28], P:[1,3,6,8,10,13,15,17,19,21,24,28,30],
          MA:[2,3,5,7,9,10,12,14,16,18,20,22,24,26,28], F:[1,3,5,7,10,12,14,17,19,20,22,23,26,28,30],
          C:[2,3,5,7,9,11,13,14,16,18,20,22,25,27,28,30]},
 "rudri": {B:[1,2,6,9,10,12,15,16,17,19,22,23,24,25,27,30,31], J:[1], A:[5,6,7,9,12,13,14,16,17,20,21,22,24,26,27,28], S:[29],
           BH:[1,2,3,5,8,9,10,11,13,16,17,19,22,23,24,28,31], AS:[1,2,4,7,8,9], K:[16,19,28,29,30],
           MG:[2,5,6,7,9,12,13,14,15,18,19,20,25,28,29], P:[1,3,6,7,8,12,13,14,16,19,20,21,25,29,30],
           MA:[1,3,5,6,7,9,12,13,14,16,19,20,21,25,28,29], F:[1,3,6,7,8,9,12,13,14,16,19,20,21,22,26,29,30],
           C:[1,5,6,7,9,12,13,14,16,19,20,21,25,28,29,30]},
}
# Dashain 2083 saait notice (dated 2083/06/20): (month, day, weekday, what, time)
DASHAIN = [(AS,25,Su,"नवरात्रारम्भ, घटस्थापना","बिहान ११:४७","Navaratri begins, Ghatasthapana","11:47 am"),
 (AS,26,Mo,"झण्डा फेर्ने (पश्चिम मोहडा)","बिहान १०:७","Flag changing (facing west)","10:07 am"),
 (AS,29,Th,"श्री पचलीभैरव यात्रा","","Pachali Bhairav Jatra",""),
 (AS,31,Sa,"फूलपाती, श्री तुलजाभवानी यात्रा","बिहान ७:३७","Phulpati, Tulja Bhawani Jatra","7:37 am"),
 (AS,31,Sa,"स्थिरासन","बिहान १०:३९","Sthirasan","10:39 am"),
 (K,1,Su,"महाष्टमी, कालरात्रि","","Maha Ashtami, Kalaratri",""),
 (K,3,Tu,"महानवमी","","Maha Navami",""),
 (K,4,We,"विजया दशमी, देवी विसर्जन","बिहान ८:४९","Vijaya Dashami, Devi Visarjan","8:49 am"),
 (K,4,We,"टीका (पश्चिम मोहडा, टीका लगाइमाग्ने पश्चिम फर्किने)","बिहान १०:२६","Tika (face west; the one receiving tika faces west)","10:26 am"),
 (K,4,We,"श्री तुलजाभवानी यात्रा","बिहान १०:५१","Tulja Bhawani Jatra","10:51 am"),
 (K,4,We,"स्थिरासन","दिउँसो ११:५२","Sthirasan","11:52 am"),
 (K,4,We,"खड्गयात्रा","","Khadga Jatra",""),
 (K,8,Su,"अखिलबलिपूर्ति, कोजाग्रतपूजा","","Akhil Bali Purti, Kojagrat Puja","")]
