# M5: speech samples

The texts of the speech fixtures (`docs/plan.md`, M5 task 2): 4 clips for each of 8 languages, and one clip of silence. The same four scenes in every language, so that the translation of a clip can be checked against the other languages too. How a clip gets into the repository, its rules and its consent: `engine/src/test/resources/fixtures/speech/README.md`.

| Languages | Made by | Status |
|---|---|---|
| English, Russian, Hebrew | owner, own voice, read from the texts below; the clips are not published: they stay outside the repository (fixtures README, Private recordings) | recorded 2026-12-02 (WAV on the PC, M4A on a phone for the noisy clip 03); converted into the private folder; the words are not checked against the texts |
| German, Spanish, Chinese, Japanese | synthetic voice (Qwen3-TTS, see the fixtures README), marked so in the manifest | made 2026-12-02; listened to by the owner, ok after two fixes (Gemini noise, Russian stress); checked by a recognizer on 2026-12-03 (fixtures README) |
| French | synthetic voice (Gemini speech API, see the fixtures README) | made again 2026-12-03 (the Qwen3-TTS voice could not be read); checked by a recognizer the same day; listened to by the owner, ok |

## Clips as requested

| Clip | Speech | Length | Recording |
|---|---|---|---|
| 01 | plain, steady pace | 10 to 20 s | quiet room |
| 02 | plain, steady pace | 10 to 20 s | quiet room |
| 03 | plain | 10 to 20 s | noise behind the voice: a fan, a street or a radio at low volume |
| 04 | two parts with a pause of about 8 s between them (the pause is silence or room noise, not a word) | 15 to 30 s | quiet room |

Read each text as it stands, once, without starting over; a slip of the tongue stays in the clip and goes into the expected text (as the writer's mistakes did on the handwritten pages). The marker `[pause]` is not read aloud: stop, wait about 8 s, go on.

## How to record

- Format: WAV (PCM), any rate, mono or stereo, 16 bit or more. Audacity writes it. Phones write M4A (AAC), which the preparation script cannot read: it is decoded first (ComfyUI's Python has PyAV), and the originals stay.
- Name the file `<language>-<number>.wav` (or `.m4a`), for example `he-03.wav`, and put it in `C:\Vibe\z_tmp\GlyphDraftTests\Speech\` (outside the repository, like the handwriting originals).
- No names, addresses or other personal data in a clip; the texts below have none.

## Expected text

The text is what is spoken, with normal punctuation and letter case. Numbers are written as words, because that is how they are read. The comparison (a later task) lowercases, drops punctuation and writes digits as words, so none of this changes the figure. For Chinese and Japanese the figure is the character error rate.

## English

- en-01: Yesterday my brother and I walked to the park near our house. The weather was warm, and a few ducks were swimming on the lake. We bought ice cream and sat on a bench for a long time, talking about our summer plans.
- en-02: The train to Manchester leaves at half past eight from platform three. It is better to buy tickets in advance, because they sell out quickly on weekends. The journey takes about two hours and ten minutes.
- en-03: My grandmother always made cherry jam at the end of July. She chose the ripest berries, carefully removed the stones, and stirred the syrup for a long time with a big wooden spoon.
- en-04: Before you start baking, heat the oven. Mix the flour, the sugar and one egg in a large bowl. [pause] Then add the milk and stir until the batter is smooth.

## Russian

- ru-01: Вчера мы с братом пешком дошли до парка недалеко от нашего дома. Погода была тёплая, и на озере плавали несколько уток. Мы купили мороженое и долго сидели на скамейке, разговаривая о летних планах.
- ru-02: Поезд до Казани отправляется в половине девятого с третьего пути. Билеты лучше купить заранее, потому что в выходные их быстро раскупают. Дорога занимает около двух часов десяти минут.
- ru-03: Моя бабушка всегда варила вишнёвое варенье в конце июля. Она выбирала самые спелые ягоды, аккуратно вынимала косточки и долго помешивала сироп большой деревянной ложкой.
- ru-04: Прежде чем начать печь, разогрейте духовку. Смешайте муку, сахар и одно яйцо в большой миске. [pause] Потом добавьте молоко и перемешивайте, пока тесто не станет гладким.

## Hebrew

- he-01: אתמול אחי ואני הלכנו ברגל לפארק שליד הבית שלנו. מזג האוויר היה חם, וכמה ברווזים שחו באגם. קנינו גלידה וישבנו זמן רב על ספסל, ודיברנו על התוכניות שלנו לקיץ.
- he-02: הרכבת לחיפה יוצאת בשמונה וחצי מרציף שלוש. כדאי לקנות כרטיסים מראש, כי בסופי שבוע הם אוזלים במהירות. הנסיעה נמשכת בערך שעתיים ועשר דקות.
- he-03: סבתא שלי תמיד הכינה ריבת דובדבנים בסוף חודש יולי. היא בחרה את הפירות הבשלים ביותר, הוציאה בזהירות את הגלעינים, ובחשה את הסירופ זמן רב בכף עץ גדולה.
- he-04: לפני שמתחילים לאפות, מחממים את התנור. מערבבים קמח, סוכר וביצה אחת בקערה גדולה. [pause] אחר כך מוסיפים חלב ומערבבים עד שהבלילה חלקה.

## German

- de-01: Gestern sind mein Bruder und ich zu Fuß zum Park in der Nähe unseres Hauses gegangen. Das Wetter war warm, und ein paar Enten schwammen auf dem See. Wir haben ein Eis gekauft und lange auf einer Bank gesessen und über unsere Sommerpläne gesprochen.
- de-02: Der Zug nach Hamburg fährt um halb neun von Gleis drei ab. Man sollte die Fahrkarten früh kaufen, weil sie am Wochenende schnell ausverkauft sind. Die Fahrt dauert etwa zwei Stunden und zehn Minuten.
- de-03: Meine Großmutter hat Ende Juli immer Kirschmarmelade gekocht. Sie suchte die reifsten Beeren aus, entfernte vorsichtig die Kerne und rührte den Sirup lange mit einem großen Holzlöffel.
- de-04: Bevor Sie mit dem Backen anfangen, heizen Sie den Ofen vor. Mischen Sie das Mehl, den Zucker und ein Ei in einer großen Schüssel. [pause] Dann geben Sie die Milch dazu und rühren, bis der Teig glatt ist.

## French

- fr-01: Hier, mon frère et moi, nous sommes allés à pied au parc près de chez nous. Il faisait chaud, et quelques canards nageaient sur le lac. Nous avons acheté une glace et nous sommes restés longtemps sur un banc à parler de nos projets pour l'été.
- fr-02: Le train pour Lyon part à huit heures et demie, quai numéro trois. Il vaut mieux acheter les billets à l'avance, car ils partent vite le week-end. Le trajet dure environ deux heures dix.
- fr-03: Ma grand-mère faisait toujours de la confiture de cerises à la fin du mois de juillet. Elle choisissait les fruits les plus mûrs, enlevait soigneusement les noyaux et remuait longtemps le sirop avec une grande cuillère en bois.
- fr-04: Avant de commencer à faire le gâteau, allumez le four. Mélangez la farine, le sucre et un œuf dans un grand saladier. [pause] Ensuite, ajoutez le lait et remuez jusqu'à ce que la pâte soit lisse.

## Spanish

- es-01: Ayer mi hermano y yo caminamos hasta el parque cerca de casa. Hacía calor, y unos patos nadaban en el lago. Compramos un helado y nos sentamos mucho tiempo en un banco, hablando de nuestros planes para el verano.
- es-02: El tren a Sevilla sale a las ocho y media desde la vía tres. Es mejor comprar los billetes con tiempo, porque se agotan rápido los fines de semana. El viaje dura unas dos horas y diez minutos.
- es-03: Mi abuela siempre hacía mermelada de cerezas a finales de julio. Elegía las frutas más maduras, les quitaba con cuidado los huesos y removía el almíbar durante mucho tiempo con una cuchara grande de madera.
- es-04: Antes de empezar a hornear, calienta el horno. Mezcla la harina, el azúcar y un huevo en un bol grande. [pause] Después añade la leche y remueve hasta que la masa quede suave.

## Chinese

- zh-01: 昨天我和哥哥走路去了家附近的公园。天气很暖和，湖里有几只鸭子在游泳。我们买了冰淇淋，在长椅上坐了很久，聊着夏天的计划。
- zh-02: 开往杭州的火车八点半从三号站台出发。最好提前买票，因为周末的票很快就会卖完。这趟旅程大约需要两个小时十分钟。
- zh-03: 我奶奶总是在七月底做樱桃酱。她挑选最熟的果子，小心地去掉果核，再用一只大木勺慢慢地搅拌糖浆。
- zh-04: 开始烘焙之前，先把烤箱预热。在一个大碗里把面粉、糖和一个鸡蛋混合在一起。[pause] 然后加入牛奶，搅拌到面糊变得光滑为止。

## Japanese

- ja-01: 昨日、兄と私は家の近くの公園まで歩いて行きました。天気は暖かく、湖では数羽のアヒルが泳いでいました。私たちはアイスクリームを買って、ベンチに長く座り、夏の計画について話しました。
- ja-02: 京都行きの電車は八時半に三番線から出発します。週末は切符がすぐに売り切れるので、早めに買っておいたほうがいいです。所要時間はおよそ二時間十分です。
- ja-03: 私の祖母は、毎年七月の終わりにさくらんぼのジャムを作っていました。一番よく熟した実を選び、丁寧に種を取り、大きな木のスプーンで長い間シロップをかき混ぜていました。
- ja-04: 焼き始める前に、オーブンを温めておいてください。大きなボウルに小麦粉と砂糖と卵を一つ入れて混ぜます。[pause] それから牛乳を加えて、生地がなめらかになるまでかき混ぜます。

## Synthetic clips

For CI there are also synthetic English and Russian clips, `en-s01` to `en-s04`, `ru-s01` to `ru-s04` and `he-s01` to `he-s04` (English: Qwen3-TTS), saying the same texts as the private recordings (the names `en-01` and so on belong to those). Hebrew and Russian are made with the Gemini speech API (Qwen3-TTS has no Hebrew and stressed Russian words wrongly), and so is French since 2026-12-03.

Voice, model and settings are recorded in the fixtures README when they are made. Clip 03 gets its noise from the preparation script (generated noise at a signal-to-noise ratio of about 10 dB), clip 04 its pause from the same script, so every synthetic clip starts from the plain sentence. The clip `silence-01` (10 s of room noise, no speech, expected text empty) is also generated; it checks that a reader does not invent text.
