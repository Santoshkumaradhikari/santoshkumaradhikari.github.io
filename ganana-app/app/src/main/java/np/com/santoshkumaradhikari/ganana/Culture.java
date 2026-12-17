package np.com.santoshkumaradhikari.ganana;

/** Culture content: festival guide, proverbs, words, Nepal facts, and the rules behind rashi and saait. */
final class Culture {
    private Culture() {}

    /** A festival in the guide. keys: festival keys in patro.txt for its main days (the first is used for "next"). */
    static final class Fest {
        final String id, en, ne, icon, who, story, food, greet; final String[] keys, days;
        Fest(String id, String icon, String en, String ne, String[] keys, String who, String story, String[] days, String food, String greet) {
            this.id = id; this.icon = icon; this.en = en; this.ne = ne; this.keys = keys; this.who = who; this.story = story; this.days = days; this.food = food; this.greet = greet;
        }
    }

    static String[] k(String... s) { return s; }

    static final Fest[] FESTS = {
            new Fest("dashain", "🪁", "Dashain", "बडा दशैं", k("ghatasthapana", "fulpati", "ashtami", "navami", "dashami", "kojagrat"),
                    "Celebrated by most Hindus across Nepal, and the longest national holiday of the year.",
                    "Fifteen days in Ashwin or Kartik honouring goddess Durga, who defeated the demon Mahishasura, and the victory of good over evil. Families come home from all over Nepal and abroad, and elders give tika and blessings.",
                    k("Ghatasthapana (day 1): a kalash is set up and barley and maize seeds are sown in sand to grow jamara.",
                            "Fulpati (day 7): sacred leaves and flowers are carried from Gorkha to Kathmandu.",
                            "Maha Ashtami and Navami (days 8–9): worship of Durga; tools and vehicles are blessed on Navami.",
                            "Vijaya Dashami (day 10): elders put red tika and jamara on younger relatives and give dakshina and blessings. Tika continues for several days.",
                            "Kojagrat Purnima (day 15): the full moon closes the festival; people stay awake to worship Laxmi."),
                    "Goat or buffalo meat, sel roti, achar, and sweets; kites and bamboo swings (linge ping) are part of the season.",
                    "विजया दशमीको हार्दिक मङ्गलमय शुभकामना! (Happy Vijaya Dashami)"),
            new Fest("tihar", "🪔", "Tihar (Deepawali)", "तिहार", k("kag", "kukur", "laxmi", "govardhan", "bhaitika"),
                    "Hindus across Nepal; the Newar community celebrates Mha Puja and its New Year (Nepal Sambat) at the same time.",
                    "The five-day festival of lights in Kartik. Each day honours a living being: crows, dogs, cows, oxen and finally brothers and sisters. Houses are lit with oil lamps and lights to welcome Laxmi, goddess of wealth.",
                    k("Kag Tihar: crows, the messengers, are fed.",
                            "Kukur Tihar: dogs get garlands, tika and good food.",
                            "Laxmi Puja: cows are worshipped in the morning; at night houses are lit and Laxmi is worshipped. Children go singing Bhailo.",
                            "Govardhan Puja and Mha Puja: oxen and Govardhan mountain are worshipped; Newars worship their own body (Mha Puja). Boys go singing Deusi.",
                            "Bhai Tika: sisters give brothers seven-coloured tika and garlands of makhamali flowers and pray for long life; brothers give gifts."),
                    "Sel roti, fruit, nuts, sweets; makhamali (globe amaranth) and marigold garlands.",
                    "शुभ दीपावली! (Happy Deepawali)"),
            new Fest("chhath", "🌅", "Chhath", "छठ पर्व", k("chhath", "nahaykhay", "kharna", "usha"),
                    "Mainly the Madhesh and Mithila communities, now celebrated across Nepal including Kathmandu.",
                    "Four days after Tihar devoted to the Sun god and Chhathi Maiya, for health, children and prosperity. Devotees, mostly women, fast without water and stand in rivers and ponds.",
                    k("Nahay Khay (day 1): a ritual bath and one pure meal.",
                            "Kharna (day 2): a day's fast ending with kheer (rice pudding) in the evening; then the strict fast begins.",
                            "Sandhya Arghya (day 3): offerings to the setting sun from the water's edge.",
                            "Usha Arghya (day 4): offerings to the rising sun; the fast ends."),
                    "Thekuwa (a sweet fried wheat cake), fruit, sugarcane and kasar offered in bamboo baskets.",
                    "छठ पर्वको शुभकामना!"),
            new Fest("teej", "💃", "Teej", "हरितालिका तीज", k("teej", "dar", "rishi"),
                    "Hindu women across Nepal.",
                    "A women's festival in Bhadra remembering Parvati, who fasted to marry Shiva. Married women pray for their husbands' long life and unmarried women for a good husband. Women dance and sing Teej songs about their lives, often in red saris.",
                    k("Dar Khane Din (eve): a rich feast (dar) with family and friends.",
                            "Teej: a strict fast, often without water; worship of Shiva at temples such as Pashupatinath; singing and dancing.",
                            "Rishi Panchami (two days later): a ritual bath and worship of the seven sages."),
                    "Dar: sweets, fruit, sel roti and many dishes eaten the night before the fast.",
                    "तीजको शुभकामना!"),
            new Fest("janai", "🧵", "Janai Purnima and Raksha Bandhan", "जनै पूर्णिमा, रक्षाबन्धन", k("janai"),
                    "Hindus across Nepal; Kwati Punhi for Newars.",
                    "On the full moon of Shrawan, men who wear the sacred thread (janai) change it, and everyone ties a yellow protective thread (rakshya) on the wrist from a priest. In the Terai, sisters tie rakhi on their brothers. Pilgrims go to Gosaikunda lake.",
                    k("A priest ties the rakshya thread and the janai is renewed after a bath.",
                            "Kwati, a soup of nine sprouted beans, is eaten for health in the monsoon."),
                    "Kwati (mixed sprouted bean soup).",
                    "जनै पूर्णिमा तथा रक्षाबन्धनको शुभकामना!"),
            new Fest("gaijatra", "🐄", "Gai Jatra", "गाईजात्रा", k("gaijatra"),
                    "Mainly the Newar community in the Kathmandu Valley; a holiday in the valley.",
                    "The day after Janai Purnima, families who lost a relative in the past year join a procession with a cow, or a child dressed as a cow, believed to guide the dead. King Pratap Malla is said to have added satire and humour to comfort his grieving queen, so the day is also known for comedy and social satire.",
                    k("Processions of cows and children in costume through the old cities.",
                            "Comedy shows and satire on politics and society."),
                    "Families give food to those in the procession.",
                    ""),
            new Fest("indrajatra", "🎭", "Indra Jatra", "इन्द्रजात्रा", k("indrajatra"),
                    "The Kathmandu Valley, especially Kathmandu city; a holiday in the valley.",
                    "An eight-day festival in Bhadra honouring Indra, the god of rain. A tall wooden pole (yosin) is raised at Hanuman Dhoka, masked dances such as Lakhe are performed, and the Living Goddess Kumari is pulled in her chariot through old Kathmandu.",
                    k("Raising of the yosin pole at Hanuman Dhoka.",
                            "Kumari Jatra: chariots of Kumari, Ganesh and Bhairav go round the city.",
                            "Masked dances (Lakhe, Pulu Kisi) and the display of Seto Bhairav's mask."),
                    "Samay baji (beaten rice with meat, beans and ginger) and rice beer at Seto Bhairav.",
                    ""),
            new Fest("maghe", "🍠", "Maghe Sankranti", "माघे संक्रान्ति", k("maghe"),
                    "All of Nepal; Maghi is the New Year of the Tharu community.",
                    "The first of Magh, when the sun moves north and the cold starts to ease. People bathe at holy river meeting points such as Devghat, and families eat warming foods. For Tharus, Maghi is the biggest festival and New Year.",
                    k("Holy baths at river confluences.", "Tharu Maghi: dances, feasts and family decisions for the year."),
                    "Til ko laddu (sesame balls), chaku (molasses), ghee, sweet potato and yam (tarul).",
                    "माघे संक्रान्तिको शुभकामना!"),
            new Fest("lhosar", "🏔️", "Lhosar", "ल्होसार", k("sonam", "tamu", "gyalpo"),
                    "Tamang, Gurung, Sherpa, Hyolmo, Bhote and other Himalayan communities.",
                    "Three different New Years: Tamu Lhosar of the Gurungs (Poush 15), Sonam Lhosar of the Tamangs (Magh, new moon) and Gyalpo Lhosar of the Sherpas and others (Falgun, new moon). Families visit monasteries, hang prayer flags and dance in traditional dress.",
                    k("Visits to gumbas and stupas such as Boudhanath and Swayambhunath.", "Prayer flags, cultural dances and family feasts."),
                    "Khapse (fried biscuits), meat dishes and local drinks.",
                    "ल्होसारको शुभकामना! (Tashi Delek)"),
            new Fest("shivaratri", "🔱", "Maha Shivaratri", "महाशिवरात्रि", k("shivaratri"),
                    "Hindus across Nepal and India; thousands of sadhus come to Pashupatinath.",
                    "The great night of Shiva in Falgun. Devotees fast and keep vigil, and huge crowds visit Pashupatinath. Bonfires are lit on the cold night, and it is also Nepal Army Day.",
                    k("Fasting and worship at Shiva temples.", "Bonfires through the night; children ask for money for the fire."),
                    "Fruit and fasting food.",
                    "महाशिवरात्रिको शुभकामना!"),
            new Fest("holi", "🎨", "Holi (Fagu Purnima)", "होली (फागु पूर्णिमा)", k("holihill", "holiterai", "chir"),
                    "Hindus across Nepal; the hills celebrate one day before the Terai.",
                    "The festival of colours on the full moon of Falgun, remembering how Prahlad was saved from the fire of Holika. A week before, a pole (chir) is raised at Basantapur, and it is burnt the night before Holi.",
                    k("Chir Thadyaune: the chir pole is raised in Kathmandu.", "Holika Dahan: bonfire the night before.", "Holi: colours (abir) and water are thrown in the streets."),
                    "Sweets, malpuwa and thandai in the Terai.",
                    "होलीको शुभकामना!"),
            new Fest("buddha", "☸️", "Buddha Jayanti", "बुद्ध जयन्ती", k("buddha"),
                    "Buddhists and many Hindus across Nepal.",
                    "The full moon of Baishakh marks the birth, enlightenment and death of Siddhartha Gautama, the Buddha, who was born in Lumbini, Nepal. Monasteries and stupas are decorated, and pilgrims go to Lumbini, Swayambhunath and Boudhanath.",
                    k("Prayers, butter lamps and processions at stupas.", "Charity and vegetarian food.", "Ubhauli: the Kirat festival of the season starts the same day."),
                    "Kheer and vegetarian meals.",
                    "बुद्ध जयन्तीको शुभकामना!"),
            new Fest("udhauli", "🥁", "Udhauli and Ubhauli (Sakela)", "उधौली, उभौली (साकेला)", k("dhanya", "buddha"),
                    "The Kirat community: Rai, Limbu, Yakkha and Sunuwar.",
                    "Ubhauli in Baishakh (upward migration) and Udhauli in Mangsir (downward migration) mark the seasons of farming and of birds and animals moving up and down the hills. Families worship nature and their ancestors and dance the Sakela or Chandi dance in a circle.",
                    k("Worship of nature and ancestors at the household shrine (sakewa).", "The Sakela / Chandi circle dance to the beat of drums and cymbals."),
                    "Rice, pork and local drinks.",
                    "उधौलीको शुभकामना!"),
            new Fest("janmashtami", "🪈", "Krishna Janmashtami", "श्रीकृष्ण जन्माष्टमी", k("janmashtami"),
                    "Hindus across Nepal.",
                    "The birthday of Lord Krishna in Bhadra. Devotees fast and gather at Krishna Mandir in Patan through the night singing hymns.",
                    k("Fasting until midnight, Krishna's hour of birth.", "Night-long singing at Patan Krishna Mandir."),
                    "Fruit, milk sweets and butter.",
                    "श्रीकृष्ण जन्माष्टमीको शुभकामना!"),
            new Fest("basanta", "📚", "Basanta Panchami (Saraswati Puja)", "बसन्त पञ्चमी", k("basanta"),
                    "Hindus, especially students; a holiday for schools.",
                    "The arrival of spring in Magh, devoted to Saraswati, goddess of learning. Students worship books and pens, and small children write their first letters (akshyarambha). It is an auspicious day for weddings.",
                    k("Worship of Saraswati at temples such as Neel Saraswati.", "Children's first lessons on slates or on the temple walls."),
                    "Fruit and sweets offered to Saraswati.",
                    ""),
            new Fest("newyear", "🎆", "Nepali New Year", "नयाँ वर्ष", k("newyear", "bisket"),
                    "All of Nepal, on Baishakh 1.",
                    "The Bikram Sambat year begins on the first of Baishakh, in mid-April. In Bhaktapur it coincides with Bisket Jatra, when a tall pole (lingo) is raised and lowered and chariots of Bhairav and Bhadrakali are pulled through the city.",
                    k("New Year greetings, family outings and concerts.", "Bisket Jatra in Bhaktapur: the lingo is raised and chariots fight a tug of war."),
                    "Family feasts.",
                    "नयाँ वर्षको शुभकामना!"),
            new Fest("eid", "🌙", "Eid", "इद", k("eidfitr", "eidadha"),
                    "Nepal's Muslim community; both Eids are public holidays.",
                    "Eid al-Fitr ends the fasting month of Ramadan; Eid al-Adha (Bakar Eid) remembers Ibrahim's devotion. Families pray at mosques such as the Jame Masjid in Kathmandu, give charity, and share food. Dates follow the sighting of the moon, so they can shift by a day.",
                    k("Eid prayers at mosques in the morning.", "Charity (zakat al-fitr) and visits to family and friends."),
                    "Sewai (sweet vermicelli) and biryani.",
                    "ईद मुबारक! (Eid Mubarak)"),
            new Fest("christmas", "🎄", "Christmas", "क्रिसमस", k("christmas"),
                    "Nepal's Christian community; a public holiday for them.",
                    "The birth of Jesus Christ, on 25 December (Poush 9–10). Churches hold services and carols, and streets in Kathmandu are decorated.",
                    k("Church services and carols.", "Family meals and gifts."),
                    "Cakes and family meals.",
                    "क्रिसमसको शुभकामना! (Merry Christmas)"),
            new Fest("parents", "👪", "Mother's and Father's Day", "आमाको मुख, बुबाको मुख", k("matatirtha", "kushe"),
                    "Hindus across Nepal.",
                    "On Mata Tirtha Aunsi (Baishakh) children visit their mothers with gifts and sweets — 'seeing the mother's face'. Those whose mother has died bathe at Mata Tirtha. On Kushe Aunsi (Bhadra) the same is done for fathers, at Gokarna for those who have lost them.",
                    k("Children bring sweets and gifts and touch their parents' feet.", "Pilgrimage to Mata Tirtha and Gokarneshwar."),
                    "Sweets and fruit.",
                    ""),
            new Fest("yomari", "🥟", "Yomari Punhi", "योमरी पुन्ही", k("dhanya"),
                    "The Newar community, on Mangsir full moon (the same day as Udhauli).",
                    "A harvest festival after the rice is gathered. Families make yomari, steamed rice-flour dumplings filled with chaku or khuwa, and offer them to the gods of the harvest.",
                    k("Making and offering yomari.", "Children go house to house singing for yomari."),
                    "Yomari with chaku (molasses) or khuwa (milk solids).",
                    ""),
    };

    static Fest fest(String id) { for (Fest f : FESTS) if (f.id.equals(id)) return f; return FESTS[0]; }

    /** Nepali proverbs (ukhan) with their meaning. */
    static final String[][] UKHAN = {
            {"एक हातले ताली बज्दैन।", "One hand can't clap: a quarrel or a success always takes two."},
            {"नाच्न नजान्ने आँगन टेढो।", "Bad at dancing, blames the crooked courtyard: blaming others for one's own failings."},
            {"थोपा थोपा मिलेर सागर बन्छ।", "Drop by drop an ocean forms: small savings and efforts add up."},
            {"धैर्यको फल मीठो हुन्छ।", "Patience bears sweet fruit."},
            {"बाँदरको हातमा नारिवल।", "A coconut in a monkey's hand: something valuable with someone who can't use it."},
            {"आफू भलो त जगत भलो।", "Be good yourself and the world will be good to you."},
            {"जसको लाठी उसैको भैंसी।", "Whoever holds the stick owns the buffalo: might makes right."},
            {"दूधले जलेको मोहीले पनि फुकेर खान्छ।", "Burned by milk, one blows even on buttermilk: once bitten, twice shy."},
            {"हुने बिरुवाको चिल्लो पात।", "A promising plant has glossy leaves: talent shows early."},
            {"मुखमा राम राम, बगलीमा छुरा।", "Ram's name on the lips, a knife in the pocket: a hypocrite."},
            {"कुकुरको पुच्छर बाह्र वर्ष ढुङ्ग्रोमा राखे पनि बाङ्गाको बाङ्गै।", "A dog's tail stays crooked even after twelve years in a pipe: habits don't change easily."},
            {"जहाँ इच्छा, त्यहाँ उपाय।", "Where there's a will, there's a way."},
            {"भोकलाई के मीठो, निद्रालाई के ओछ्यान।", "Hunger needs no tasty food, sleep needs no bed."},
            {"सानो मुख, ठूलो कुरा।", "A small mouth with big talk: boasting beyond one's place."},
            {"उत्तानो परेर थुक्दा आफ्नै मुखमा पर्छ।", "Spit lying on your back and it lands on your face: harming others harms yourself."},
            {"एक कान, दुई कान, मैदान।", "One ear, two ears, then the whole field: a secret soon spreads."},
            {"कागले कान लग्यो भन्दैमा कागको पछि दौडनु हुँदैन।", "Don't chase the crow because someone says it took your ear: check before believing."},
            {"खाने मुखलाई जुँगाले छेक्दैन।", "A moustache doesn't stop a hungry mouth: the determined find a way."},
            {"घाँटी हेरी हाड निल्नु।", "Look at your throat before swallowing a bone: act within your means."},
            {"धेरै जोगी मठ बिग्रिन्छ।", "Too many hermits ruin the monastery: too many cooks spoil the broth."},
            {"दियो मुनि अँध्यारो।", "Darkness under the lamp: what is nearest is often missed."},
            {"नहुनु मामा भन्दा कानो मामा जाती।", "A one-eyed uncle is better than no uncle: something is better than nothing."},
            {"बोल्नेको पीठो बिक्छ, नबोल्नेको चामल पनि बिक्दैन।", "The talker sells even flour; the silent one can't sell rice: speak up."},
            {"मरेको हात्ती पनि सवा लाखको।", "Even a dead elephant is worth a lakh and a quarter: true value lasts."},
            {"आफ्नो आङको भैंसी नदेख्ने, अर्काको आङको जुम्रा देख्ने।", "Misses the buffalo on his own back, spots the louse on another's: blind to one's own faults."},
            {"बूढी मरीको चिन्ता छैन, काल पल्किन्छ भन्ने चिन्ता।", "The worry is not that the old woman died, but that death has got into the habit: fear the precedent."},
            {"अक्कल ठूलो कि भैंसी ठूलो?", "Which is bigger, wisdom or a buffalo? Brains beat size."},
            {"जुन थालमा खायो, त्यसैमा प्वाल पार्‍यो।", "Made a hole in the plate he ate from: ingratitude."},
            {"हात्तीका देखाउने दाँत अर्कै, चपाउने दाँत अर्कै।", "An elephant's teeth for show differ from those for chewing: saying one thing, doing another."},
            {"साँढेको जुधाइ, बाछाको मिचाइ।", "Bulls fight, calves get trampled: the weak suffer in the quarrels of the strong."},
            {"घर फुटे गँवार लुट्छ।", "When the family splits, outsiders plunder: unity protects."},
            {"आगो नबली धुवाँ आउँदैन।", "No smoke without fire."},
            {"आधा भरिएको गाग्री छचल्किन्छ।", "A half-filled pot splashes: those who know little make the most noise."},
            {"सित्तैमा पाए कपाल खौरेर लगाउने।", "Would shave his head to wear something free: greed for anything free."},
            {"गर्नेलाई भन्दा देख्नेलाई लाज।", "The onlooker feels more shame than the doer."},
            {"आँखा चिम्लेर दूध खाने बिरालो।", "The cat drinks milk with its eyes shut, thinking no one sees: fooling oneself."},
    };

    /** Word of the day: {word, romanised, meaning}. */
    static final String[][] WORDS = {
            {"आशा", "asha", "hope"}, {"धैर्य", "dhairya", "patience"}, {"कृतज्ञता", "kritagyata", "gratitude"}, {"मित्रता", "mitrata", "friendship"},
            {"परिश्रम", "parishram", "hard work"}, {"सद्भाव", "sadbhav", "goodwill, harmony"}, {"उज्यालो", "ujyalo", "light, brightness"}, {"हिमाल", "himal", "snow mountain"},
            {"चौतारी", "chautari", "a stone resting platform under shady trees by a trail"}, {"दोबाटो", "dobato", "a fork in the road"}, {"पँधेरो", "pandhero", "village water spout"},
            {"मायालु", "mayalu", "loving; a beloved"}, {"सम्झना", "samjhana", "memory, remembrance"}, {"सपना", "sapana", "dream"}, {"न्यानो", "nyano", "warm, cosy"},
            {"जूनकिरी", "junkiri", "firefly"}, {"इन्द्रेणी", "indreni", "rainbow"}, {"बादल", "badal", "cloud"}, {"लालीगुराँस", "laligurans", "rhododendron, the national flower"},
            {"डाँफे", "danphe", "Himalayan monal, the national bird"}, {"मादल", "madal", "the two-headed hand drum"}, {"सारङ्गी", "sarangi", "the Nepali bowed fiddle"},
            {"रोपाइँ", "ropain", "rice planting, done together in Asar"}, {"मेला", "mela", "fair"}, {"जात्रा", "jatra", "a chariot or street festival"}, {"पाहुना", "pahuna", "guest"},
            {"टीका", "tika", "the mark of blessing on the forehead"}, {"जमरा", "jamara", "barley shoots grown for Dashain"}, {"गुन्द्रुक", "gundruk", "fermented dried greens"},
            {"ढिँडो", "dhindo", "thick porridge of millet, maize or buckwheat flour"}, {"चिउरा", "chiura", "beaten rice"}, {"बतास", "batas", "wind, breeze"}, {"झरी", "jhari", "steady monsoon rain"},
            {"खुसी", "khusi", "happiness"}, {"विश्वास", "biswas", "trust, belief"}, {"साथी", "sathi", "friend"}, {"घाम", "gham", "sunshine"}, {"गाउँ", "gaun", "village"},
            {"भञ्ज्याङ", "bhanjyang", "mountain pass"}, {"दौरा सुरुवाल", "daura suruwal", "the traditional men's dress"}, {"ढाका", "dhaka", "hand-woven patterned cloth, as in the dhaka topi"},
    };

    /** Short Nepal facts, shown one a day and in the facts screen. */
    static final String[] DID_YOU_KNOW = {
            "Nepal's flag is the only national flag in the world that is not a rectangle: two stacked pennants with a moon and a sun.",
            "Eight of the world's fourteen peaks above 8,000 m are in Nepal, including Everest (Sagarmatha), 8,848.86 m.",
            "Lumbini in Nepal is the birthplace of Siddhartha Gautama, the Buddha, and a UNESCO World Heritage Site.",
            "Nepal's time is 5 hours 45 minutes ahead of UTC, one of the few time zones offset by 45 minutes.",
            "The Kathmandu Valley has seven monument zones on the UNESCO World Heritage list, among them Pashupatinath, Swayambhunath and Boudhanath.",
            "Nepal's lowest point, Kechana Kalan in Jhapa, is about 59 m above sea level: the land rises over 8,700 m within about 200 km.",
            "The Bikram Sambat calendar used in Nepal is about 56 years and 8 months ahead of the AD calendar.",
            "Rara, in Mugu, is Nepal's largest lake; Shey Phoksundo in Dolpa is its deepest.",
            "The 2021 census counted 124 languages spoken as mother tongues in Nepal.",
            "Nepal Sambat, the Newar lunar calendar, begins its new year on the day of Mha Puja during Tihar.",
            "Chitwan National Park, Nepal's first national park (1973), is home to one-horned rhinos and Bengal tigers.",
            "Nepal is divided into 7 provinces, 77 districts and 753 local levels.",
            "The national anthem 'सयौं थुँगा फूलका हामी' was written by Byakul Maila and set to music by Ambar Gurung.",
            "Volleyball was declared Nepal's national sport in 2017.",
            "The Kumari of Kathmandu is a young girl worshipped as a living goddess until she reaches puberty.",
            "Nepal's Constitution, promulgated on 3 Ashwin 2072 (20 September 2015), made the country a federal democratic republic.",
    };

    // ---------- Nepal facts ----------
    static final String[][] PROVINCES = {
            {"Koshi", "कोशी", "Biratnagar", "14"}, {"Madhesh", "मधेश", "Janakpur", "8"}, {"Bagmati", "बागमती", "Hetauda", "13"}, {"Gandaki", "गण्डकी", "Pokhara", "11"},
            {"Lumbini", "लुम्बिनी", "Deukhuri (Dang)", "12"}, {"Karnali", "कर्णाली", "Birendranagar", "10"}, {"Sudurpashchim", "सुदूरपश्चिम", "Godawari (Kailali)", "9"},
    };
    static final String[][] SYMBOLS = {
            {"Flag", "Two crimson pennants with a blue border; a white moon above and a white sun below."},
            {"Anthem", "सयौं थुँगा फूलका हामी — words by Byakul Maila (Pradeep Kumar Rai), music by Ambar Gurung, adopted 2007."},
            {"Flower", "Lali Gurans (rhododendron)."}, {"Bird", "Danphe (Himalayan monal)."}, {"Animal", "Cow."}, {"Colour", "Crimson (simrik)."},
            {"Sport", "Volleyball (since 2017)."}, {"Currency", "Nepalese rupee (Rs, NPR), issued by Nepal Rastra Bank."},
            {"Coat of arms", "Everest, green hills, the yellow Terai, Nepal's map, joined hands and the motto जननी जन्मभूमिश्च स्वर्गादपि गरीयसी (Mother and motherland are greater than heaven)."},
    };
    static final String[][] PEAKS = {
            {"Everest (Sagarmatha)", "8,848.86 m"}, {"Kangchenjunga", "8,586 m"}, {"Lhotse", "8,516 m"}, {"Makalu", "8,485 m"},
            {"Cho Oyu", "8,188 m"}, {"Dhaulagiri I", "8,167 m"}, {"Manaslu", "8,163 m"}, {"Annapurna I", "8,091 m"},
    };
    static final String[][] HERITAGE = {
            {"Kathmandu Valley (1979)", "Seven monument zones: the Durbar Squares of Kathmandu, Patan and Bhaktapur, Swayambhunath, Boudhanath, Pashupatinath and Changu Narayan."},
            {"Sagarmatha National Park (1979)", "Everest and the Khumbu region of the Sherpa people."},
            {"Chitwan National Park (1984)", "Subtropical forest and grassland with one-horned rhinos, tigers and gharial crocodiles."},
            {"Lumbini (1997)", "The birthplace of the Buddha, with the Ashoka pillar and Maya Devi temple."},
    };
    static final String[][] NUMBERS = {
            {"Area", "147,516 km²"}, {"Population (2021 census)", "29,164,578"}, {"Capital", "Kathmandu"}, {"Provinces · districts", "7 · 77"},
            {"Local levels", "753: 6 metropolitan cities, 11 sub-metropolitan cities, 276 municipalities, 460 rural municipalities"},
            {"Mother tongues (2021)", "124; the largest are Nepali, Maithili, Bhojpuri, Tharu and Tamang"}, {"Caste and ethnic groups (2021)", "142"},
            {"Highest point", "Sagarmatha (Everest), 8,848.86 m"}, {"Lowest point", "Kechana Kalan, Jhapa, about 59 m"}, {"Time zone", "UTC + 5:45"},
            {"Longest river", "Karnali"}, {"Largest lake", "Rara (Mugu)"}, {"Republic since", "15 Jestha 2065 (28 May 2008)"}, {"Constitution", "3 Ashwin 2072 (20 September 2015)"},
    };

    // ---------- Rashi and saait ----------
    /** Traditional name letters (namakshar) for each rashi, from Mesha. */
    static final String[] NAMAKSHAR = {
            "चु चे चो ला ली लु ले लो अ", "इ उ ए ओ वा वी वु वे वो", "का की कु घ ङ छ के को हा", "ही हु हे हो डा डी डु डे डो",
            "मा मी मु मे मो टा टी टु टे", "टो पा पी पु ष ण ठ पे पो", "रा री रु रे रो ता ती तु ते", "तो ना नी नु ने नो या यी यु",
            "ये यो भा भी भु धा फा ढा भे", "भो जा जी खी खु खे खो गा गी", "गु गे गो सा सी सु से सो दा", "दी दु थ झ ञ दे दो चा ची",
    };
    static final String[] RASHI_ICON = {"♈", "♉", "♊", "♋", "♌", "♍", "♎", "♏", "♐", "♑", "♒", "♓"};

    /** Chandra bal: the moon's house counted from the birth rashi (1–12) is good in houses 1, 3, 6, 7, 10 and 11. */
    static int house(int birthRashi, int moonRashi) { return ((moonRashi - birthRashi) % 12 + 12) % 12 + 1; }
    static boolean chandraBal(int house) { return house == 1 || house == 3 || house == 6 || house == 7 || house == 10 || house == 11; }

    static final String[] HOUSE_NOTE = {
            "", "Moon in your own rashi: traditionally good for starting things.", "2nd house: traditionally mixed; mind spending.", "3rd house: traditionally favourable for effort and travel.",
            "4th house: traditionally weak; rest and home matters.", "5th house: traditionally weak for new ventures.", "6th house: traditionally favourable against obstacles and rivals.",
            "7th house: traditionally favourable for partnerships and meetings.", "8th house (ashtam chandra): traditionally avoided for important work.", "9th house: traditionally mixed.",
            "10th house: traditionally favourable for work and duty.", "11th house: traditionally favourable for gains.", "12th house: traditionally weak; expenses and rest.",
    };

    /** Rashi of a name by its first syllable; -1 if not found. */
    static int rashiOfName(String name) {
        String key = syllable(name.trim());
        if (key.isEmpty()) return -1;
        for (int r = 0; r < 12; r++) for (String t : NAMAKSHAR[r].split(" ")) if (syllable(t).equals(key)) return r;
        return -1;
    }

    /**
     * First syllable in the form namakshar charts use: a bare consonant counts as consonant + ā, and short and long
     * vowels are not told apart (ि = ी, ू = ु, ै = े, ौ = ो; आ = अ, ई = इ, ऊ = उ, ऐ = ए, औ = ओ).
     */
    static String syllable(String s) {
        if (s.isEmpty()) return "";
        char c = s.charAt(0);
        String vowels = "अआइईउऊएऐओऔ", folded = "अअइइउउएएओओ";
        int v = vowels.indexOf(c);
        if (v >= 0) return String.valueOf(folded.charAt(v));
        if (c < 'क' || c > 'ह') return "";
        char m = s.length() > 1 ? s.charAt(1) : 0;
        String signs = "ािीुूेैोौ", fold = "ाीीुुेेोो";
        int k = signs.indexOf(m);
        return c + (k >= 0 ? String.valueOf(fold.charAt(k)) : "ा");
    }
}
