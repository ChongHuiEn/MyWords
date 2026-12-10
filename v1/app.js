// MyWords v17 interface: the little you, Talk/Type, Quick say, Emergency (up to 5 contacts), settings drawer.
// Screens follow MyWords_UIUX_v17. All sentence making, speech and contacts go through services.js -> Java.
(() => {
/* ================= words shown on screen (EN / BM / 中文) ================= */
const T={
en:{meetH:["Hi, I'm the little you.","Say a few words. I'll finish the sentence.","Need help? One tap.","Now make me look like you."],meetP:["When words get stuck, I help you say what you mean.","Talk or type, even mixed English, BM and Chinese. Then I say it out loud for you.","Press Emergency and I call your main person straight away. Nothing else to press.","You can change this any time from the menu."],demoWords:["Boboi","birthday","call"],callingWho:n=>`Calling ${n}…`,meet:["Hi! I'm the little you.","When words get stuck, talk or type a few. I'll turn them into a full sentence and say it for you.","First, make me look like you!"],thatsMe:"That's me!",skin:"Skin",hairL:"Hair",colour:"Colour",glassesL:"Glasses",hairs:["Short","Long","Bun","Tudung","A little"],no:"No",yes:"Yes",changeLook:"Change how I look",skip:"Skip",ofN:(a,b)=>`${a} of ${b}`,next:"Next",getStarted:"Get started",haveAccount:"I already have an account",replay:"Show the introduction again",
 i1h:"The words are still there. They just get stuck.",i1p:"After a stroke, many people know exactly what they mean but can't find the words. MyWords helps you say it.",
 i2h:"A few words become a full sentence.",i2p:"Talk or type what you can, even mixed English, BM and Chinese. Pick the sentence you mean and MyWords says it out loud.",i2w2:"birthday",i2w3:"call",i2s:"I want to call Boboi to say happy birthday.",
 i3h:"Help is one tap away.",i3p:"The red Emergency button calls the person you trust most. It works without internet.",hello:"Hi, <b>Mei</b>",online:"Online",homeTitle:"What do you want to say?",homeSub:"Talk or type a few words. Short is fine.",
 talk:"Talk",talkSub:"Say a few words",type:"Type",typeSub:"Write a few words",startHere:"Start with either one",
 emergency:"Emergency",emCalls:n=>`One tap calls ${n.split(' · ')[0]}`,recent:"Said recently",
 listenTitle:"I'm listening…",listenSub:"Say a few words, then tap Done.",heardPh:"Your words will show here",done:"Done",cancel:"Cancel",back:"Back",
 typeTitle:"Type a few words",typeHint:"Spelling does not need to be right.",typePh:"e.g. Boboi birthday call",yourWords:"Tap to add your words:",make:"Make sentences",
 chooseTitle:"Which one did you mean?",chooseSub:"Tap one and MyWords will say it out loud.",asIs:"Say my words as they are",tryAgain:"None of these, try again",
 speaking:"Saying it out loud…",said:"Said ✓",repeat:"Say again",wrong:"Not right",finish:"Done",
 phrasesTitle:"Ready sentences",phrasesSub:"Saved on this device. Tap to say, even without internet.",savedGroup:"Saved by you",everydayGroup:"Everyday",
 wordsTitle:"My words",wordsSub:"Names and words only you use. MyWords will understand them in your sentences.",addWord:"Add a word",wordPh:"Word, e.g. Boboi",meaningPh:"Means, e.g. my youngest son",save:"Save word",wordSaved:"Word saved",editWord:"Edit word",saveChanges:"Save changes",
 emTitle:"Emergency contacts",emSub:"Pressing Emergency calls your main contact straight away. Up to 5 people.",orCall:"Or call someone else",mainTag:"Main contact",callNow:n=>`Call ${n} now`,others:"Other contacts",call:"Call",makeMain:"Make main",
 addContact:n=>`Add a contact (${n} of 5)`,full:"5 of 5 contacts",chime:"Play a loud sound",chimeSub:"To get the attention of someone nearby",chimed:"Sound played",calling:"Calling…",endCall:"End call",
 tSay:"Say",tPhrases:"Sentences",tWords:"My words",tSos:"Emergency",
 settings:"Settings",signedIn:"Demo account",logout:"Log out",language:"Language",voice:"Voice",female:"Female",male:"Male",textSize:"Text size",normal:"Normal",large:"Large",larger:"Larger",
 aiTitle:"Sentence suggestions",aiOn:"On. Your typed words go to ILMU to make sentences; Talk audio goes to Google Gemini. Saved sentences are stored by MyWords and kept out of AI examples.",aiOff:"Off. Only your saved sentences are used.",manageContacts:"Emergency contacts",
 privacy:"Student demo. Use made-up names only. Use this demo with fictional details.",
 heard:["Boboi","…","birthday","…","call"],
 recentList:["I want some kopi O, less sugar.","My left leg hurts more today."],
 saved:["Boboi is my youngest son.","I want some kopi O, less sugar.","Please speak slowly. I understand you."],
 everyday:["I'm thirsty.","I need to go to the toilet.","I'm in pain. Please help me.","I'm tired. I want to rest.","Thank you."]},
ms:{meetH:["Hai, saya si kecil anda.","Sebut sedikit. Saya habiskan ayatnya.","Perlu bantuan? Satu tekan.","Sekarang, buat saya nampak macam anda."],meetP:["Bila perkataan tersekat, saya bantu anda sebut apa yang anda maksudkan.","Cakap atau taip, campur English, BM dan Cina pun boleh. Kemudian saya sebutkan dengan kuat.","Tekan Kecemasan dan saya terus telefon orang utama anda. Tiada butang lain.","Anda boleh tukar bila-bila masa dari menu."],demoWords:["Boboi","hari jadi","telefon"],callingWho:n=>`Menelefon ${n}…`,meet:["Hai! Saya si kecil anda.","Bila perkataan tersekat, cakap atau taip sedikit. Saya jadikan ayat penuh dan sebutkan untuk anda.","Mula-mula, buat saya nampak macam anda!"],thatsMe:"Itulah saya!",skin:"Kulit",hairL:"Rambut",colour:"Warna",glassesL:"Cermin mata",hairs:["Pendek","Panjang","Sanggul","Tudung","Sedikit"],no:"Tidak",yes:"Ya",changeLook:"Tukar rupa saya",skip:"Langkau",ofN:(a,b)=>`${a} daripada ${b}`,next:"Seterusnya",getStarted:"Mula",haveAccount:"Saya sudah ada akaun",replay:"Tunjuk pengenalan semula",
 i1h:"Perkataan masih ada. Cuma tersekat.",i1p:"Selepas strok, ramai orang tahu apa yang mereka maksudkan tetapi tak dapat cari perkataannya. MyWords bantu anda menyebutnya.",
 i2h:"Beberapa perkataan jadi ayat penuh.",i2p:"Cakap atau taip apa yang anda boleh, campur English, BM dan Cina pun boleh. Pilih ayat yang anda maksudkan dan MyWords akan sebutkannya.",i2w2:"hari jadi",i2w3:"telefon",i2s:"Saya nak telefon Boboi untuk ucap selamat hari jadi.",
 i3h:"Bantuan hanya satu tekan.",i3p:"Butang merah Kecemasan menelefon orang yang paling anda percaya. Boleh guna tanpa internet.",hello:"Hai, <b>Mei</b>",online:"Dalam talian",homeTitle:"Apa yang anda mahu cakap?",homeSub:"Cakap atau taip beberapa perkataan. Pendek pun tak apa.",
 talk:"Cakap",talkSub:"Sebut beberapa perkataan",type:"Taip",typeSub:"Tulis beberapa perkataan",startHere:"Mula dengan salah satu",
 emergency:"Kecemasan",emCalls:n=>`Satu tekan, terus telefon ${n.split(' · ')[0]}`,recent:"Baru disebut",
 listenTitle:"Saya sedang dengar…",listenSub:"Sebut beberapa perkataan, kemudian tekan Siap.",heardPh:"Perkataan anda akan muncul di sini",done:"Siap",cancel:"Batal",back:"Kembali",
 typeTitle:"Taip beberapa perkataan",typeHint:"Ejaan tak perlu betul.",typePh:"cth. Boboi hari jadi telefon",yourWords:"Tekan untuk tambah perkataan anda:",make:"Buat ayat",
 chooseTitle:"Yang mana maksud anda?",chooseSub:"Tekan satu dan MyWords akan sebut dengan kuat.",asIs:"Sebut perkataan saya seperti asal",tryAgain:"Bukan semua ini, cuba lagi",
 speaking:"Sedang menyebut…",said:"Sudah disebut ✓",repeat:"Sebut lagi",wrong:"Bukan ini",finish:"Siap",
 phrasesTitle:"Ayat sedia",phrasesSub:"Disimpan dalam peranti ini. Tekan untuk sebut, walaupun tanpa internet.",savedGroup:"Disimpan oleh anda",everydayGroup:"Harian",
 wordsTitle:"Perkataan saya",wordsSub:"Nama dan perkataan yang hanya anda guna. MyWords akan faham dalam ayat anda.",addWord:"Tambah perkataan",wordPh:"Perkataan, cth. Boboi",meaningPh:"Maksud, cth. anak bongsu saya",save:"Simpan",wordSaved:"Perkataan disimpan",editWord:"Ubah perkataan",saveChanges:"Simpan perubahan",
 emTitle:"Orang untuk kecemasan",emSub:"Tekan Kecemasan dan orang utama anda terus ditelefon. Sehingga 5 orang.",orCall:"Atau telefon orang lain",mainTag:"Orang utama",callNow:n=>`Telefon ${n} sekarang`,others:"Orang lain",call:"Telefon",makeMain:"Jadikan utama",
 addContact:n=>`Tambah orang (${n} daripada 5)`,full:"5 daripada 5 orang",chime:"Mainkan bunyi kuat",chimeSub:"Untuk menarik perhatian orang berdekatan",chimed:"Bunyi dimainkan",calling:"Memanggil…",endCall:"Tamat panggilan",
 tSay:"Cakap",tPhrases:"Ayat",tWords:"Perkataan",tSos:"Kecemasan",
 settings:"Tetapan",signedIn:"Akaun demo",logout:"Log keluar",language:"Bahasa",voice:"Suara",female:"Perempuan",male:"Lelaki",textSize:"Saiz tulisan",normal:"Biasa",large:"Besar",larger:"Lebih besar",
 aiTitle:"Cadangan ayat",aiOn:"Hidup. Perkataan yang anda taip dihantar ke ILMU untuk membuat ayat; audio Cakap dihantar ke Google Gemini. MyWords menyimpan ayat dan tidak menghantarnya sebagai contoh AI.",aiOff:"Mati. Hanya ayat yang disimpan digunakan.",manageContacts:"Orang untuk kecemasan",
 privacy:"Demo pelajar. Guna nama rekaan sahaja. Semua data dipadam pada akhir Disember 2026.",
 heard:["Boboi","…","hari jadi","…","telefon"],
 recentList:["Saya nak kopi O, kurang manis.","Kaki kiri saya lebih sakit hari ini."],
 saved:["Boboi ialah anak bongsu saya.","Saya nak kopi O, kurang manis.","Tolong cakap perlahan. Saya faham."],
 everyday:["Saya dahaga.","Saya perlu ke tandas.","Saya sakit. Tolong saya.","Saya penat. Saya nak rehat.","Terima kasih."]},
zh:{meetH:["嗨，我是小小的你。","说几个字，我帮你把话说完。","需要帮忙？按一下就好。","现在，把我打扮成你吧。"],meetP:["话卡住的时候，我帮你把想说的说出来。","说话或打字都可以，英文、马来文、中文混着也行。然后我帮你大声念出来。","按「紧急求助」，我马上打给你最重要的人，不用再按别的。","之后随时可以在菜单里改。"],demoWords:["Boboi","生日","电话"],callingWho:n=>`正在打给 ${n}…`,meet:["嗨！我是小小的你。","话卡住的时候，说几个字或打几个字，我帮你变成完整的一句话，再帮你说出来。","先把我打扮成你的样子吧！"],thatsMe:"这就是我！",skin:"肤色",hairL:"发型",colour:"颜色",glassesL:"眼镜",hairs:["短发","长发","发髻","头巾","少少头发"],no:"不戴",yes:"戴",changeLook:"换我的样子",skip:"跳过",ofN:(a,b)=>`第 ${a} / ${b} 页`,next:"下一步",getStarted:"开始使用",haveAccount:"我已经有帐号",replay:"重看介绍",
 i1h:"话都在心里，只是说不出来。",i1p:"中风后，很多人很清楚自己想说什么，却找不到那个词。MyWords 帮你把话说出来。",
 i2h:"几个字，变成一句完整的话。",i2p:"说或打你想到的字，英文、马来文、中文混着也可以。选出你想说的那一句，MyWords 帮你念出来。",i2w2:"生日",i2w3:"电话",i2s:"我想打电话给 Boboi，祝他生日快乐。",
 i3h:"求助，只要按一下。",i3p:"红色的「紧急求助」按钮会打给你最信任的人，没网络也可以用。",hello:"你好，<b>Mei</b>",online:"在线",homeTitle:"你想说什么？",homeSub:"说话或打字都可以，几个字就好。",
 talk:"说话",talkSub:"说几个字",type:"打字",typeSub:"写几个字",startHere:"选一个开始",
 emergency:"紧急求助",emCalls:n=>`按一下就打给 ${n.split(' · ')[0]}`,recent:"最近说过",
 listenTitle:"我在听…",listenSub:"说几个字，然后按「说完了」。",heardPh:"你说的字会出现在这里",done:"说完了",cancel:"取消",back:"返回",
 typeTitle:"打几个字",typeHint:"写错字也没关系。",typePh:"例如：Boboi 生日 电话",yourWords:"按一下加入你的词：",make:"帮我组成句子",
 chooseTitle:"你是想说哪一句？",chooseSub:"按一下，MyWords 会帮你念出来。",asIs:"直接念我写的字",tryAgain:"都不对，重新来",
 speaking:"正在念出来…",said:"已经念好 ✓",repeat:"再念一次",wrong:"不对",finish:"完成",
 phrasesTitle:"现成的句子",phrasesSub:"保存在这台设备上。按一下就能念出来，没网络也可以用。",savedGroup:"你存的",everydayGroup:"日常",
 wordsTitle:"我的词",wordsSub:"只有你会用的名字和说法，MyWords 会在句子里看懂它们。",addWord:"加一个词",wordPh:"词，例如 Boboi",meaningPh:"意思，例如 我最小的儿子",save:"保存",wordSaved:"已保存",editWord:"编辑这个词",saveChanges:"保存修改",
 emTitle:"紧急联系人",emSub:"一按「紧急求助」就会直接打给主要联系人。最多 5 位。",orCall:"或者打给其他人",mainTag:"主要联系人",callNow:n=>`现在打给 ${n}`,others:"其他联系人",call:"打电话",makeMain:"设为主要",
 addContact:n=>`加联系人（${n}/5）`,full:"已满 5 位联系人",chime:"播放大声提示音",chimeSub:"提醒附近的人过来",chimed:"已播放提示音",calling:"正在打电话…",endCall:"挂断",
 tSay:"说话",tPhrases:"句子",tWords:"我的词",tSos:"紧急",
 settings:"设置",signedIn:"演示帐号",logout:"登出",language:"语言",voice:"声音",female:"女声",male:"男声",textSize:"字体大小",normal:"一般",large:"大",larger:"更大",
 aiTitle:"句子建议",aiOn:"开着。你输入的字会传给 ILMU 组成句子；「说话」录音会传给 Google Gemini。MyWords 保存的句子不会作为 AI 示例发送。",aiOff:"关着。只用你存好的句子。",manageContacts:"紧急联系人",
 privacy:"学生演示版。请只用虚构的名字。所有资料会在 2026 年 12 月底删除。",
 heard:["Boboi","…","生日","…","电话"],
 recentList:["我要一杯咖啡乌，少糖。","我的左脚今天比较痛。"],
 saved:["Boboi 是我最小的儿子。","我要一杯咖啡乌，少糖。","请说慢一点，我听得懂。"],
 everyday:["我口渴。","我要去厕所。","我很痛，请帮我。","我累了，想休息。","谢谢你。"]}};
Object.assign(T.en,{
 typeInstead:"Type instead",quick:["water","toilet","pain","home","doctor","tired"],
 speakIn:"Speak in",saveIt:"⭐ Save",savedOk:"Saved to your sentences",deleted:"Deleted",del:"Delete",
 aiOffNote:"Sentence suggestions are off, so these come from your saved sentences.",offlineNote:"No internet. Showing your saved sentences.",
 cancelHint:"Pressed by mistake? Tap Cancel.",speakingFor:"MyWords is speaking for you:",
 smsSent:n=>`📍 Your location was sent to ${n} by SMS`,noAnswer:n=>`No answer? Call ${n}`,e999:"Call 999 (ambulance, police)",
 skinNames:["Light","Medium","Tan","Dark"],colourNames:["Black","Brown","Grey","Maroon","Teal"]});
Object.assign(T.ms,{
 typeInstead:"Taip saja",quick:["air","tandas","sakit","rumah","doktor","penat"],
 speakIn:"Sebut dalam",saveIt:"⭐ Simpan",savedOk:"Disimpan dalam ayat anda",deleted:"Dipadam",del:"Padam",
 aiOffNote:"Cadangan ayat dimatikan, jadi ini daripada ayat yang anda simpan.",offlineNote:"Tiada internet. Menunjukkan ayat yang anda simpan.",
 cancelHint:"Tertekan tak sengaja? Tekan Batal.",speakingFor:"MyWords sedang bercakap untuk anda:",
 smsSent:n=>`📍 Lokasi anda dihantar kepada ${n} melalui SMS`,noAnswer:n=>`Tiada jawapan? Telefon ${n}`,e999:"Telefon 999 (ambulans, polis)",
 skinNames:["Cerah","Sederhana","Sawo matang","Gelap"],colourNames:["Hitam","Perang","Kelabu","Merah tua","Biru hijau"]});
Object.assign(T.zh,{
 typeInstead:"改用打字",quick:["水","厕所","痛","回家","医生","累"],
 speakIn:"用这个语言说",saveIt:"⭐ 保存",savedOk:"已存到你的句子",deleted:"已删除",del:"删除",
 aiOffNote:"句子建议已关，这些来自你存的句子。",offlineNote:"没有网络，先显示你存的句子。",
 cancelHint:"按错了？按「取消」。",speakingFor:"MyWords 正在帮你说：",
 smsSent:n=>`📍 已用短信把你的位置发给 ${n}`,noAnswer:n=>`没人接？打给 ${n}`,e999:"打 999（救护车、警察）",
 skinNames:["白皙","中等","小麦色","深色"],colourNames:["黑色","棕色","灰色","酒红","青色"]});
T.en.meetP[2]="Press Emergency. After 3 seconds I call your main person and tell them you need help.";
T.ms.meetP[2]="Tekan Kecemasan. Selepas 3 saat saya telefon orang utama anda dan beritahu mereka anda perlukan bantuan.";
T.zh.meetP[2]="按「紧急求助」，3 秒后我会打给你最重要的人，并帮你告诉他们你需要帮忙。";
T.en.emSub="Emergency calls your main contact after a 3-second countdown, and MyWords tells them you need help. Up to 5 people.";
T.ms.emSub="Selepas kiraan 3 saat, Kecemasan menelefon orang utama anda dan MyWords beritahu mereka anda perlukan bantuan. Sehingga 5 orang.";
T.zh.emSub="按「紧急求助」倒数 3 秒后会打给主要联系人，MyWords 会帮你说你需要帮忙。最多 5 位。";
T.en.meetH.splice(3,0,"First, tell me about you.");T.en.meetP.splice(3,0,"So I can say your name when I speak for you.");
T.ms.meetH.splice(3,0,"Mula-mula, beritahu saya tentang anda.");T.ms.meetP.splice(3,0,"Supaya saya boleh sebut nama anda bila bercakap untuk anda.");
T.zh.meetH.splice(3,0,"先告诉我你是谁。");T.zh.meetP.splice(3,0,"这样我帮你说话时，可以说出你的名字。");
Object.assign(T.en,{yourName:"Your name",namePh:"e.g. Mei",genderL:"I am",genders:["Male","Female"],voiceFromLook:"I am (MyWords reads in this voice)",
 needInfo:"Enter your name and tick the box to continue.",needGender:"Choose Male or Female so I know which voice to use."});
Object.assign(T.ms,{yourName:"Nama anda",namePh:"cth. Mei",genderL:"Saya",genders:["Lelaki","Perempuan"],voiceFromLook:"Saya (MyWords membaca dengan suara ini)",
 needInfo:"Masukkan nama dan tandakan kotak untuk teruskan.",needGender:"Pilih Lelaki atau Perempuan supaya saya tahu suara mana untuk digunakan."});
Object.assign(T.zh,{yourName:"你的名字",namePh:"例如：Mei",genderL:"性别",genders:["男","女"],voiceFromLook:"性别（MyWords 会用这个声音念）",
 needInfo:"请填名字并勾选同意，才能继续。",needGender:"请选男或女，我才知道要用哪种声音。"});
Object.assign(T.en,{quickTitle:"Quick say",mySent:"My sentences",everydayShort:["Thirsty","Toilet","Pain","Tired","Thank you"]});
Object.assign(T.ms,{quickTitle:"Sebut cepat",mySent:"Ayat saya",everydayShort:["Dahaga","Tandas","Sakit","Penat","Terima kasih"]});
Object.assign(T.zh,{quickTitle:"快速说",mySent:"我的句子",everydayShort:["口渴","厕所","痛","累","谢谢"]});
T.en.homeHi=n=>`Hi ${n}! What do you want to say?`;
T.ms.homeHi=n=>`Hai ${n}! Apa yang anda mahu cakap?`;
T.zh.homeHi=n=>`${n}，你好！你想说什么？`;

/* ---------- wording for the live app (real backend, honest about what happens) ---------- */
Object.assign(T.en,{
 withdrawPending:"Paused here. Turning off is not saved yet. Tap to retry.",
 journalUnavailable:"Online sharing is paused because this browser cannot track pending changes.",
 invalidWords:"Check your words and try again.",
 wordsSub:"Names and words only you use. They show up as quick words when you type.",
 consent:"I agree that MyWords can save my name and my emergency contacts on this demo, send the words I type to ILMU and Talk audio to Google Gemini, and play sentences with an online voice. My saved and recent sentences, words, avatar and settings are stored by MyWords. Saved records are kept out of AI examples. If Gemini is unavailable, Talk may use the browser’s speech service. Student demo: use fictional details only. MyWords saves AI suggestions offered for display in its server text log. Turning off a setting cannot recall anything already sent.",
 emSub:"Emergency counts down 3 seconds, then opens your phone to call your main contact. MyWords shows and can say out loud what you need. Up to 5 people.",
 i3p:"The red Emergency button calls the person you trust most.",
 privacy:"Student demo. Use made-up names only. Use this demo with fictional details.",
 aiOn:"On. Your typed words go to ILMU to make sentences; Talk audio goes to Google Gemini. Saved sentences are stored by MyWords and kept out of AI examples.",aiOff:"Off. Only saved and ready sentences are used. Talk is off.",
 ttsTitle:"Natural Malaysian voice",dgDisplay:"Display",dgOnline:"Online help",dgMore:"More",aiShortOn:"On: MyWords suggests full sentences",aiShortOff:"Off: only your saved sentences",aiDetail:"Typed words go to ILMU. Talk audio goes to Google Gemini. MyWords stores saved sentences without using them as AI examples. MyWords saves AI suggestions offered for display in its server text log. Turning off a setting cannot recall anything already sent.",ttsShortOn:"On: a natural Malaysian voice reads aloud",ttsShortOff:"Off: your phone's own voice reads aloud",ttsDetail:"The sentence you choose is sent to ILMU to be read.",ttsOn:"On. The sentence you choose is sent to ILMU to be read aloud.",ttsOff:"Off. Your phone's own voice reads it.",
 listenTitle:"I'm listening…",listenSub:"Say a few words, then tap Done.",startingMic:"Getting the microphone ready…",processing:"Working out your words…",
 sayAloud:"🔊 Say it out loud",sendSms:"✉️ Send as a text",noContacts:"Add the person to call first.",
 noMain:"No emergency contact yet",addFirst:"Add the person you trust most. Emergency will call them.",
 addContactTitle:"Add a contact",cNamePh:"Name, e.g. Lin",cRolePh:"Who, e.g. Daughter",remove:"Remove",removeSure:"Tap again to remove",callShort:"Call",
 finding:"Finding sentences…",noMatches:"No sentence found. You can say your own words.",noCloseMatch:"No close match. Is it one of these?",
 serverUnavailable:"MyWords could not reach its service. Your own words and Quick say still work.",
 talkNeedsAi:"Talk needs Sentence suggestions on (menu). You can type instead.",
 savedEmpty:"Nothing saved yet. Tap ⭐ Save after MyWords speaks.",recentEmpty:"Nothing said yet.",
 sourceAi:"AI suggestion",sourceSaved:"Your sentence",sourceLocal:"Ready sentence",
 noMoreRetry:"No more new ideas. Try different words.",newLang:"Making sentences in this language…",
 contactSaved:"Contact saved",noTranslate:"I can only change the language of ready sentences right now.",aiDownNote:"AI suggestions are not available right now. These are ready and saved sentences.",contactRemoved:"Contact removed"});
Object.assign(T.ms,{
 withdrawPending:"Dijeda di sini. Tetapan mati belum disimpan. Tekan untuk cuba lagi.",
 journalUnavailable:"Perkongsian dalam talian dijeda kerana pelayar tidak dapat menjejak perubahan yang belum disimpan.",
 invalidWords:"Semak perkataan anda dan cuba lagi.",
 wordsSub:"Nama dan perkataan yang hanya anda guna. Ia muncul sebagai perkataan pantas bila anda menaip.",
 consent:"Saya bersetuju MyWords menyimpan nama dan orang untuk kecemasan saya dalam demo ini, menghantar perkataan yang saya taip ke ILMU dan audio Cakap ke Google Gemini, serta membaca ayat dengan suara dalam talian. MyWords menyimpan ayat tersimpan dan terkini, perkataan, avatar dan tetapan saya. Rekod tersimpan tidak dihantar sebagai contoh AI. Jika Gemini tidak tersedia, Cakap mungkin menggunakan perkhidmatan suara pelayar. Demo pelajar: guna maklumat rekaan sahaja. MyWords merekod cadangan AI yang disediakan untuk paparan dalam log teks pelayan. Mematikan tetapan tidak boleh menarik balik data yang telah dihantar.",
 emSub:"Kecemasan mengira 3 saat, kemudian membuka telefon untuk memanggil orang utama anda. MyWords menunjukkan dan boleh menyebut apa yang anda perlukan. Sehingga 5 orang.",
 i3p:"Butang merah Kecemasan menelefon orang yang paling anda percaya.",
 aiOn:"Hidup. Perkataan yang anda taip dihantar ke ILMU untuk membuat ayat; audio Cakap dihantar ke Google Gemini. MyWords menyimpan ayat dan tidak menghantarnya sebagai contoh AI.",aiOff:"Mati. Hanya ayat simpanan dan ayat sedia digunakan. Cakap dimatikan.",
 ttsTitle:"Suara Malaysia semula jadi",dgDisplay:"Paparan",dgOnline:"Bantuan dalam talian",dgMore:"Lagi",aiShortOn:"Hidup: MyWords cadangkan ayat penuh",aiShortOff:"Mati: hanya ayat yang anda simpan",aiDetail:"Perkataan yang ditaip dihantar ke ILMU. Audio Cakap dihantar ke Google Gemini. MyWords menyimpan ayat tanpa menggunakannya sebagai contoh AI. MyWords merekod cadangan AI yang disediakan untuk paparan dalam log teks pelayan. Mematikan tetapan tidak boleh menarik balik data yang telah dihantar.",ttsShortOn:"Hidup: suara Malaysia semula jadi membaca",ttsShortOff:"Mati: suara telefon anda membaca",ttsDetail:"Ayat yang anda pilih dihantar ke ILMU untuk dibacakan.",ttsOn:"Hidup. Ayat yang anda pilih dihantar ke ILMU untuk dibacakan.",ttsOff:"Mati. Suara telefon anda yang membaca.",
 startingMic:"Menyediakan mikrofon…",processing:"Sedang memahami perkataan anda…",
 sayAloud:"🔊 Sebut dengan kuat",sendSms:"✉️ Hantar SMS",noContacts:"Tambah orang untuk dihubungi dahulu.",
 noMain:"Belum ada orang untuk kecemasan",addFirst:"Tambah orang yang paling anda percaya. Kecemasan akan menelefon mereka.",
 addContactTitle:"Tambah orang",cNamePh:"Nama, cth. Lin",cRolePh:"Siapa, cth. Anak perempuan",remove:"Padam",removeSure:"Tekan lagi untuk padam",callShort:"Telefon",
 finding:"Sedang mencari ayat…",noMatches:"Tiada ayat dijumpai. Anda boleh sebut perkataan sendiri.",noCloseMatch:"Tiada yang hampir sama. Adakah salah satu ini?",
 serverUnavailable:"MyWords tidak dapat menghubungi perkhidmatannya. Perkataan sendiri dan Sebut cepat masih boleh digunakan.",
 talkNeedsAi:"Cakap perlukan Cadangan ayat dihidupkan (menu). Anda boleh menaip.",
 savedEmpty:"Belum ada yang disimpan. Tekan ⭐ Simpan selepas MyWords bercakap.",recentEmpty:"Belum ada yang disebut.",
 sourceAi:"Cadangan AI",sourceSaved:"Ayat anda",sourceLocal:"Ayat sedia",
 noMoreRetry:"Tiada idea baharu. Cuba perkataan lain.",newLang:"Membuat ayat dalam bahasa ini…",
 contactSaved:"Orang disimpan",noTranslate:"Buat masa ini saya hanya boleh tukar bahasa ayat sedia.",aiDownNote:"Cadangan AI tiada buat masa ini. Ini ayat sedia dan ayat simpanan.",contactRemoved:"Orang dipadam"});
Object.assign(T.zh,{
 withdrawPending:"此浏览器已暂停使用。关闭设置尚未保存，点此重试。",
 journalUnavailable:"此浏览器无法记录待保存的更改，在线共享已暂停。",
 invalidWords:"请检查输入的词语后重试。",
 wordsSub:"只有你会用的名字和说法。打字时会变成快捷词，按一下就能加进去。",
 consent:"我同意 MyWords 在这个演示里保存我的名字和紧急联系人；把我输入的字传给 ILMU、把「说话」录音传给 Google Gemini 来组成句子；并用在线声音念出句子。MyWords 会保存我的收藏、最近说过的句子、词汇、头像及设置。保存的记录不会作为 AI 示例发送。若 Gemini 无法使用，说话功能可能改用浏览器语音服务。学生演示版，请只使用虚构资料。MyWords 会把提供给你查看的 AI 建议写入服务器文字日志。关闭设置无法撤回已发送的资料。",
 emSub:"按「紧急求助」倒数 3 秒后，会打开手机拨号给主要联系人。MyWords 会显示并可以大声说出你需要帮忙。最多 5 位。",
 i3p:"红色的「紧急求助」按钮会打给你最信任的人。",
 aiOn:"开着。你输入的字会传给 ILMU 组成句子；「说话」录音会传给 Google Gemini。MyWords 保存的句子不会作为 AI 示例发送。",aiOff:"关着。只用存好的句子和现成句子，「说话」暂停。",
 ttsTitle:"自然的马来西亚声音",dgDisplay:"显示",dgOnline:"联网帮助",dgMore:"更多",aiShortOn:"开着：MyWords 帮你组成完整句子",aiShortOff:"关着：只用你存好的句子",aiDetail:"打的字会传给 ILMU，「说话」录音会传给 Google Gemini。MyWords 保存的句子不会作为 AI 示例发送。MyWords 会把提供给你查看的 AI 建议写入服务器文字日志。关闭设置无法撤回已发送的资料。",ttsShortOn:"开着：用自然的马来西亚声音念",ttsShortOff:"关着：用手机自己的声音念",ttsDetail:"你选的句子会传给 ILMU 念出来。",ttsOn:"开着。你选的句子会传给 ILMU 念出来。",ttsOff:"关着。用手机自己的声音念。",
 startingMic:"正在准备麦克风…",processing:"正在听懂你说的话…",
 sayAloud:"🔊 大声说出来",sendSms:"✉️ 发短信",noContacts:"请先加一位紧急联系人。",
 noMain:"还没有紧急联系人",addFirst:"加上你最信任的人，「紧急求助」会打给他们。",
 addContactTitle:"加联系人",cNamePh:"名字，例如 阿琳",cRolePh:"关系，例如 女儿",remove:"删除",removeSure:"再按一次确认删除",callShort:"打电话",
 finding:"正在找句子…",noMatches:"找不到句子，你可以直接说自己的话。",noCloseMatch:"没有很接近的句子。是不是其中一句？",
 serverUnavailable:"MyWords 连不上服务。你自己的话和「快速说」仍然可以用。",
 talkNeedsAi:"「说话」需要先在菜单打开「句子建议」。你可以先打字。",
 savedEmpty:"还没有存句子。MyWords 说完后按 ⭐ 保存。",recentEmpty:"还没有说过。",
 sourceAi:"AI 建议",sourceSaved:"你的句子",sourceLocal:"现成句子",
 noMoreRetry:"没有新的想法了，换几个字试试。",newLang:"正在用这个语言组成句子…",
 contactSaved:"已保存联系人",noTranslate:"现在只能换现成句子的语言。",aiDownNote:"AI 建议暂时不能用，这些是现成和你存的句子。",contactRemoved:"已删除联系人"});
T.en.meetP[2]="Press Emergency. After 3 seconds I call your main person and show them you need help.";
T.ms.meetP[2]="Tekan Kecemasan. Selepas 3 saat saya telefon orang utama anda dan tunjukkan anda perlukan bantuan.";
T.zh.meetP[2]="按「紧急求助」，3 秒后我会打给你最重要的人，并帮你说你需要帮忙。";

/* ================================================================
   Live app: the v17 screens wired to the Java backend
   (services.js = suggestions, voice, consent, contacts; playback.js = read aloud)
   ================================================================ */
const { backend, speech, localAudio } = window.MyWordsServices;
const playback = window.MyWordsPlayback;
const $ = id => document.getElementById(id);
const esc = s => String(s).replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const SIZES = { regular: '1', large: '1.15', largest: '1.3' };
const SIZE_OF = { '1': 'regular', '1.15': 'large', '1.3': 'largest' };

/* ---------- Java-backed guest profile ---------- */
let lang = "en", voice = "m", size = "regular";
let me = {};
let savedExtra = [], recentSaid = [], dict = [], chips = [];
let contacts = [];
let callPlan = { contacts: [], countdown: 3, atCapacity: false };
let sessionPartner = "";
let dataJob = Promise.resolve();
let paused = false;
let consentScope = "";
let consentRevisions = {};
let journalAvailable = true;
const localWithdrawal = { ai: "", voice: "" };

function withdrawalKey(scope) {
  return "mywords-v17:withdraw:" + consentScope + ":" + scope;
}

// Retain a confirmed denial so an older settings response in another tab cannot undo it.
function withdrawalMark(scope) {
  if (consentScope && journalAvailable) {
    try { return localStorage.getItem(withdrawalKey(scope)) || ""; }
    catch { journalAvailable = false; }
  }
  return localWithdrawal[scope];
}

function sharingAllowed(scope) {
  return Boolean(consentScope && !withdrawalMark(scope) && journalAvailable && me[scope] === true);
}

function setWithdrawalMark(scope, mark) {
  localWithdrawal[scope] = mark;
  try {
    if (mark) localStorage.setItem(withdrawalKey(scope), mark);
    else localStorage.removeItem(withdrawalKey(scope));
  } catch { journalAvailable = false; }
}

function acknowledgeWithdrawal(scope, mark, setting) {
  if (!mark || withdrawalMark(scope) !== mark) return;
  if (setting === false && mark.startsWith("pending:")) {
    setWithdrawalMark(scope, mark.replace("pending:", "off:"));
  } else if (setting === true && mark.startsWith("off:")) {
    setWithdrawalMark(scope, "");
  }
}

function initializeConsentScope(scope) {
  if (consentScope === scope) return;
  consentScope = scope;
  // Check that this browser can keep a withdrawal before allowing online sharing.
  const probe = "mywords-v17:withdraw:probe";
  try {
    localStorage.setItem(probe, "1");
    localStorage.removeItem(probe);
    journalAvailable = true;
  } catch { journalAvailable = false; }
}

function consentLabel(scope, on, off) {
  if (withdrawalMark(scope).startsWith("pending:")) return t("withdrawPending");
  return journalAvailable ? t(sharingAllowed(scope) ? on : off) : t("journalUnavailable");
}

const t = k => T[lang][k];
const uName = () => me.name || 'Mei';
let emergencyText = "";
const errorNotice = e => toast(e.serverMessage || t("serverUnavailable"));

function paintPreferences() {
  seg("lang", lang);
  seg("size", SIZES[size]);
  document.documentElement.style.setProperty("--s", SIZES[size]);
}

function applyData(state, repaint = true) {
  if (state.consentScope) initializeConsentScope(state.consentScope);
  readConsentRevisions(state);
  savedExtra = state.saved;
  recentSaid = state.recent;
  dict = state.words;
  chips = state.chips;
  emergencyText = state.emergencyText;
  if (state.settings) {
    me = state.settings;
    lang = me.locale; size = me.size; voice = me.gender || "m";
    gender = me.gender; look = { ...me.look };
    if ($("meet").classList.contains("gone")) $("pName").value = me.name;
  }
  if (repaint) {
    paintPreferences();
    drawAvatars(); paint();
  }
}

function readConsentRevisions(state) {
  consentRevisions = { ai: state.aiRevision, voice: state.voiceRevision };
}

// Serialize GUI mutations and render only values acknowledged by Java.
function changeData(action, fields, before) {
  const job = dataJob.catch(() => {}).then(async () => {
    if (before) await before();
    else if (paused) throw new Error("Session ended");
    const state = await backend.post(action, fields);
    applyData(state);
    return state;
  });
  dataJob = job;
  return job;
}

/* ---------- the little you ---------- */
const SKINS = ["#F7D7BF", "#E9B48E", "#C68863", "#8D5A3B"], COLOURS = ["#1E1A17", "#5A3A22", "#A7A7A7", "#8C2F39", "#2D6E7E"], HAIRS = ["short", "long", "bun", "tudung", "little"];
let look = { skin: SKINS[1], hair: "bun", color: COLOURS[0], glasses: true };
function avatarSVG(L) {
  const sk = L.skin, hc = L.color, tud = L.hair === "tudung", ink = "#2B2118";
  const o = `stroke="${ink}" stroke-width="3" stroke-linejoin="round" stroke-linecap="round"`;
  let back = "", front = "";
  if (L.hair === "long") back = `<path d="M27 62c-3-26 12-42 33-42s36 16 33 42l4 42c1 6-6 9-10 4l-5-38H38l-5 38c-4 5-11 2-10-4z" fill="${hc}" ${o}/>`;
  if (tud) back = `<path d="M60 15c-24 0-40 19-40 44 0 13 4 23 9 31-10 6-15 15-17 28h96c-2-13-7-22-17-28 5-8 9-18 9-31 0-25-16-44-40-44z" fill="${hc}" ${o}/>`;
  if (L.hair === "short" || L.hair === "long") front = `<path d="M28 58c-3-23 12-37 32-37s36 13 33 36c-4-4-8-8-13-10l-2 6-6-8c-6 3-12 3-18 0l-4 7-4-6c-7 3-13 7-18 12z" fill="${hc}" ${o}/>`;
  if (L.hair === "bun") front = `<circle cx="60" cy="18" r="10" fill="${hc}" ${o}/><path d="M28 58c-2-22 12-35 32-35s35 12 33 35c-7-9-19-14-33-14s-25 5-32 14z" fill="${hc}" ${o}/>`;
  if (L.hair === "little") front = `<path d="M30 63c-4-8-2-18 5-23M90 63c4-8 2-18-5-23" stroke="${ink}" stroke-width="12" stroke-linecap="round" fill="none"/><path d="M30 63c-4-8-2-18 5-23M90 63c4-8 2-18-5-23" stroke="${hc}" stroke-width="6" stroke-linecap="round" fill="none"/>`;
  if (tud) front = `<path d="M29 54c6-18 17-27 31-27s25 9 31 27c-8-8-19-12-31-12s-23 4-31 12z" fill="${hc}" ${o}/>`;
  const ears = tud ? "" : `<circle cx="29" cy="64" r="6" fill="${sk}" ${o}/><circle cx="91" cy="64" r="6" fill="${sk}" ${o}/>`;
  const neck = tud ? "" : `<rect x="52" y="88" width="16" height="18" rx="5" fill="${sk}" ${o}/>`;
  const specs = L.glasses ? `<g fill="#fff" fill-opacity=".25" stroke="${ink}" stroke-width="2.8"><circle cx="47" cy="63" r="9.5"/><circle cx="73" cy="63" r="9.5"/><path d="M56.5 63h7" fill="none"/></g>` : "";
  return `<svg viewBox="0 0 120 140" aria-hidden="true"><g filter="url(#crayon)">
    <path d="M17 140c1-22 19-35 43-35s42 13 43 35" fill="#7DB8F2" ${o}/>${back}${neck}
    <path d="M50 106l10 9 10-9" fill="none" stroke="${ink}" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"/>${ears}
    <path d="M60 32c19 0 32 12 32 30 0 19-13 31-32 31S28 81 28 62c0-18 13-30 32-30z" fill="${sk}" ${o}/>
    <ellipse cx="40" cy="74" rx="6" ry="4" fill="#FF8F80" opacity=".55"/><ellipse cx="80" cy="74" rx="6" ry="4" fill="#FF8F80" opacity=".55"/>
    <path d="M41 51q6-3 11 0M68 51q6-3 11 0" stroke="${ink}" stroke-width="2.5" fill="none" stroke-linecap="round"/>
    <g class="eyes"><g class="pupils"><ellipse cx="47" cy="63" rx="3.2" ry="4" fill="${ink}"/><ellipse cx="73" cy="63" rx="3.2" ry="4" fill="${ink}"/><circle cx="48.2" cy="61.6" r="1.1" fill="#fff"/><circle cx="74.2" cy="61.6" r="1.1" fill="#fff"/></g></g>${specs}
    <path class="m-shut" d="M52 78q8 6 16 0" stroke="${ink}" stroke-width="3" fill="none" stroke-linecap="round"/>
    <path class="m-open" d="M52 77q8-1 16 0q-1 9-8 9t-8-9z" fill="#C0473F" stroke="${ink}" stroke-width="2.5" stroke-linejoin="round"/>${front}
    <g class="ear-waves" fill="none" stroke="${ink}" stroke-width="3" stroke-linecap="round"><path d="M101 55q6 10 0 20"/><path d="M108 49q10 16 0 32"/></g>
  </g></svg>`;
}
function drawAvatars() { document.querySelectorAll("[data-av]").forEach(el => el.innerHTML = avatarSVG(look)); if ($("quick").children.length) renderLists(); lookAt(); }
function burst(id) {
  if (matchMedia("(prefers-reduced-motion: reduce)").matches) return;
  const host = $(id);
  for (let i = 0; i < 12; i++) {
    const d = document.createElement("i"); d.className = "burst"; const a = i / 12 * Math.PI * 2, r = 70 + Math.random() * 30;
    d.style.setProperty("--x", Math.cos(a) * r + "px"); d.style.setProperty("--y", Math.sin(a) * r + "px"); host.appendChild(d); setTimeout(() => d.remove(), 900);
  }
}
function mood(id, state) { const el = $(id); el.classList.remove("speaking", "listening", "thinking", "happy"); void el.offsetWidth; if (state) el.classList.add(state); }

/* the little you looks at your mouse / at the button you tap */
let ptr = null, eyeRAF = 0, glanceT = 0;
function lookAt() {
  eyeRAF = 0;
  document.querySelectorAll("[data-av]").forEach(av => {
    const g = av.querySelector(".pupils"); if (!g) return;
    const r = av.getBoundingClientRect(); if (!r.width) return;
    if (!ptr) { g.style.transform = ""; return; }
    const dx = ptr.x - (r.left + r.width * .5), dy = ptr.y - (r.top + r.height * .45), d = Math.hypot(dx, dy) || 1, k = Math.min(1, d / 120) * 3.2;
    g.style.transform = `translate(${(dx / d * k).toFixed(2)}px,${(dy / d * k).toFixed(2)}px)`;
  });
}
function glance(x, y) { clearTimeout(glanceT); ptr = { x, y }; lookAt(); glanceT = setTimeout(() => { ptr = null; lookAt(); }, 1100); }
addEventListener("pointermove", e => { if (e.pointerType !== "mouse") return; clearTimeout(glanceT); ptr = { x: e.clientX, y: e.clientY }; if (!eyeRAF) eyeRAF = requestAnimationFrame(lookAt); }, { passive: true });
addEventListener("pointerdown", e => {
  if (e.pointerType === "mouse") return;
  const el = e.target.closest("button,input,textarea,label,.say-row");
  if (el) { const r = el.getBoundingClientRect(); glance(r.left + r.width / 2, r.top + r.height / 2); } else glance(e.clientX, e.clientY);
}, { passive: true });
document.documentElement.addEventListener("mouseleave", () => { ptr = null; lookAt(); });

/* hand-drawn quick-say icons */
const INK = "#2B2118", IO = `stroke="${INK}" stroke-width="2.6" stroke-linejoin="round" stroke-linecap="round"`;
const QICON = [
  () => `<path d="M24 5c-6 9-13 17-13 26a13 13 0 0 0 26 0c0-9-7-17-13-26z" fill="#8EC5FF" ${IO}/><path d="M17 31a8 8 0 0 0 5 7" fill="none" stroke="#fff" stroke-width="2.6" stroke-linecap="round"/>`,
  () => `<rect x="13" y="5" width="22" height="11" rx="3" fill="#EEF4FA" ${IO}/><path d="M9 20h30c0 9-6 15-13 15h-4c-7 0-13-6-13-15z" fill="#fff" ${IO}/><path d="M18 34l-2 8h16l-2-8" fill="#EEF4FA" ${IO}/><path d="M14 20q10 5 20 0" fill="none" ${IO}/>`,
  () => `<circle cx="24" cy="26" r="16" fill="${look.skin}" ${IO}/><g transform="rotate(-20 30 14)"><rect x="21" y="11" width="18" height="7" rx="3" fill="#FFE3B3" ${IO}/></g><path d="M15 25l4 2-4 2M33 25l-4 2 4 2" fill="none" ${IO}/><path d="M18 37q6-5 12 0" fill="none" ${IO}/><ellipse cx="14" cy="32" rx="3" ry="2" fill="#FF8F80" opacity=".5"/><ellipse cx="34" cy="32" rx="3" ry="2" fill="#FF8F80" opacity=".5"/>`,
  () => `<circle cx="22" cy="27" r="15" fill="${look.skin}" ${IO}/><path d="M14 26q3 3 6 0M24 26q3 3 6 0" fill="none" ${IO}/><ellipse cx="22" cy="35" rx="3" ry="2.4" fill="#C0473F" ${IO}/><path d="M33 6h7l-7 7h7M38 16h4l-4 4h4" fill="none" stroke="${INK}" stroke-width="2.2" stroke-linejoin="round" stroke-linecap="round"/>`,
  () => `<path d="M24 41S7 31 7 19a8.5 8.5 0 0 1 17-3 8.5 8.5 0 0 1 17 3c0 12-17 22-17 22z" fill="#FF8F80" ${IO}/><path d="M13 19a4 4 0 0 1 4-4" fill="none" stroke="#fff" stroke-width="2.6" stroke-linecap="round"/>`,
  () => `<path d="M24.0 9.0 L28.4 19.9 L40.2 20.7 L31.1 28.3 L34.0 39.8 L24.0 33.5 L14.0 39.8 L16.9 28.3 L7.8 20.7 L19.6 19.9z" fill="#FFC83D" ${IO}/>`
];
const qicon = i => `<svg viewBox="0 0 48 48" aria-hidden="true"><g filter="url(#crayon)">${QICON[i]()}</g></svg>`;
const spk = '<span class="spk"><svg width="20" height="20" viewBox="0 0 24 24" fill="#fff"><path d="M3 9v6h4l5 4V5L7 9H3zm13.5 3a4.5 4.5 0 0 0-2.5-4v8a4.5 4.5 0 0 0 2.5-4z"/></svg></span>';

/* ---------- rendering ---------- */
function paint() {
  document.documentElement.lang = { en: "en-MY", ms: "ms-MY", zh: "zh-MY" }[lang];
  document.querySelectorAll("[data-t]").forEach(el => { const v = t(el.dataset.t); if (typeof v === "string") el.textContent = v; });
  document.querySelectorAll("[data-tp]").forEach(el => el.placeholder = t(el.dataset.tp));
  $("homeHi").textContent = t("homeHi")(uName());
  const main = contacts[0];
  $("sosSub").textContent = main ? t("emCalls")(main.name) : t("noContacts");
  renderLists(); renderDict(); renderChips(); renderContacts();
  $("who").innerHTML = `<span class="pic">${esc(uName()[0].toUpperCase())}</span><div><b>${esc(uName())}</b><br><small>${t("signedIn")}</small></div><button class="mini" id="logout">${t("logout")}</button>`;
  $("aiToggle").setAttribute("aria-checked", sharingAllowed("ai"));
  $("aiText").textContent = consentLabel("ai", "aiShortOn", "aiShortOff");
  $("ttsToggle").setAttribute("aria-checked", sharingAllowed("voice"));
  $("ttsText").textContent = consentLabel("voice", "ttsShortOn", "ttsShortOff");
  if (view === "listen") listenText();
  if (view === "choose") renderChoose();
}
function row(s) { return `<button class="say-row" data-say="${esc(s)}">${spk}<span class="txt">${esc(s)}</span></button>`; }
function renderLists() {
  $("quick").innerHTML = t("everyday").map((s, i) => `<button class="qt" data-say="${esc(s)}" data-fixed="1"><span class="qi">${qicon(i)}</span><span>${esc(t("everydayShort")[i])}</span></button>`).join("")
    + `<button class="qt more" id="openSheet" aria-haspopup="dialog"><span class="qi">${qicon(5)}</span><span>${esc(t("mySent"))}</span></button>`;
  const saved = [...savedExtra];
  $("savedList").innerHTML = saved.length ? saved.map(row).join("") : `<p class="empty">${t("savedEmpty")}</p>`;
  $("recentList").innerHTML = recentSaid.length ? recentSaid.slice(0, 3).map(row).join("") : `<p class="empty">${t("recentEmpty")}</p>`;
}
/* My words: tap a word (or its pencil) to change it in the form below; ✕ deletes it */
let editingWord = -1;
function renderDict(nw) {
  $("dictList").innerHTML = dict.map((d, i) => `<div class="dict${i === nw ? " new" : ""}${i === editingWord ? " editing" : ""}"><button class="dict-edit" data-editword="${i}" aria-label="${t("editWord")} ${esc(d.w)}"><b>${esc(d.w)}</b><br><span>${esc(d.m || "")}</span></button><button class="del" data-editword="${i}" aria-label="${t("editWord")} ${esc(d.w)}">✎</button><button class="del" data-del="${i}" aria-label="${t("del")} ${esc(d.w)}">✕</button></div>`).join("");
}
function wordFormMode() {
  const editing = editingWord >= 0;
  $("wordFormTitle").textContent = editing ? t("editWord") : t("addWord");
  $("saveWord").textContent = editing ? t("saveChanges") : t("save");
  $("cancelWord").hidden = !editing;
}
function startEditWord(i) {
  editingWord = i; $("newWord").value = dict[i].w; $("newMeaning").value = dict[i].m || "";
  wordFormMode(); renderDict();
  $("main").scrollTo({ top: $("main").scrollHeight, behavior: "smooth" }); // scroll only the page area, not the whole app
  $("newWord").focus({ preventScroll: true });
}
function stopEditWord() { editingWord = -1; $("newWord").value = $("newMeaning").value = ""; wordFormMode(); renderDict(); }
function renderChips() {
  $("chips").innerHTML = chips.map(w => `<button class="chip" data-chip="${esc(w)}">${esc(w)}</button>`).join("");
}
function remember(text) { changeData("v17-recent", { text }).catch(errorNotice); }
function toast(msg) { const el = $("toast"); el.textContent = msg; el.classList.add("on"); clearTimeout(el._t); el._t = setTimeout(() => el.classList.remove("on"), 2200); }

/* ---------- navigation (‹ › history, bottom tabs) ---------- */
let tab = "home", view = "home", hist = ["home"], hpos = 0, navMoving = false;
function show(id, push) {
  if (view === "listen" && id !== "listen") cancelVoice();
  if (view === "choose" && id !== "choose" && id !== "speak") cancelSearch();
  if (id !== "speak") playback.stop();
  document.querySelectorAll(".view").forEach(v => v.classList.remove("on", "push"));
  const el = $("v-" + id); el.classList.add("on"); if (push) el.classList.add("push");
  view = id; $("main").scrollTop = 0;
  if (!navMoving) { hist = hist.slice(0, hpos + 1); if (hist[hpos] !== id) { hist.push(id); hpos++; } }
  updateNav();
}
function goTab(name) {
  tab = name;
  document.querySelectorAll(".tab").forEach(b => b.dataset.tab === name ? b.setAttribute("aria-current", "page") : b.removeAttribute("aria-current"));
  show(name);
}
function updateNav() {
  $("navBack").disabled = hpos <= 0; $("navFwd").disabled = hpos >= hist.length - 1;
  // ‹ › only off the main page: on Say home every feature is already one tap away
  const home = view === "home";
  document.querySelector(".navpair").classList.toggle("off", home);
  document.querySelector(".navpair").setAttribute("aria-hidden", String(home));
  if (home) { $("navBack").tabIndex = -1; $("navFwd").tabIndex = -1; } else { $("navBack").removeAttribute("tabindex"); $("navFwd").removeAttribute("tabindex"); }
}
function navGo(d) {
  const n = hpos + d; if (n < 0 || n >= hist.length) return;
  let id = hist[n];
  if (id === "listen") id = "home";                 // never re-open the microphone by going back
  if (id === "speak" && !$("bubble").textContent) id = "home";
  hpos = n; navMoving = true;
  if (id === "home" || id === "words") goTab(id); else show(id, true);
  if (id === "choose") renderChoose();
  navMoving = false; updateNav();
}

/* ---------- Talk: real recording, sent to Java for speech-to-text ---------- */
let voiceJob = null, voiceRun = 0, voiceMode = "idle";
function listenText() {
  const titles = { starting: t("startingMic"), recording: t("listenTitle"), processing: t("processing") };
  $("listenTitle").textContent = titles[voiceMode] || t("listenTitle");
  $("listenSub").textContent = voiceMode === "recording" ? t("listenSub") : "";
  $("listenWave").classList.toggle("idle", voiceMode !== "recording");
  $("listenDone").disabled = voiceMode !== "recording";
  if (voiceMode !== "done") $("heard").innerHTML = `<span class="${voiceMode === "processing" ? "proc" : "ph"}">${voiceMode === "processing" ? t("processing") : t("heardPh")}</span>`;
}
function cancelVoice() { voiceRun++; const job = voiceJob; voiceJob = null; voiceMode = "idle"; job?.cancel(); }
/* voice hints come from copy.js; it still calls Quick say "Quick needs" */
const voiceHint = hint => window.MyWordsCopy.translate(hint, lang).replace(/quick needs|keperluan harian|常用需求/i, t("quickTitle"));
const BrowserSR = window.SpeechRecognition || window.webkitSpeechRecognition;
let serverTalk = null;                 // null = not checked yet; true when Java has Gemini speech-to-text
async function serverTalkReady() {
  if (serverTalk !== null) return serverTalk;
  try { const r = await fetch("/api/v1-transcribe", { credentials: "same-origin" }); serverTalk = r.ok && (await r.json()).available === true; }
  catch { serverTalk = false; }
  return serverTalk;
}
function heardWords(text) {
  return text.trim().split(/\s+/).filter(Boolean).map(w => `<span class="w">${esc(w)}</span>`).join(" ");
}
function talkDone(run, transcript, hint) {
  if (run !== voiceRun) return;
  voiceJob = null; voiceMode = "done";
  if (transcript && hint === "transcribed") {
    $("heard").innerHTML = heardWords(transcript);
    mood("avListen", "happy");
    setTimeout(() => { if (view === "listen" && run === voiceRun) choose(transcript); }, 700);
  } else {
    openType(voiceHint(hint), transcript);
  }
}
/* Talk without the server: the browser's own speech recognition (Chrome, Edge, Safari) */
function browserListen(run) {
  const rec = new BrowserSR();
  rec.lang = { en: "en-MY", ms: "ms-MY", zh: "zh-CN" }[lang];
  rec.interimResults = true; rec.continuous = true; rec.maxAlternatives = 1;
  let text = "", error = "", limit;
  // some browsers never start (no mic, blocked service): don't leave the Listen screen hanging
  const noStart = setTimeout(() => { if (run === voiceRun && voiceMode === "starting") { voiceRun++; try { rec.abort(); } catch {} talkDone(voiceRun, "", "voiceFailed"); } }, 8000);
  rec.onstart = () => {
    clearTimeout(noStart);
    if (run !== voiceRun) return;
    voiceMode = "recording"; listenText(); mood("avListen", "listening");
    limit = setTimeout(() => rec.stop(), 60000);
  };
  rec.onresult = e => {
    if (run !== voiceRun) return;
    text = [...e.results].map(r => r[0].transcript).join(" ").replace(/\s+/g, " ").trim();
    if (text) $("heard").innerHTML = heardWords(text);
  };
  rec.onerror = e => { error = e.error; };
  rec.onend = () => {
    clearTimeout(limit); clearTimeout(noStart);
    if (run !== voiceRun) return;
    const hint = text ? "transcribed"
      : error === "not-allowed" || error === "service-not-allowed" || error === "audio-capture" ? "voiceBlocked"
      : error === "network" ? "voiceOffline" : "voiceEmpty";
    talkDone(run, text.slice(0, 300), hint);
  };
  try { localAudio.stopFeedback(); rec.start(); } catch { talkDone(run, "", "voiceFailed"); }
  return { stop: () => { voiceMode = "processing"; listenText(); rec.stop(); }, cancel: () => rec.abort() };
}
async function startTalk() {
  if (!sharingAllowed("ai")) { openType(t("talkNeedsAi")); return; }
  playback.stop();
  show("listen", true); mood("avListen", "listening");
  const run = ++voiceRun; voiceMode = "starting"; listenText();
  if (!(await serverTalkReady())) {
    if (run !== voiceRun || !sharingAllowed("ai")) return;
    if (BrowserSR) { voiceJob = browserListen(run); return; }
    talkDone(run, "", "voiceUnsupported"); return;
  }
  if (run !== voiceRun || !sharingAllowed("ai")) return;
  voiceJob = speech.record(active => {
    if (run !== voiceRun) return;
    voiceMode = active ? "recording" : "processing"; listenText();
    mood("avListen", active ? "listening" : "thinking");
  }, (transcript, hint) => {
    if (run !== voiceRun) return;
    // Gemini is busy or out of quota: try the browser's own recognition instead of giving up
    if (!transcript && hint === "voiceOffline" && BrowserSR && navigator.onLine) {
      serverTalk = false; voiceJob = browserListen(run); return;
    }
    talkDone(run, transcript, hint);
  }, async () => {
    await backend.session();
    if (!sharingAllowed("ai")) throw new Error("Online assistance is paused.");
  });
}

/* ---------- Type ---------- */
function openType(note, words) {
  show("type", true);
  $("typeNote").hidden = !note; $("typeNote").textContent = note || "";
  if (words != null) $("typed").value = words;
  $("typed").focus();
}

/* ---------- Choose: real sentence suggestions from Java ---------- */
let lastWords = "", search = null, result = null;
function cancelSearch() {
  if (!search) return;
  const { controller, turn } = search; search = null; controller.abort();
  backend.post("v1-cancel", { turn }).catch(() => {});
}
let askLanguage = "";              // one-off language from "Speak in"; not saved
async function choose(words, { retry = false, language = "" } = {}) {
  const entered = words;
  words = words.trim();
  if (!words) return;
  if (!retry) askLanguage = language;
  const previous = result?.request || "";
  lastWords = words;
  cancelSearch();
  const job = { controller: new AbortController(), turn: crypto.randomUUID() };
  search = job; result = null;
  if (view !== "choose") show("choose", true);
  mood("avChoose", "thinking"); renderChoose();
  try {
    const settingsNow = { language: lang, suggestionLanguage: askLanguage || "match", managed: true, retry, previous };
    const r = await backend.suggest(words, settingsNow, sharingAllowed("ai") ? "allowed" : "offline", job.turn, job.controller.signal);
    if (search !== job) return;
    result = r; lastWords = r.words;
  } catch (e) {
    if (search !== job) return;
    if (e.status >= 400 && e.status < 500) {
      search = null; mood("avChoose", ""); openType(e.serverMessage || t("invalidWords"), entered); return;
    }
    if (retry) {
      search = null; mood("avChoose", "");
      openType(e.serverMessage || t("serverUnavailable"), words); return;
    }
    // With no Java response, present static Quick say buttons and the communicator's own words.
    result = { failed: true, error: e.serverMessage, common: true, candidates: t("everyday").slice(0, 3)
      .map(text => ({ text, source: "LOCAL", language: lang })) };
  }
  search = null;
  mood("avChoose", "");
  renderChoose();
}
function renderChoose() {
  const loading = !!search;
  const list = loading ? [] : result?.candidates || [];
  $("chooseTitle").textContent = loading ? t("finding") : result?.common ? t("noCloseMatch") : list.length ? t("chooseTitle") : t("noMatches");
  $("chooseSub").textContent = loading ? "" : list.length ? t("chooseSub") : "";
  let note = "";
  if (!loading && result) {
    if (result.failed) note = result.error || t("serverUnavailable");
    else if (!sharingAllowed("ai")) note = t("aiOffNote");
    else if (result.assistance === "offline") note = navigator.onLine ? t("aiDownNote") : t("offlineNote");
    if (result.message && result.action !== "fallback") note = result.message + (note ? " " + note : "");
  }
  $("chooseNote").hidden = !note; $("chooseNote").textContent = note;
  const answers = !loading && result?.answers?.length ? result.answers : [];
  $("clarify").hidden = !answers.length;
  $("clarify").innerHTML = answers.map(a => `<button class="chip" data-answer="${esc(a)}">${esc(a)}</button>`).join("");
  const src = { AI: "sourceAi", SAVED: "sourceSaved", LOCAL: "sourceLocal", BUILTIN: "sourceLocal" };
  $("cards").innerHTML = loading
    ? `<div class="loading" role="status"><i></i><i></i><i></i></div>`
    : list.map(c => `<button class="card" data-say="${esc(c.text)}" data-lang="${c.language || ""}">${spk}<span><span lang="${{ en: "en-MY", ms: "ms-MY", zh: "zh-MY" }[c.language] || ""}">${esc(c.text)}</span><span class="src">${t(src[c.source] || "sourceLocal")}</span></span></button>`).join("")
      + `<button class="card plain" data-say="${esc(lastWords)}"><span>${t("asIs")}<span class="note">“${esc(lastWords)}”</span></span></button>`;
  $("tryAgain").hidden = loading;
}
function tryAgain() {
  if (search) return;
  if (result?.canRetry) choose(lastWords, { retry: true });
  else openType(t("noMoreRetry"), lastWords);
}

/* ---------- Speak: read the chosen sentence out loud ---------- */
let saying = null;            // { text, language, fixed, turn }
let ttsServer = null;         // false when Java says the ILMU voice is off: use the phone voice straight away
const onlineVoice = () => sharingAllowed("voice") && navigator.onLine && ttsServer !== false;
playback.available().then(ok => { ttsServer = ok; });
function say(text, language, fixed, turn = null) {
  $("sheet").classList.remove("on");
  language = language || speech.speechLanguage(text, lang);
  saying = { text, language, fixed: !!fixed, turn };
  show("speak", true);
  const b = $("bubble"); b.textContent = text; b.style.animation = "none"; void b.offsetWidth; b.style.animation = "";
  $("saveSay").setAttribute("aria-pressed", savedExtra.includes(text));
  seg("out", ["en", "ms", "zh"].includes(language) ? language : lang);
  remember(text);
  speakNow();
}
function speakNow() {
  const job = saying; if (!job) return;
  playback.stop();
  mood("avSpeak", ""); $("speakStatus").textContent = t("speaking");
  const online = onlineVoice();
  const phrase = { text: job.text, language: job.language, voice: voice === "f" ? "female" : "male", origin: job.fixed ? "quick" : "final" };
  playback.speak(phrase, online, status => {
    if (saying !== job) return;
    if (status === "speaking" || status === "audioUsingDevice") { mood("avSpeak", "speaking"); $("speakStatus").textContent = t("speaking"); }
    else if (status === "spoken") { mood("avSpeak", "happy"); burst("avSpeak"); $("speakStatus").textContent = t("said"); }
    else if (status === "audioUnavailable") { mood("avSpeak", ""); $("speakStatus").textContent = window.MyWordsCopy.translate("voiceUnavailable", lang); }
  });
}
/* "Speak in": ready sentences switch language directly; other sentences are made again in that language */
async function speakIn(to) {
  const job = saying;
  if (!job) return;
  try {
    const reply = await backend.post("v17-language", { text: job.text, language: to, request: job.turn?.request || "" });
    if (job !== saying || view !== "speak") return;
    if (reply.text) { say(reply.text, to, true); return; }
    if (lastWords && job.turn === result && reply.regenerate) { toast(t("newLang")); choose(lastWords, { language: to }); return; }
  } catch { /* Device playback of the current sentence remains available. */ }
  if (job === saying && view === "speak") { seg("out", saying.language); toast(t("noTranslate")); }
}

/* ---------- Emergency contacts (stored by Java, up to 5, main first) ---------- */
async function loadContacts() {
  try {
    const s = await backend.session(); sessionPartner = s.partner;
    const plan = await backend.post("v17-contacts");
    if (paused) return;
    callPlan = plan;
    contacts = plan.contacts;
  } catch { /* server not reachable: keep what we had */ }
  paint();
}
const initial = n => esc((n || "?").trim()[0].toUpperCase());
const tel = c => "tel:" + c.phone.replace(/[^0-9+]/g, "");
function renderContacts() {
  const m = contacts[0];
  $("mainContact").classList.toggle("none", !m);
  $("mainContact").innerHTML = m
    ? `<div class="face">${initial(m.name)}</div><b>${esc(m.name)}</b><small class="sub">${m.role ? esc(m.role) + " · " : ""}${esc(m.phone)}</small><br><span class="tag">${t("mainTag")}</span>
       <div class="acts"><a href="${tel(m)}">${t("callShort")}</a><button data-remove="${m.id}">${t("remove")}</button></div>`
    : `<div class="face">☎️</div><b>${t("noMain")}</b><p class="sub" style="margin-top:6px">${t("addFirst")}</p>`;
  $("othersH").hidden = contacts.length < 2;
  $("otherContacts").innerHTML = contacts.slice(1).map((c, i) => `<div class="contact"><span class="pic">${initial(c.name)}</span><div><b>${esc(c.name)}</b> <small>${esc(c.role)}</small><br><small>${esc(c.phone)}</small>
      <div class="acts"><button data-main="${c.id}">${t("makeMain")}</button><a href="${tel(c)}">${t("callShort")}</a><button data-remove="${c.id}">${t("remove")}</button></div></div></div>`).join("")
    + `<button class="add" id="addContact" ${callPlan.atCapacity ? "disabled" : ""}>${callPlan.atCapacity ? t("full") : "+ " + t("addContact")(contacts.length)}</button>`;
}
async function contactAction(action, fields, okMsg) {
  try { await backend.session(); await backend.post(action, fields); if (okMsg) toast(okMsg); }
  catch (e) { toast(e.serverMessage || t("serverUnavailable")); throw e; }
  finally { await loadContacts(); }
}

/* ---------- Emergency call: 3-second countdown, then the phone dials ---------- */
let activeCallPlan, callT = [], siren = null;
function stopCallTimers() { callT.forEach(clearTimeout); callT = []; playback.stop(); }
function closeCall() { stopCallTimers(); stopSiren(); $("calling").classList.remove("on"); }
function callPerson(id, now) {
  if (!now) activeCallPlan = callPlan;
  const c = id === "999" ? activeCallPlan.emergency : activeCallPlan.contacts.find(person => person.id === id);
  if (!c) { toast(t("noContacts")); show("sos", true); return; }
  stopCallTimers();
  $("callingFace").textContent = id === "999" ? "🚑" : (c.name[0] || "?").toUpperCase();
  $("callingName").textContent = c.name; $("callingNum").textContent = c.phone;
  $("calling").classList.add("on");
  if (now) { connect(c); return; }
  let n = activeCallPlan.countdown;
  startSiren(n + 0.2); if (navigator.vibrate) navigator.vibrate([400, 150, 400, 150, 400]);
  $("calling").dataset.state = "count"; $("countNum").textContent = n; $("cancelCall").focus();
  const tick = () => { n--; if (n <= 0) connect(c); else { $("countNum").textContent = n; callT.push(setTimeout(tick, 1000)); } };
  callT.push(setTimeout(tick, 1000));
}
function connect(c) {
  stopSiren();
  $("calling").dataset.state = "call";
  $("emMsg").textContent = emergencyText;
  $("smsLink").hidden = !c.sms;
  if (c.sms) $("smsLink").href = "sms:" + c.phone.replace(/[^0-9+]/g, "") + "?body=" + encodeURIComponent(emergencyText);
  $("callOthers").innerHTML = activeCallPlan.contacts.filter(person => person.id !== c.id)
    .map(person => `<button data-switch="${esc(person.id)}">${esc(person.name)}</button>`).join("")
    + (c.sms && activeCallPlan.emergency ? '<button data-switch="999">🚑 999</button>' : "");
  const next = activeCallPlan.contacts.find(person => person.id === c.next);
  $("callNext").hidden = !next;
  if (next) { $("callNext").textContent = t("noAnswer")(next.name); $("callNext").onclick = () => callPerson(next.id, true); }
  $("hang").focus();
  const dial = document.createElement("a");
  dial.href = tel(c); dial.click();
}
function sayEmergency() {
  playback.stop();
  playback.speak({ text: emergencyText, language: lang, voice: voice === "f" ? "female" : "male", origin: "quick" }, onlineVoice(), () => {});
}
/* two-tone wailing siren, made in the browser (no sound file needed) */
function startSiren(sec) {
  stopSiren();
  try {
    const ac = new (window.AudioContext || window.webkitAudioContext)(), t0 = ac.currentTime;
    const o = ac.createOscillator(), o2 = ac.createOscillator(), f = ac.createBiquadFilter(), g = ac.createGain();
    o.type = "sawtooth"; o2.type = "square"; f.type = "lowpass"; f.frequency.value = 2600;
    for (let x = 0; x < sec; x += 0.9) {
      o.frequency.setValueAtTime(650, t0 + x); o.frequency.linearRampToValueAtTime(1350, t0 + x + 0.45); o.frequency.linearRampToValueAtTime(650, t0 + x + 0.9);
      o2.frequency.setValueAtTime(325, t0 + x); o2.frequency.linearRampToValueAtTime(675, t0 + x + 0.45); o2.frequency.linearRampToValueAtTime(325, t0 + x + 0.9);
    }
    g.gain.setValueAtTime(0.0001, t0); g.gain.exponentialRampToValueAtTime(0.32, t0 + 0.06);
    g.gain.setValueAtTime(0.32, t0 + sec - 0.15); g.gain.exponentialRampToValueAtTime(0.0001, t0 + sec);
    o.connect(f); o2.connect(f); f.connect(g).connect(ac.destination);
    o.start(t0); o2.start(t0); o.stop(t0 + sec + 0.05); o2.stop(t0 + sec + 0.05);
    o.onended = () => { try { ac.close(); } catch (e) {} };
    siren = { ac, o, o2 };
  } catch (e) {}
}
function stopSiren() { if (!siren) return; try { siren.o.stop(); siren.o2.stop(); siren.ac.close(); } catch (e) {} siren = null; }

/* ---------- consent (AI suggestions + online voice) ---------- */
function stopSharing(scope) {
  if (scope === "ai") {
    cancelVoice(); cancelSearch();
    if (view === "listen") openType(t("talkNeedsAi"));
    if (view === "choose") openType("", lastWords);
  } else playback.stop();
}

async function setConsent(scope, automatic = false) {
  const button = $(scope === "ai" ? "aiToggle" : "ttsToggle");
  if (button.disabled || !consentScope) return;
  let mark = withdrawalMark(scope);
  const pending = mark.startsWith("pending:");
  const pendingRevision = pending ? mark.split(":")[2] : "";
  const on = !pending && (mark.startsWith("off:") || me[scope] !== true);
  // An automatic retry must reuse the original revision, including after reload.
  const revision = automatic ? pendingRevision : consentRevisions[scope];
  if (!revision) return;
  if (on && !journalAvailable) { toast(t("journalUnavailable")); return; }
  button.disabled = true;
  if (!on) {
    if (!pending || pendingRevision !== revision) {
      mark = "pending:" + crypto.randomUUID() + ":" + revision;
      setWithdrawalMark(scope, mark);
    }
    stopSharing(scope); paint();
  }
  try {
    const state = await changeData("v17-settings", { [scope]: on, [scope + "Revision"]: revision });
    acknowledgeWithdrawal(scope, mark, state.settings?.[scope]);
    paint();
  } catch (e) {
    if (e.status === 409) {
      const fresh = await backend.post("v17-state").catch(() => null);
      if (fresh) {
        applyData(fresh);
        if (!on && fresh.settings?.[scope] === false) {
          acknowledgeWithdrawal(scope, mark, false);
          paint();
          return;
        }
      }
      errorNotice(e);
      return;
    }
    if (on) errorNotice(e);
    else toast(t("withdrawPending"));
  } finally {
    button.disabled = false;
  }
}

function reconcileWithdrawals() {
  if (paused) return;
  for (const scope of ["ai", "voice"]) setConsent(scope, true);
}

/* ---------- events ---------- */
function playFeedback(kind) {
  if (view !== "listen" && !playback.isSpeaking()) localAudio.feedback(kind);
}

// Capture the activation before an introduction control redraws itself.
document.addEventListener("click", e => {
  const control = e.target.closest("button, #pConsent");
  if (!e.isTrusted || !control || control.matches(":disabled, [aria-disabled='true']")) return;
  if (control.closest("#meet, #v-home, #sheet, header, #tabs") || control.id === "closeMenu") playFeedback("tap");
}, { capture: true });

$("goTalk").onclick = startTalk;
$("goType").onclick = () => openType("", null);
$("listenDone").onclick = () => voiceJob?.stop();
$("listenType").onclick = () => { cancelVoice(); openType("", null); };
$("listenCancel").onclick = () => { cancelVoice(); goTab("home"); };
$("makeBtn").onclick = () => {
  const words = $("typed").value;
  if (words.trim()) choose(words);
  else { $("typed").focus(); $("typed").animate([{ transform: "translateX(-6px)" }, { transform: "translateX(6px)" }, { transform: "none" }], { duration: 250 }); }
};
$("tryAgain").onclick = tryAgain;
$("repeat").onclick = speakNow;
$("wrong").onclick = async () => {
  const job = saying, previous = job?.turn;
  if (!previous?.request) { goTab("home"); return; }
  if (previous !== result) { openType(t("invalidWords"), lastWords); return; }
  try {
    const reply = await backend.post("v17-dismiss", { request: previous.request, text: job.text });
    if (saying !== job || result !== previous || view !== "speak") return;
    result = { ...previous, common: reply.common, canRetry: reply.canRetry,
      candidates: reply.suggestions.map(c => ({ ...c, language: speech.speechLanguage(c.text, lang) })) };
    show("choose", true); renderChoose();
  } catch (e) { errorNotice(e); }
};
$("finish").onclick = () => { saying = null; $("bubble").textContent = ""; goTab(tab); };
$("homeSos").onclick = () => callPerson(contacts[0]?.id);
$("hang").onclick = $("cancelCall").onclick = () => closeCall();
$("sayAloud").onclick = sayEmergency;
$("loud").onclick = () => { playback.stop(); startSiren(5); toast(t("chimed")); };
$("chime").onclick = () => { const b = $("chime"); b.classList.remove("ring"); void b.offsetWidth; b.classList.add("ring"); startSiren(3); toast(t("chimed")); };
$("navBack").onclick = () => navGo(-1); $("navFwd").onclick = () => navGo(1);
$("saveSay").onclick = async () => {
  const text = $("bubble").textContent;
  try {
    await changeData("v17-save", { text });
    if ($("bubble").textContent === text) $("saveSay").setAttribute("aria-pressed", "true");
    toast(t("savedOk"));
  } catch (e) { errorNotice(e); }
};
$("saveWord").onclick = async () => {
  const term = $("newWord").value.trim(), meaning = $("newMeaning").value.trim();
  if (!term) { $("newWord").focus(); return; }
  const id = dict[editingWord]?.id || "";
  const button = $("saveWord");
  button.disabled = true;
  try {
    await changeData("v17-word-save", { id, term, meaning });
    playFeedback("save");
    stopEditWord(); renderDict(id ? dict.findIndex(d => d.id === id) : 0);
    toast(t("wordSaved"));
  } catch (e) { errorNotice(e); }
  finally { button.disabled = false; }
};
$("cancelWord").onclick = stopEditWord;
$("contactForm").addEventListener("submit", async e => {
  e.preventDefault();
  const f = e.target, err = $("contactErr"); err.hidden = true;
  const btn = f.querySelector("[type=submit]"); btn.disabled = true;
  try {
    await backend.post("partner-add", {
      name: f.elements.name.value.trim(), role: f.elements.role.value.trim() || "Emergency contact",
      phone: f.elements.phone.value.trim(), category: "Family", callPhrase: "", tone: "" });
    f.reset(); f.hidden = true; toast(t("contactSaved"));
  } catch (ex) { err.textContent = ex.serverMessage || t("serverUnavailable"); err.hidden = false; }
  finally { btn.disabled = false; loadContacts(); }
});
$("contactCancel").onclick = () => { $("contactForm").reset(); $("contactForm").hidden = true; };

document.addEventListener("click", async e => {
  if (e.target.closest("#openSheet")) { $("sheet").classList.add("on"); setTimeout(() => $("sheetClose").focus(), 50); return; }
  if (e.target === $("sheet") || e.target.closest("#sheetClose")) { $("sheet").classList.remove("on"); return; }
  if (e.target.closest("#logout")) { logout(); return; }
  if (e.target.closest("#addContact")) { $("contactForm").hidden = false; $("contactForm").elements.name.focus(); return; }
  const ch = e.target.closest("[data-chip]"); if (ch) { const ta = $("typed"); ta.value = (ta.value.trim() + " " + ch.dataset.chip).trim(); return; }
  const an = e.target.closest("[data-answer]"); if (an) { $("typed").value = an.dataset.answer; choose(an.dataset.answer); return; }
  const ew = e.target.closest("[data-editword]"); if (ew) { startEditWord(+ew.dataset.editword); return; }
  const dl = e.target.closest("[data-del]");
  if (dl) {
    const id = dict[+dl.dataset.del]?.id;
    if (!id) return;
    const editingId = dict[editingWord]?.id;
    try {
      await changeData("v17-word-delete", { id });
      if (editingId === id) stopEditWord();
      else { editingWord = dict.findIndex(d => d.id === editingId); renderDict(); }
      toast(t("deleted"));
    } catch (e) { errorNotice(e); }
    return;
  }
  const s = e.target.closest("[data-say]");
  if (s) {
    const turn = view === "choose" && s.closest("#cards") && result?.request ? result : null;
    say(s.dataset.say, s.dataset.fixed ? lang : s.dataset.lang, !!s.dataset.fixed, turn);
    return;
  }
  const tb = e.target.closest("[data-tab]"); if (tb) { goTab(tb.dataset.tab); return; }
  const sw = e.target.closest("[data-switch]"); if (sw) { callPerson(sw.dataset.switch, true); return; }
  const mk = e.target.closest("[data-main]");
  if (mk) { const c = contacts.find(x => x.id === mk.dataset.main); contactAction("call-target", { partner: mk.dataset.main }, t("mainTag") + ": " + (c?.name || "")).catch(() => {}); return; }
  const rm = e.target.closest("[data-remove]");
  if (rm) {
    if (rm.dataset.remove === sessionPartner) return;
    if (rm.dataset.sure !== "1") { rm.dataset.sure = "1"; rm.textContent = t("removeSure"); rm.classList.add("danger"); return; }
    contactAction("partner-delete", { partner: rm.dataset.remove }, t("contactRemoved")).catch(() => {});
  }
});

/* drawer */
function drawer(open) { $("app").classList.toggle("open", open); $("menu").setAttribute("aria-expanded", open); if (open) $("closeMenu").focus(); }
$("menu").onclick = () => drawer(true); $("closeMenu").onclick = $("scrim").onclick = () => drawer(false);
addEventListener("keydown", e => { if (e.key === "Escape") { drawer(false); closeCall(); $("sheet").classList.remove("on"); } });
$("toContacts").onclick = () => { drawer(false); show("sos", true); loadContacts(); };
$("aiToggle").onclick = () => setConsent("ai");
$("ttsToggle").onclick = () => setConsent("voice");
function seg(group, val) {
  document.querySelectorAll(`[data-group="${group}"]`).forEach(options => {
    options.querySelectorAll("button").forEach((button, index) => {
      const selected = button.dataset.v === val;
      button.setAttribute("aria-pressed", selected);
      if (selected && options.classList.contains("seg-slide")) options.style.setProperty("--selected-segment", index);
    });
  });
}
document.querySelectorAll("[data-group] button").forEach(b => b.onclick = e => {
  const options = b.parentElement;
  const g = options.dataset.group, v = b.dataset.v;
  if (options.classList.contains("seg-slide")) {
    if (b.getAttribute("aria-pressed") === "true") return;
    if (e.isTrusted) playFeedback("slide");
  }
  if (g === "out") { seg(g, v); speakIn(v); }
  if (g === "lang") {
    if (!me.introDone) {
      lang = v; paintPreferences(); paint(); meetPaint();
    } else changeData("v17-settings", { locale: v }).then(meetPaint).catch(errorNotice);
  }
  if (g === "size") changeData("v17-settings", { size: SIZE_OF[v] }).catch(errorNotice);
});

/* Sign out pauses the guest in Java. The original cookie can resume it on onboarding. */
async function logout() {
  drawer(false); cancelVoice(); cancelSearch(); closeCall(); playback.stop();
  await dataJob.catch(() => {});
  try { await backend.logout(); } catch (e) { errorNotice(e); return; }
  paused = true;
  consentScope = "";
  localWithdrawal.ai = localWithdrawal.voice = "";
  me.introDone = false;
  $("pConsent").checked = false;
  contacts = []; callPlan = { contacts, countdown: 3, atCapacity: false }; result = null; lastWords = ""; savedExtra = []; recentSaid = []; dict = []; chips = [];
  goTab("home"); hist = ["home"]; hpos = 0; updateNav();
  openMeet(0);
}

/* ---------- MEET: the little you introduces the app ---------- */
let step = 0, loop = [], gender = me.gender || "";
const STEPS = 5, PROFILE = 3;
function clearLoop() { loop.forEach(clearTimeout); loop = []; }
function reveal(el, text) {
  const zh = lang === "zh", parts = zh ? [...text] : text.split(/(?<= )/), gap = zh ? 40 : 90;
  el.innerHTML = parts.map((w, i) => `<span class="wd" style="animation-delay:${i * gap}ms">${esc(w)}</span>`).join("");
}
function demo() {
  const box = $("demoWords"), bub = $("meetSay");
  box.classList.remove("fly"); box.innerHTML = ""; bub.classList.remove("show"); mood("avMeet", "");
  t("demoWords").forEach((w, i) => loop.push(setTimeout(() => box.insertAdjacentHTML("beforeend", `<span class="dw">${esc(w)}</span>`), 400 + i * 500)));
  loop.push(setTimeout(() => box.classList.add("fly"), 2100));
  loop.push(setTimeout(() => { bub.textContent = t("i2s"); bub.classList.add("show"); mood("avMeet", "speaking"); }, 2600));
  loop.push(setTimeout(() => { mood("avMeet", "happy"); burst("avMeet"); }, 4800));
  loop.push(setTimeout(demo, 7000));
}
function renderGender() {
  const html = ["m", "f"].map((g, i) => `<button type="button" data-g="${g}" aria-pressed="${gender === g}">${t("genders")[i]}</button>`).join("");
  $("optGender").innerHTML = html; // asked once, while making the avatar
}
/* one place sets gender: the avatar, the reading voice and the saved profile all follow it */
function setGender(g, fromHair) {
  gender = g; $("meetSkip").style.visibility = step === PROFILE ? "hidden" : "";
  if (!fromHair) { if (g === "m" && look.hair === "tudung") look.hair = "short"; if (!me.introDone) look.hair = g === "m" ? "short" : "bun"; }
  renderGender(); buildOptions(); drawAvatars(); mood("avMeet", "happy"); checkProfile();
}
function checkProfile() {
  const ok = !!($("pName").value.trim() && $("pConsent").checked);
  const atLook = step === STEPS - 1, needG = atLook && !gender; // Male/Female is chosen with the avatar, it decides the voice
  $("meetNext").disabled = (step === PROFILE && !ok) || needG;
  $("pNeed").hidden = step !== PROFILE || ok; $("bNeed").hidden = !needG;
}
function swatch(list, key, box, names) {
  $(box).innerHTML = list.map((c, i) => `<button class="sw-btn" style="background:${c}" aria-label="${names[i]}" title="${names[i]}" aria-pressed="${look[key] === c}" data-k="${key}" data-v="${c}"></button>`).join("");
}
function buildOptions() {
  swatch(SKINS, "skin", "optSkin", t("skinNames")); swatch(COLOURS, "color", "optColour", t("colourNames"));
  $("optHair").innerHTML = HAIRS.map((h, i) => `<button class="pick" data-k="hair" data-v="${h}" aria-pressed="${look.hair === h}">${t("hairs")[i]}</button>`).join("");
  $("optGlasses").innerHTML = [[false, "no"], [true, "yes"]].map(([v, k]) => `<button class="pick" data-k="glasses" data-v="${v}" aria-pressed="${look.glasses === v}">${t(k)}</button>`).join("");
}
function meetPaint() {
  if ($("meet").classList.contains("gone")) return;
  clearLoop();
  $("meet").dataset.step = step;
  reveal($("meetH"), t("meetH")[step]); $("meetP").textContent = t("meetP")[step];
  $("meetNext").textContent = step === STEPS - 1 ? t("thatsMe") : t("next");
  $("meetBar").style.width = ((step + 1) / STEPS * 100) + "%";
  $("profile").classList.toggle("on", step === PROFILE); $("meet").classList.toggle("profiling", step === PROFILE);
  $("builder").classList.toggle("on", step === STEPS - 1); $("meet").classList.toggle("building", step === STEPS - 1); buildOptions();
  $("meetSkip").style.visibility = step === PROFILE || (step === STEPS - 1 && !gender) ? "hidden" : ""; renderGender(); checkProfile();
  $("demoCalling").textContent = t("callingWho")(contacts[0]?.name || t("demoWords")[0]);
  mood("avMeet", step === 0 ? "happy" : "");
  if (step === 1) demo();
}
async function closeMeet() {
  const button = $("meetNext");
  const observedRevisions = consentRevisions;
  button.disabled = true;
  $("meetSkip").disabled = true;
  try {
    const fields = { ...look, gender, intro: true, locale: lang };
    if (!me.introDone || $("pConsent").checked) {
      if (!$("pConsent").checked) { step = PROFILE; meetPaint(); return; }
      Object.assign(fields, { name: $("pName").value.trim(), ai: true, voice: true });
    }
    const priorWithdrawal = {};
    const saved = await changeData("v17-settings", fields, async () => {
      backend.resumeDemo();
      await backend.session();
      const state = await backend.post("v17-state");
      initializeConsentScope(state.consentScope);
      paused = false;
      // Reconcile queued withdrawals separately, without refreshing their revisions.
      for (const scope of ["ai", "voice"]) {
        const mark = withdrawalMark(scope);
        if (mark.startsWith("pending:")) delete fields[scope];
        if (scope in fields) {
          priorWithdrawal[scope] = mark;
          fields[scope + "Revision"] = observedRevisions[scope] ?? state[scope + "Revision"];
        }
      }
    });
    for (const scope of Object.keys(priorWithdrawal)) {
      acknowledgeWithdrawal(scope, priorWithdrawal[scope], saved.settings?.[scope]);
    }
    hideMeet();
    reconcileWithdrawals();
    loadContacts();
  } catch (e) {
    if (e.status === 409) await backend.post("v17-state").then(readConsentRevisions).catch(() => {});
    errorNotice(e);
  }
  finally { $("meetSkip").disabled = false; checkProfile(); }
}

function hideMeet() {
  clearLoop();
  $("meet").classList.add("gone"); $("meet").setAttribute("aria-hidden", "true");
  $("pName").value = me.name;
  $("pConsent").checked = false;
  drawAvatars(); paint();
  setTimeout(() => { mood("avHome", "happy"); burst("avHome"); }, 500);
  $("goTalk").focus();
}
$("optGender").addEventListener("click", e => { const b = e.target.closest("[data-g]"); if (b) setGender(b.dataset.g); });
$("pName").addEventListener("input", checkProfile); $("pConsent").addEventListener("change", checkProfile);
$("builder").addEventListener("click", e => {
  const b = e.target.closest("[data-k]"); if (!b) return;
  let v = b.dataset.v; if (b.dataset.k === "glasses") v = v === "true";
  look[b.dataset.k] = v;
  if (b.dataset.k === "hair" && v === "tudung" && gender !== "f") { setGender("f", true); return; } // tudung means a female voice
  buildOptions(); drawAvatars(); mood("avMeet", "happy");
});
$("meetNext").onclick = () => {
  if ($("meetNext").disabled) return;
  if (step < STEPS - 1) { step++; meetPaint(); } else closeMeet();
};
$("meetSkip").onclick = () => {
  if (step < PROFILE && !me.introDone) { step = PROFILE; meetPaint(); } else closeMeet();
};
function openMeet(at) { drawer(false); step = at; $("meet").classList.remove("gone"); $("meet").removeAttribute("aria-hidden"); meetPaint(); }
$("changeLook").onclick = () => openMeet(STEPS - 1);
$("replayIntro").onclick = () => openMeet(0);

/* ---------- start ---------- */
addEventListener("online", () => {
  serverTalk = null;
  reconcileWithdrawals();
});
addEventListener("storage", event => {
  if (!consentScope || paused) return;
  const scope = ["ai", "voice"].find(value => event.key === withdrawalKey(value));
  if (!scope) return;
  // Other tabs pause immediately. Refresh settings once Java confirms the change.
  if (event.newValue) stopSharing(scope);
  if (!event.newValue?.startsWith("pending:")) {
    const current = consentScope;
    backend.post("v17-state").then(state => {
      if (consentScope === current && state.consentScope === current) applyData(state);
    }).catch(() => {});
  }
  paint();
});
addEventListener("pagehide", () => { cancelVoice(); cancelSearch(); playback.stop(); stopSiren(); });
paintPreferences(); seg("out", lang);
drawAvatars(); paint(); updateNav(); meetPaint();
backend.post("session").then(async ({ user }) => {
  if (!user) return;
  const state = await backend.post("v17-state");
  applyData(state);
  if (me.introDone) { hideMeet(); reconcileWithdrawals(); loadContacts(); }
  else { $("pName").value = me.name || ""; meetPaint(); }
}).catch(() => {});
})();
