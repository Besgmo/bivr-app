"""The cards added for the hackathon build: one for every topic that had none,
and a first day's worth for daily routine, food and small talk.

    python3 content/build.py

checks them and writes content/cards.sql and content/image-prompts.md.

A card is: topic, level, emoji (the stand-in until its picture is drawn), the
scene to draw, then for every language the phrase followed by its three key
words. The key words of all languages are in the same order.
"""

CARDS = [
    # ── daily_routine ─────────────────────────────────────────────────────
    ("daily_routine", "A1", "🐊", "a crocodile brushing its enormous teeth with a long kitchen broom, toothpaste foam everywhere", dict(
        en=("a crocodile brushes its teeth with a broom", "crocodile", "brush", "broom"),
        uk=("крокодил чистить зуби віником", "крокодил", "чистить", "віником"),
        es=("un cocodrilo se cepilla los dientes con una escoba", "cocodrilo", "cepilla", "escoba"),
        de=("ein Krokodil putzt sich die Zähne mit einem Besen", "Krokodil", "putzt", "Besen"),
        fr=("un crocodile se brosse les dents avec un balai", "crocodile", "brosse", "balai"),
        pl=("krokodyl myje zęby miotłą", "krokodyl", "myje", "miotłą"))),
    ("daily_routine", "A1", "🦭", "a big alarm clock with little legs chasing a sleepy walrus in striped pyjamas who is running away hugging a pillow", dict(
        en=("the alarm clock is chasing a sleepy walrus", "clock", "chase", "walrus"),
        uk=("будильник ганяється за сонним моржем", "будильник", "ганяється", "моржем"),
        es=("el despertador persigue a una morsa dormida", "despertador", "persigue", "morsa"),
        de=("der Wecker jagt ein verschlafenes Walross", "Wecker", "jagt", "Walross"),
        fr=("le réveil poursuit un morse endormi", "réveil", "poursuit", "morse"),
        pl=("budzik goni zaspanego morsa", "budzik", "goni", "morsa"))),
    ("daily_routine", "A1", "🐱", "a cat relaxing in a bathtub filled to the brim with coffee, sipping it through a very long straw", dict(
        en=("a cat drinks coffee from a bathtub", "cat", "drink", "bathtub"),
        uk=("кіт п'є каву з ванни", "кіт", "п'є", "ванни"),
        es=("un gato bebe café de una bañera", "gato", "bebe", "bañera"),
        de=("eine Katze trinkt Kaffee aus der Badewanne", "Katze", "trinkt", "Badewanne"),
        fr=("un chat boit du café dans une baignoire", "chat", "boit", "baignoire"),
        pl=("kot pije kawę z wanny", "kot", "pije", "wanny"))),
    ("daily_routine", "A1", "🐻", "a bear tenderly tucking a whole pizza into a small bed and pulling the blanket up to it", dict(
        en=("a bear puts a pizza to bed", "bear", "put", "pizza"),
        uk=("ведмідь вкладає піцу спати", "ведмідь", "вкладає", "піцу"),
        es=("un oso acuesta una pizza en la cama", "oso", "acuesta", "pizza"),
        de=("ein Bär bringt eine Pizza ins Bett", "Bär", "bringt", "Pizza"),
        fr=("un ours borde une pizza dans son lit", "ours", "borde", "pizza"),
        pl=("niedźwiedź kładzie pizzę spać", "niedźwiedź", "kładzie", "pizzę"))),
    ("daily_routine", "A2", "🐸", "a frog in a shower cap washing under a giant teapot that pours tea onto its head", dict(
        en=("a frog takes a shower under a teapot", "frog", "take", "teapot"),
        uk=("жаба приймає душ під чайником", "жаба", "приймає", "чайником"),
        es=("una rana se ducha bajo una tetera", "rana", "ducha", "tetera"),
        de=("ein Frosch duscht unter einer Teekanne", "Frosch", "duscht", "Teekanne"),
        fr=("une grenouille se douche sous une théière", "grenouille", "douche", "théière"),
        pl=("żaba bierze prysznic pod czajnikiem", "żaba", "bierze", "czajnikiem"))),
    ("daily_routine", "A1", "🦒", "a giraffe sleeping curled up in a tiny shoebox with its long neck hanging out, wearing a sleep mask", dict(
        en=("a giraffe sleeps in a shoebox", "giraffe", "sleep", "shoebox"),
        uk=("жирафа спить у коробці з-під взуття", "жирафа", "спить", "коробці"),
        es=("una jirafa duerme en una caja de zapatos", "jirafa", "duerme", "caja"),
        de=("eine Giraffe schläft in einem Schuhkarton", "Giraffe", "schläft", "Schuhkarton"),
        fr=("une girafe dort dans une boîte à chaussures", "girafe", "dort", "boîte"),
        pl=("żyrafa śpi w pudełku po butach", "żyrafa", "śpi", "pudełku"))),
    # ── food ──────────────────────────────────────────────────────────────
    ("food", "A1", "🦈", "a shark with a napkin around its neck very politely eating a tiny apple with a knife and fork", dict(
        en=("a shark eats an apple with a fork", "shark", "eat", "apple"),
        uk=("акула їсть яблуко виделкою", "акула", "їсть", "яблуко"),
        es=("un tiburón come una manzana con tenedor", "tiburón", "come", "manzana"),
        de=("ein Hai isst einen Apfel mit der Gabel", "Hai", "isst", "Apfel"),
        fr=("un requin mange une pomme avec une fourchette", "requin", "mange", "pomme"),
        pl=("rekin je jabłko widelcem", "rekin", "je", "jabłko"))),
    ("food", "A1", "🐙", "an octopus in a chef hat kneading eight loaves of bread at once, one with each arm, flour flying", dict(
        en=("an octopus bakes eight loaves of bread", "octopus", "bake", "bread"),
        uk=("восьминіг пече вісім хлібин одразу", "восьминіг", "пече", "хлібин"),
        es=("un pulpo hornea ocho panes a la vez", "pulpo", "hornea", "panes"),
        de=("ein Oktopus backt acht Brote auf einmal", "Oktopus", "backt", "Brote"),
        fr=("une pieuvre cuit huit pains à la fois", "pieuvre", "cuit", "pains"),
        pl=("ośmiornica piecze osiem chlebów naraz", "ośmiornica", "piecze", "chlebów"))),
    ("food", "A1", "🐐", "a goat in an apron stirring a huge pot of soup with a red electric guitar", dict(
        en=("a goat stirs soup with a guitar", "goat", "stir", "guitar"),
        uk=("коза мішає суп гітарою", "коза", "мішає", "гітарою"),
        es=("una cabra remueve la sopa con una guitarra", "cabra", "remueve", "guitarra"),
        de=("eine Ziege rührt die Suppe mit einer Gitarre", "Ziege", "rührt", "Gitarre"),
        fr=("une chèvre remue la soupe avec une guitare", "chèvre", "remue", "guitare"),
        pl=("koza miesza zupę gitarą", "koza", "miesza", "gitarą"))),
    ("food", "A2", "🐭", "a tiny mouse in sunglasses driving a convertible car carved entirely from yellow cheese", dict(
        en=("a mouse drives a car made of cheese", "mouse", "drive", "cheese"),
        uk=("миша їде на машині з сиру", "миша", "їде", "сиру"),
        es=("un ratón conduce un coche de queso", "ratón", "conduce", "queso"),
        de=("eine Maus fährt ein Auto aus Käse", "Maus", "fährt", "Käse"),
        fr=("une souris conduit une voiture en fromage", "souris", "conduit", "fromage"),
        pl=("mysz jedzie samochodem z sera", "mysz", "jedzie", "sera"))),
    ("food", "A2", "🐒", "a monkey with a very sour face squeezing a giant lemon into a sneaker as if making a drink", dict(
        en=("a monkey squeezes a lemon into a shoe", "monkey", "squeeze", "lemon"),
        uk=("мавпа вичавлює лимон у черевик", "мавпа", "вичавлює", "лимон"),
        es=("un mono exprime un limón en un zapato", "mono", "exprime", "limón"),
        de=("ein Affe presst eine Zitrone in einen Schuh", "Affe", "presst", "Zitrone"),
        fr=("un singe presse un citron dans une chaussure", "singe", "presse", "citron"),
        pl=("małpa wyciska cytrynę do buta", "małpa", "wyciska", "cytrynę"))),
    # ── small_talk ────────────────────────────────────────────────────────
    ("small_talk", "A2", "🐧", "a cheerful penguin with a welcome basket waving hello to a cactus that wears a little hat", dict(
        en=("a penguin says hello to a cactus", "penguin", "say", "cactus"),
        uk=("пінгвін вітається з кактусом", "пінгвін", "вітається", "кактусом"),
        es=("un pingüino saluda a un cactus", "pingüino", "saluda", "cactus"),
        de=("ein Pinguin begrüßt einen Kaktus", "Pinguin", "begrüßt", "Kaktus"),
        fr=("un manchot salue un cactus", "manchot", "salue", "cactus"),
        pl=("pingwin wita się z kaktusem", "pingwin", "wita", "kaktusem"))),
    ("small_talk", "A2", "🦊", "two foxes under small umbrellas chatting calmly while spaghetti rains from a cloud above them", dict(
        en=("two foxes discuss the spaghetti rain", "fox", "discuss", "rain"),
        uk=("дві лисиці обговорюють дощ зі спагеті", "лисиці", "обговорюють", "дощ"),
        es=("dos zorros hablan de la lluvia de espaguetis", "zorros", "hablan", "lluvia"),
        de=("zwei Füchse reden über den Regen aus Spaghetti", "Füchse", "reden", "Regen"),
        fr=("deux renards parlent de la pluie de spaghettis", "renards", "parlent", "pluie"),
        pl=("dwa lisy rozmawiają o deszczu spaghetti", "lisy", "rozmawiają", "deszczu"))),
    ("small_talk", "B1", "🐨", "a koala holding a coffee mug, leaning in to chat with a surprised refrigerator that has a face", dict(
        en=("the koala asks the fridge about its weekend", "koala", "ask", "weekend"),
        uk=("коала питає холодильник про вихідні", "коала", "питає", "вихідні"),
        es=("el koala pregunta a la nevera por su fin de semana", "koala", "pregunta", "semana"),
        de=("der Koala fragt den Kühlschrank nach seinem Wochenende", "Koala", "fragt", "Wochenende"),
        fr=("le koala interroge le frigo sur son week-end", "koala", "interroge", "week-end"),
        pl=("koala pyta lodówkę o weekend", "koala", "pyta", "weekend"))),
    ("small_talk", "A2", "🐹", "a hamster on a tiny stage with a microphone telling a joke to a laughing potato in a chair", dict(
        en=("a hamster tells a joke to a potato", "hamster", "tell", "potato"),
        uk=("хом'як розповідає жарт картоплині", "хом'як", "розповідає", "картоплині"),
        es=("un hámster cuenta un chiste a una patata", "hámster", "cuenta", "patata"),
        de=("ein Hamster erzählt einer Kartoffel einen Witz", "Hamster", "erzählt", "Kartoffel"),
        fr=("un hamster raconte une blague à une pomme de terre", "hamster", "raconte", "pomme"),
        pl=("chomik opowiada żart ziemniakowi", "chomik", "opowiada", "ziemniakowi"))),
    ("small_talk", "B1", "🦦", "an otter in an office kitchen happily sharing coffee with a rubber duck that wears a name badge", dict(
        en=("the otter shares coffee with a rubber duck", "otter", "share", "duck"),
        uk=("видра ділиться кавою з гумовою качкою", "видра", "ділиться", "качкою"),
        es=("la nutria comparte café con un pato de goma", "nutria", "comparte", "pato"),
        de=("der Otter teilt Kaffee mit einer Gummiente", "Otter", "teilt", "Gummiente"),
        fr=("la loutre partage un café avec un canard en plastique", "loutre", "partage", "canard"),
        pl=("wydra dzieli się kawą z gumową kaczką", "wydra", "dzieli", "kaczką"))),
    ("small_talk", "A2", "🦌", "a deer with glasses reading a very long paper list to nine identical snails wearing name tags", dict(
        en=("a deer remembers the names of nine snails", "deer", "remember", "snail"),
        uk=("олень пам'ятає імена дев'яти равликів", "олень", "пам'ятає", "равликів"),
        es=("un ciervo recuerda los nombres de nueve caracoles", "ciervo", "recuerda", "caracoles"),
        de=("ein Hirsch merkt sich die Namen von neun Schnecken", "Hirsch", "merkt", "Schnecken"),
        fr=("un cerf retient les noms de neuf escargots", "cerf", "retient", "escargots"),
        pl=("jeleń pamięta imiona dziewięciu ślimaków", "jeleń", "pamięta", "ślimaków"))),
    # ── глобальна кар'єра ─────────────────────────────────────────────────
    ("глобальна кар'єра", "B1", "🦅", "an eagle in a necktie flying to a new job while sitting inside an open flying suitcase", dict(
        en=("an eagle flies to a new job in a suitcase", "eagle", "fly", "job"),
        uk=("орел летить на нову роботу у валізі", "орел", "летить", "роботу"),
        es=("un águila vuela a su nuevo trabajo en una maleta", "águila", "vuela", "trabajo"),
        de=("ein Adler fliegt im Koffer zum neuen Job", "Adler", "fliegt", "Job"),
        fr=("un aigle vole vers son nouvel emploi dans une valise", "aigle", "vole", "emploi"),
        pl=("orzeł leci do nowej pracy w walizce", "orzeł", "leci", "pracy"))),
    # ── remote_culture ────────────────────────────────────────────────────
    ("remote_culture", "B1", "🐼", "a panda in a shirt and tie sitting inside an open washing machine, on a video call on a laptop", dict(
        en=("a panda joins the meeting from a washing machine", "panda", "join", "meeting"),
        uk=("панда приєднується до наради з пральної машини", "панда", "приєднується", "наради"),
        es=("el panda se une a la reunión desde la lavadora", "panda", "une", "reunión"),
        de=("der Panda nimmt aus der Waschmaschine am Meeting teil", "Panda", "nimmt", "Meeting"),
        fr=("le panda rejoint la réunion depuis la machine à laver", "panda", "rejoint", "réunion"),
        pl=("panda dołącza do spotkania z pralki", "panda", "dołącza", "spotkania"))),
    # ── soft_pushback ─────────────────────────────────────────────────────
    ("soft_pushback", "B1", "🐢", "a turtle politely holding up a huge hourglass in front of an impatient rooster boss", dict(
        en=("the turtle politely asks for ten more years", "turtle", "ask", "year"),
        uk=("черепаха чемно просить ще десять років", "черепаха", "просить", "років"),
        es=("la tortuga pide con educación diez años más", "tortuga", "pide", "años"),
        de=("die Schildkröte bittet höflich um zehn Jahre mehr", "Schildkröte", "bittet", "Jahre"),
        fr=("la tortue demande poliment dix ans de plus", "tortue", "demande", "ans"),
        pl=("żółw grzecznie prosi o dziesięć lat więcej", "żółw", "prosi", "lat"))),
    # ── daily_standup ─────────────────────────────────────────────────────
    ("daily_standup", "A2", "🐿️", "a squirrel on a stool pointing at a bar chart in front of a team of walnuts with tiny faces", dict(
        en=("the squirrel reports to a team of nuts", "squirrel", "report", "nut"),
        uk=("білка звітує перед командою горіхів", "білка", "звітує", "горіхів"),
        es=("la ardilla informa a un equipo de nueces", "ardilla", "informa", "nueces"),
        de=("das Eichhörnchen berichtet einem Team aus Nüssen", "Eichhörnchen", "berichtet", "Nüssen"),
        fr=("un écureuil fait son rapport à des noix", "écureuil", "fait", "noix"),
        pl=("wiewiórka raportuje przed zespołem orzechów", "wiewiórka", "raportuje", "orzechów"))),
    # ── product_lifecycle ─────────────────────────────────────────────────
    ("product_lifecycle", "B1", "🐰", "a rabbit in a lab coat pressing a red button as a giant carrot lifts off like a space rocket", dict(
        en=("the rabbit launches a carrot into space", "rabbit", "launch", "carrot"),
        uk=("кролик запускає моркву в космос", "кролик", "запускає", "моркву"),
        es=("el conejo lanza una zanahoria al espacio", "conejo", "lanza", "zanahoria"),
        de=("der Hase schießt eine Karotte ins All", "Hase", "schießt", "Karotte"),
        fr=("le lapin lance une carotte dans l'espace", "lapin", "lance", "carotte"),
        pl=("królik wystrzeliwuje marchewkę w kosmos", "królik", "wystrzeliwuje", "marchewkę"))),
    # ── performance_review ────────────────────────────────────────────────
    ("performance_review", "B1", "🦁", "a proud lion hanging a gold medal on a sandwich that stands on a winner's podium", dict(
        en=("the lion praises a sandwich for great results", "lion", "praise", "sandwich"),
        uk=("лев хвалить бутерброд за чудові результати", "лев", "хвалить", "бутерброд"),
        es=("el león elogia a un bocadillo por sus resultados", "león", "elogia", "bocadillo"),
        de=("der Löwe lobt ein Sandwich für tolle Ergebnisse", "Löwe", "lobt", "Sandwich"),
        fr=("le lion félicite un sandwich pour ses résultats", "lion", "félicite", "sandwich"),
        pl=("lew chwali kanapkę za świetne wyniki", "lew", "chwali", "kanapkę"))),
    # ── interrupting_gracefully ───────────────────────────────────────────
    ("interrupting_gracefully", "B1", "🦜", "a parrot in a meeting politely raising an enormous foam hand while everyone stares", dict(
        en=("the parrot politely raises a giant hand", "parrot", "raise", "hand"),
        uk=("папуга чемно піднімає величезну руку", "папуга", "піднімає", "руку"),
        es=("el loro levanta con educación una mano gigante", "loro", "levanta", "mano"),
        de=("der Papagei hebt höflich eine riesige Hand", "Papagei", "hebt", "Hand"),
        fr=("le perroquet lève poliment une main géante", "perroquet", "lève", "main"),
        pl=("papuga grzecznie podnosi ogromną dłoń", "papuga", "podnosi", "dłoń"))),
    # ── lifestyle ─────────────────────────────────────────────────────────
    ("lifestyle", "A2", "🦥", "a very calm sloth holding a yoga pose on a skateboard that is rolling down a hill", dict(
        en=("the sloth practices yoga on a skateboard", "sloth", "practice", "skateboard"),
        uk=("лінивець займається йогою на скейтборді", "лінивець", "займається", "скейтборді"),
        es=("el perezoso practica yoga en un monopatín", "perezoso", "practica", "monopatín"),
        de=("das Faultier macht Yoga auf einem Skateboard", "Faultier", "macht", "Skateboard"),
        fr=("le paresseux pratique le yoga sur une planche à roulettes", "paresseux", "pratique", "planche"),
        pl=("leniwiec ćwiczy jogę na deskorolce", "leniwiec", "ćwiczy", "deskorolce"))),
    # ── perfect_feedback ──────────────────────────────────────────────────
    ("perfect_feedback", "B1", "🐝", "a tiny bee with glasses and a notebook gently giving advice to a huge attentive hippo", dict(
        en=("a bee gives a hippo some kind advice", "bee", "give", "advice"),
        uk=("бджола дає бегемоту добру пораду", "бджола", "дає", "пораду"),
        es=("una abeja da un buen consejo a un hipopótamo", "abeja", "da", "consejo"),
        de=("eine Biene gibt einem Nilpferd einen netten Rat", "Biene", "gibt", "Rat"),
        fr=("une abeille donne un bon conseil à un hippopotame", "abeille", "donne", "conseil"),
        pl=("pszczoła daje hipopotamowi dobrą radę", "pszczoła", "daje", "radę"))),
    # ── onboarding_and_access ─────────────────────────────────────────────
    ("onboarding_and_access", "A2", "🦝", "a new raccoon employee struggling to carry an office key as big as a surfboard", dict(
        en=("the new raccoon gets a giant office key", "raccoon", "get", "key"),
        uk=("новий єнот отримує величезний ключ від офісу", "єнот", "отримує", "ключ"),
        es=("el mapache nuevo recibe una llave gigante", "mapache", "recibe", "llave"),
        de=("der neue Waschbär bekommt einen riesigen Schlüssel", "Waschbär", "bekommt", "Schlüssel"),
        fr=("le nouveau raton laveur reçoit une clé géante", "raton", "reçoit", "clé"),
        pl=("nowy szop dostaje ogromny klucz", "szop", "dostaje", "klucz"))),
    # ── asynchronous_etiquette ────────────────────────────────────────────
    ("asynchronous_etiquette", "B1", "🦔", "a hedgehog carefully writing a note with a marker on a banana as tall as itself, in an office", dict(
        en=("the hedgehog leaves a message on a banana", "hedgehog", "leave", "message"),
        uk=("їжак залишає повідомлення на банані", "їжак", "залишає", "повідомлення"),
        es=("el erizo deja un mensaje en un plátano", "erizo", "deja", "mensaje"),
        de=("der Igel hinterlässt eine Nachricht auf einer Banane", "Igel", "hinterlässt", "Nachricht"),
        fr=("le hérisson laisse un message sur une banane", "hérisson", "laisse", "message"),
        pl=("jeż zostawia wiadomość na bananie", "jeż", "zostawia", "wiadomość"))),
    # ── interview_weaknesses ──────────────────────────────────────────────
    ("interview_weaknesses", "B1", "🐈", "a cat in a bow tie at a job interview, shyly confessing while sitting inside a cardboard box on the table", dict(
        en=("the cat admits it loves empty boxes", "cat", "admit", "box"),
        uk=("кіт зізнається, що любить порожні коробки", "кіт", "зізнається", "коробки"),
        es=("el gato admite que adora las cajas vacías", "gato", "admite", "cajas"),
        de=("die Katze gibt zu, dass sie leere Kartons liebt", "Katze", "gibt", "Kartons"),
        fr=("le chat avoue qu'il adore les boîtes vides", "chat", "avoue", "boîtes"),
        pl=("kot przyznaje, że kocha puste pudełka", "kot", "przyznaje", "pudełka"))),
    # ── after-hours_leisure ───────────────────────────────────────────────
    ("after-hours_leisure", "A2", "🐘", "an elephant in bowling shoes swinging a whole melon down a bowling lane", dict(
        en=("an elephant goes bowling with a melon", "elephant", "go", "melon"),
        uk=("слон грає в боулінг динею", "слон", "грає", "динею"),
        es=("un elefante juega a los bolos con un melón", "elefante", "juega", "melón"),
        de=("ein Elefant kegelt mit einer Melone", "Elefant", "kegelt", "Melone"),
        fr=("un éléphant joue au bowling avec un melon", "éléphant", "joue", "melon"),
        pl=("słoń gra w kręgle melonem", "słoń", "gra", "melonem"))),
    # ── leisure ───────────────────────────────────────────────────────────
    ("leisure", "A1", "🐶", "a dog in a hammock reading a picture book aloud to a goldfish in a round bowl", dict(
        en=("a dog reads a book to a fish", "dog", "read", "fish"),
        uk=("пес читає книжку рибці", "пес", "читає", "рибці"),
        es=("un perro lee un libro a un pez", "perro", "lee", "pez"),
        de=("ein Hund liest einem Fisch ein Buch vor", "Hund", "liest", "Fisch"),
        fr=("un chien lit un livre à un poisson", "chien", "lit", "poisson"),
        pl=("pies czyta książkę rybce", "pies", "czyta", "rybce"))),
    # ── work ──────────────────────────────────────────────────────────────
    ("work", "A2", "🦡", "a busy badger typing a report on a laptop with its feet while holding a coffee cup in each paw", dict(
        en=("a badger types the report with its feet", "badger", "type", "report"),
        uk=("борсук друкує звіт ногами", "борсук", "друкує", "звіт"),
        es=("un tejón escribe el informe con los pies", "tejón", "escribe", "informe"),
        de=("ein Dachs tippt den Bericht mit den Füßen", "Dachs", "tippt", "Bericht"),
        fr=("un blaireau tape le rapport avec ses pieds", "blaireau", "tape", "rapport"),
        pl=("borsuk pisze raport nogami", "borsuk", "pisze", "raport"))),
    # ── shopping ──────────────────────────────────────────────────────────
    ("shopping", "A1", "🦆", "a duck at a supermarket checkout paying for a full-size canoe loaded with carrots", dict(
        en=("a duck buys a canoe full of carrots", "duck", "buy", "canoe"),
        uk=("качка купує каное, повне моркви", "качка", "купує", "каное"),
        es=("un pato compra una canoa llena de zanahorias", "pato", "compra", "canoa"),
        de=("eine Ente kauft ein Kanu voller Möhren", "Ente", "kauft", "Kanu"),
        fr=("un canard achète un canoë rempli de carottes", "canard", "achète", "canoë"),
        pl=("kaczka kupuje kajak pełen marchewek", "kaczka", "kupuje", "kajak"))),
    # ── gnoland ───────────────────────────────────────────────────────────
    ("gnoland", "A2", "🌭", "a cheerful little gnome with a red pointed hat and a white beard proudly forging a long shiny chain out of sausages with a tiny hammer, like a blacksmith", dict(
        en=("a gnome builds a chain out of sausages", "gnome", "build", "sausage"),
        uk=("гном будує ланцюг із сосисок", "гном", "будує", "сосисок"),
        es=("un gnomo construye una cadena de salchichas", "gnomo", "construye", "salchichas"),
        de=("ein Gnom baut eine Kette aus Würstchen", "Gnom", "baut", "Würstchen"),
        fr=("un gnome fabrique une chaîne de saucisses", "gnome", "fabrique", "saucisses"),
        pl=("gnom buduje łańcuch z kiełbasek", "gnom", "buduje", "kiełbasek"))),
    ("gnoland", "A2", "🐿️", "a gopher in round glasses teaching with a pointer while a gnome student types code on a giant banana that has a keyboard on it", dict(
        en=("a gopher teaches a gnome to code on a banana", "gopher", "teach", "banana"),
        uk=("ховрах вчить гнома програмувати на банані", "ховрах", "вчить", "банані"),
        es=("una tuza enseña a un gnomo a programar en un plátano", "tuza", "enseña", "plátano"),
        de=("ein Gopher lehrt einen Gnom auf einer Banane programmieren", "Gopher", "lehrt", "Banane"),
        fr=("un gopher apprend à un gnome à coder sur une banane", "gopher", "apprend", "banane"),
        pl=("suseł uczy gnoma programować na bananie", "suseł", "uczy", "bananie"))),
    ("gnoland", "A2", "👢", "a big golden tap pouring a waterfall of gold coins into a giant leather boot while a surprised gnome peeks out of the boot", dict(
        en=("the faucet pours coins into a giant boot", "faucet", "pour", "boot"),
        uk=("кран ллє монети у велетенський чобіт", "кран", "ллє", "чобіт"),
        es=("el grifo echa monedas en una bota gigante", "grifo", "echa", "bota"),
        de=("der Wasserhahn gießt Münzen in einen riesigen Stiefel", "Wasserhahn", "gießt", "Stiefel"),
        fr=("le robinet verse des pièces dans une botte géante", "robinet", "verse", "botte"),
        pl=("kran sypie monety do wielkiego buta", "kran", "sypie", "buta"))),
    ("gnoland", "A2", "🦔", "a very serious hedgehog in a tiny judge wig stamping a big stone cube with a sunny-side-up fried egg, yolk splashing", dict(
        en=("a hedgehog stamps a block with a fried egg", "hedgehog", "stamp", "egg"),
        uk=("їжак штампує блок смаженим яйцем", "їжак", "штампує", "яйцем"),
        es=("un erizo sella un bloque con un huevo frito", "erizo", "sella", "huevo"),
        de=("ein Igel stempelt einen Block mit einem Spiegelei", "Igel", "stempelt", "Spiegelei"),
        fr=("un hérisson tamponne un bloc avec un œuf au plat", "hérisson", "tamponne", "œuf"),
        pl=("jeż stempluje blok sadzonym jajkiem", "jeż", "stempluje", "jajkiem"))),
    ("gnoland", "A2", "🥕", "a gnome signing a very long parchment contract using a huge carrot as a pen, orange ink splattered everywhere", dict(
        en=("a gnome signs a contract with a carrot", "gnome", "sign", "carrot"),
        uk=("гном підписує контракт морквиною", "гном", "підписує", "морквиною"),
        es=("un gnomo firma un contrato con una zanahoria", "gnomo", "firma", "zanahoria"),
        de=("ein Gnom unterschreibt einen Vertrag mit einer Karotte", "Gnom", "unterschreibt", "Karotte"),
        fr=("un gnome signe un contrat avec une carotte", "gnome", "signe", "carotte"),
        pl=("gnom podpisuje umowę marchewką", "gnom", "podpisuje", "marchewką"))),
]
