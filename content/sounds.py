"""How a word of the cards sounds, in the languages other than English (see
english.py for that one).

    sound(language, word) -> (Cyrillic respelling or None, IPA)

Spanish, Polish and Ukrainian are spelled the way they sound, so rules do them.
German and French are listed word by word. The Cyrillic respelling, for readers
of a Cyrillic interface, is made from the IPA.
"""

ACUTE = "́"
STRESS = "ˈ"

GERMAN = """
acht axt|adler ˈaːdlɐ|affe ˈafə|all al|am am|apfel ˈapfəl|auf aʊf|aus aʊs|auto ˈaʊto|backt bakt
badewanne ˈbaːdəˌvanə|banane baˈnaːnə|baut baʊt|begrüßt bəˈɡʁyːst|bekommt bəˈkɔmt|bericht bəˈʁɪçt
berichtet bəˈʁɪçtət|besen ˈbeːzən|bett bɛt|biene ˈbiːnə|bittet ˈbɪtət|block blɔk|bringt bʁɪŋt
brote ˈbʁoːtə|buch buːx|bär bɛːɐ|dachs daks|das das|dass das|den deːn|der deːɐ|die diː|duscht duːʃt
eichhörnchen ˈaɪçˌhœʁnçən|ein aɪn|eine ˈaɪnə|einem ˈaɪnəm|einen ˈaɪnən|einer ˈaɪnɐ|einmal ˈaɪnmaːl
elefant eleˈfant|ente ˈɛntə|ergebnisse ɛɐˈɡeːpnɪsə|erzählt ɛɐˈtsɛːlt|faultier ˈfaʊltiːɐ|fisch fɪʃ
fliegt fliːkt|fragt fʁaːkt|frosch fʁɔʃ|fährt fɛːɐt|füchse ˈfʏksə|für fyːɐ|füßen ˈfyːsən
gabel ˈɡaːbəl|gibt ɡiːpt|gießt ɡiːst|giraffe ɡiˈʁafə|gitarre ɡiˈtaʁə|gnom ɡnoːm|gopher ˈɡoːfɐ
gummiente ˈɡʊmiˌɛntə|hai haɪ|hamster ˈhamstɐ|hand hant|hase ˈhaːzə|hebt heːpt
hinterlässt hɪntɐˈlɛst|hirsch hɪʁʃ|hund hʊnt|höflich ˈhøːflɪç|igel ˈiːɡəl|im ɪm|in ɪn|ins ɪns
isst ɪst|jagt jaːkt|jahre ˈjaːʁə|job dʒɔp|kaffee ˈkafe|kaktus ˈkaktʊs|kanu ˈkaːnu
karotte kaˈʁɔtə|kartoffel kaʁˈtɔfəl|kartons kaʁˈtɔŋs|katze ˈkatsə|kauft kaʊft|kegelt ˈkeːɡəlt
kette ˈkɛtə|koala koˈaːla|koffer ˈkɔfɐ|krokodil kʁokoˈdiːl|käse ˈkɛːzə|kühlschrank ˈkyːlʃʁaŋk
leere ˈleːʁə|lehrt leːɐt|liebt liːpt|liest liːst|lobt loːpt|löwe ˈløːvə|macht maxt|maus maʊs
meeting ˈmiːtɪŋ|mehr meːɐ|melone meˈloːnə|merkt mɛʁkt|mit mɪt|möhren ˈmøːʁən|münzen ˈmʏntsən
nach naːx|nachricht ˈnaːxʁɪçt|namen ˈnaːmən|netten ˈnɛtən|neue ˈnɔʏə|neuen ˈnɔʏən|neun nɔʏn
nilpferd ˈniːlpfeːɐt|nimmt nɪmt|nüssen ˈnʏsən|oktopus ˈɔktopʊs|otter ˈɔtɐ|panda ˈpanda
papagei papaˈɡaɪ|pinguin ˈpɪŋɡuiːn|pizza ˈpɪtsa|presst pʁɛst|programmieren pʁoɡʁaˈmiːʁən
putzt pʊtst|rat ʁaːt|reden ˈʁeːdən|regen ˈʁeːɡən|riesige ˈʁiːzɪɡə|riesigen ˈʁiːzɪɡən|rührt ʁyːɐt
sandwich ˈzɛntvɪtʃ|schießt ʃiːst|schildkröte ˈʃɪltˌkʁøːtə|schläft ʃlɛːft|schlüssel ˈʃlʏsəl
schnecken ˈʃnɛkən|schuh ʃuː|schuhkarton ˈʃuːkaʁˌtɔŋ|seinem ˈzaɪnəm|sich zɪç|sie ziː
skateboard ˈskeːtbɔːɐt|spaghetti ʃpaˈɡɛti|spiegelei ˈʃpiːɡəlˌaɪ|stempelt ˈʃtɛmpəlt
stiefel ˈʃtiːfəl|suppe ˈzʊpə|team tiːm|teekanne ˈteːˌkanə|teil taɪl|teilt taɪlt|tippt tɪpt
tolle ˈtɔlə|trinkt tʁɪŋkt|um ʊm|unter ˈʊntɐ|unterschreibt ʊntɐˈʃʁaɪpt
verschlafenes fɛɐˈʃlaːfənəs|vertrag fɛɐˈtʁaːk|voller ˈfɔlɐ|von fɔn|vor foːɐ|walross ˈvalʁɔs
waschbär ˈvaʃˌbɛːɐ|waschmaschine ˈvaʃmaˌʃiːnə|wasserhahn ˈvasɐˌhaːn|wecker ˈvɛkɐ|witz vɪts
wochenende ˈvɔxənˌɛndə|würstchen ˈvʏʁstçən|yoga ˈjoːɡa|zehn tseːn|ziege ˈtsiːɡə
zitrone tsiˈtʁoːnə|zu tsuː|zum tsʊm|zwei tsvaɪ|zähne ˈtsɛːnə|über ˈyːbɐ
"""

FRENCH = """
abeille abɛj|achète aʃɛt|adore adɔʁ|aigle ɛɡl|ans ɑ̃|apprend apʁɑ̃|au o|avec avɛk|avoue avu
baignoire bɛɲwaʁ|balai balɛ|banane banan|blague blaɡ|blaireau blɛʁo|bloc blɔk|boit bwa|bon bɔ̃
borde bɔʁd|botte bɔt|bowling buliŋ|boîte bwat|boîtes bwat|brosse bʁɔs|cactus kaktys|café kafe
canard kanaʁ|canoë kanɔe|carotte kaʁɔt|carottes kaʁɔt|cerf sɛʁ|chat ʃa|chaussure ʃosyʁ
chaussures ʃosyʁ|chaîne ʃɛn|chien ʃjɛ̃|chèvre ʃɛvʁ|citron sitʁɔ̃|clé kle|coder kɔde|conduit kɔ̃dɥi
conseil kɔ̃sɛj|contrat kɔ̃tʁa|crocodile kʁɔkɔdil|cuit kɥi|dans dɑ̃|de də|demande dəmɑ̃d|dents dɑ̃
depuis dəpɥi|des de|deux dø|dix dis|donne dɔn|dort dɔʁ|douche duʃ|du dy|emploi ɑ̃plwa|en ɑ̃
endormi ɑ̃dɔʁmi|escargots ɛskaʁɡo|fabrique fabʁik|fait fɛ|fois fwa|fourchette fuʁʃɛt|frigo fʁiɡo
fromage fʁɔmaʒ|félicite felisit|girafe ʒiʁaf|gnome ɡnom|gopher ɡɔfœʁ|grenouille ɡʁənuj
guitare ɡitaʁ|géante ʒeɑ̃t|hamster amstɛʁ|hippopotame ipɔpɔtam|huit ɥit|hérisson eʁisɔ̃
interroge ɛ̃tɛʁɔʒ|joue ʒu|koala kɔala|l'espace lɛspas|la la|laisse lɛs|lance lɑ̃s|lapin lapɛ̃
laver lave|laveur lavœʁ|le lə|les le|lion ljɔ̃|lit li|livre livʁ|loutre lutʁ|lève lɛv
machine maʃin|main mɛ̃|manchot mɑ̃ʃo|mange mɑ̃ʒ|melon məlɔ̃|message mesaʒ|morse mɔʁs|neuf nœf
noix nwa|noms nɔ̃|nouveau nuvo|nouvel nuvɛl|ours uʁs|pains pɛ̃|panda pɑ̃da|paresseux paʁesø
parlent paʁl|partage paʁtaʒ|perroquet pɛʁɔkɛ|pieds pje|pieuvre pjœvʁ|pizza pidza|pièces pjɛs
planche plɑ̃ʃ|plastique plastik|plat pla|pluie plɥi|plus ply|poisson pwasɔ̃|poliment pɔlimɑ̃
pomme pɔm|pour puʁ|poursuit puʁsɥi|pratique pʁatik|presse pʁɛs|qu'il kil|raconte ʁakɔ̃t
rapport ʁapɔʁ|raton ʁatɔ̃|rejoint ʁəʒwɛ̃|rempli ʁɑ̃pli|remue ʁəmy|renards ʁənaʁ|requin ʁəkɛ̃
retient ʁətjɛ̃|reçoit ʁəswa|robinet ʁɔbinɛ|roulettes ʁulɛt|résultats ʁezylta|réunion ʁeynjɔ̃
réveil ʁevɛj|salue saly|sandwich sɑ̃dwitʃ|saucisses sosis|se sə|ses se|signe siɲ|son sɔ̃|singe sɛ̃ʒ
soupe sup|souris suʁi|sous su|spaghettis spaɡeti|sur syʁ|tamponne tɑ̃pɔn|tape tap|terre tɛʁ
théière tejɛʁ|tortue tɔʁty|un œ̃|une yn|valise valiz|vers vɛʁ|verse vɛʁs|vides vid
voiture vwatyʁ|vole vɔl|week-end wikɛnd|yoga jɔɡa|à a|écureuil ekyʁœj|éléphant elefɑ̃|œuf œf
"""


def _listed(text):
    return dict(entry.split(" ", 1) for line in text.split("\n") for entry in line.split("|") if entry)


LISTED = {"de": _listed(GERMAN), "fr": _listed(FRENCH)}


# ── rules ─────────────────────────────────────────────────────────────────

def _stressed(sounds, nuclei, which):
    """Joins [sounds], marking the syllable of vowel number [which] from the end."""
    if len(nuclei) < 2:
        return "".join(sounds)
    at = nuclei[-which]
    start = at
    if start > 0 and sounds[start - 1] in ("j", "w"):
        start -= 1
    if start > 0 and sounds[start - 1] not in VOWELS:
        start -= 1
        if sounds[start] in ("r", "ɾ", "l") and start > 0 and sounds[start - 1] in ("p", "b", "t", "d", "k", "ɡ", "f"):
            start -= 1
    if not any(sound in VOWELS for sound in sounds[:start]):
        start = 0  # whatever opens the word belongs to its first syllable
    return "".join(sounds[:start]) + STRESS + "".join(sounds[start:])


VOWELS = ("a", "e", "i", "o", "u", "ɛ", "ɔ", "ɨ")


def spanish(word):
    plain = {"á": "a", "é": "e", "í": "i", "ó": "o", "ú": "u"}
    sounds, nuclei, marked = [], [], None
    i = 0
    while i < len(word):
        c, rest = word[i], word[i + 1:]
        vowel = plain.get(c, c)
        before = rest[:1]
        if vowel in "aeiou":
            glide = c in "iu" and (before in tuple("aeoáéó") or (i > 0 and word[i - 1] in "aeoáéó"))
            if glide:
                sounds.append("j" if c == "i" else "w")
            else:
                nuclei.append(len(sounds))
                if c in plain:
                    marked = len(nuclei) - 1
                sounds.append(vowel)
        elif word.startswith("ch", i):
            sounds.append("tʃ")
            i += 1
        elif word.startswith("ll", i):
            sounds.append("ʝ")
            i += 1
        elif word.startswith("rr", i):
            sounds.append("r")
            i += 1
        elif c == "q":
            sounds.append("k")
            i += 1 if before == "u" else 0
        elif c == "g" and before == "u" and rest[1:2] in tuple("eiéí"):
            sounds.append("ɡ")
            i += 1
        elif c == "c":
            sounds.append("s" if before in tuple("eiéí") else "k")
        elif c == "g":
            sounds.append("x" if before in tuple("eiéí") else "ɡ")
        elif c == "y":
            if before in tuple("aeiouáéíóú"):
                sounds.append("ʝ")
            elif len(word) == 1:
                sounds.append("i")
            else:
                sounds.append("j")
        elif c == "r":
            sounds.append("r" if i == 0 else "ɾ")
        elif c != "h":
            sounds.append({"j": "x", "ñ": "ɲ", "z": "s", "v": "b", "x": "ks", "ü": "w", "w": "w"}.get(c, c))
        i += 1
    if marked is not None:
        which = len(nuclei) - marked
    else:
        which = 2 if word[-1] in "aeiouns" else 1
    return _stressed(sounds, nuclei, min(which, len(nuclei) or 1))


def polish(word):
    soft = {"c": "tɕ", "s": "ɕ", "z": "ʑ", "n": "ɲ", "dz": "dʑ"}
    pairs = {"ch": "x", "cz": "tʂ", "sz": "ʂ", "rz": "ʐ", "dż": "dʐ", "dź": "dʑ", "dz": "dz"}
    single = {"ć": "tɕ", "ś": "ɕ", "ź": "ʑ", "ń": "ɲ", "ż": "ʐ", "ł": "w", "ó": "u", "w": "v", "h": "x",
              "c": "ts", "y": "ɨ", "e": "ɛ", "o": "ɔ", "g": "ɡ"}
    vowels = "aąeęioóuy"
    sounds, nuclei = [], []

    def vowel(sound):
        nuclei.append(len(sounds))
        sounds.append(sound)

    i = 0
    while i < len(word):
        two, c = word[i:i + 2], word[i]
        key = two if two == "dz" and word[i + 2:i + 3] == "i" else c
        after = word[i + len(key):i + len(key) + 1]
        if key in soft and after == "i" and two not in ("cz", "ch", "sz"):
            sounds.append(soft[key])
            i += len(key) + 1
            if not (i < len(word) and word[i] in vowels):
                vowel("i")
            continue
        if two in pairs:
            sounds.append(pairs[two])
            i += 2
            continue
        if c in "ąę":
            nasal = "ɔ" if c == "ą" else "ɛ"
            vowel(nasal)
            if after in ("p", "b"):
                sounds.append("m")
            elif after in ("t", "d", "c", "k", "g"):
                sounds.append("n")
            elif after:
                sounds.append("w")
        elif c == "i" and i + 1 < len(word) and word[i + 1] in vowels:
            sounds.append("j")
        elif c in vowels:
            vowel(single.get(c, c))
        else:
            sounds.append(single.get(c, c))
        i += 1

    voiceless = {"b": "p", "d": "t", "ɡ": "k", "v": "f", "z": "s", "ʐ": "ʂ", "ʑ": "ɕ",
                 "dz": "ts", "dʐ": "tʂ", "dʑ": "tɕ"}
    if sounds and sounds[-1] in voiceless:
        sounds[-1] = voiceless[sounds[-1]]
    for n in range(1, len(sounds)):
        if sounds[n] in ("ʐ", "v") and sounds[n - 1] in ("p", "t", "k", "x", "f", "s", "ʂ"):
            sounds[n] = voiceless[sounds[n]]
    return _stressed(sounds, nuclei, 2)


def ukrainian(word):
    table = dict(zip("абвгґдежзиіклмнопрстуфхцчшщ", (
        "a", "b", "ʋ", "ɦ", "ɡ", "d", "ɛ", "ʒ", "z", "ɪ", "i", "k", "l", "m", "n", "ɔ", "p", "r",
        "s", "t", "u", "f", "x", "ts", "tʃ", "ʃ", "ʃtʃ")))
    iotated = {"є": "ɛ", "ю": "u", "я": "a"}
    out = ""
    for i, c in enumerate(word):
        consonant_before = i > 0 and word[i - 1] in "бвгґджзклмнпрстфхцчшщ"
        if c in iotated:
            out += ("ʲ" if consonant_before else "j") + iotated[c]
        elif c == "ї":
            out += "ji"
        elif c == "й":
            out += "j"
        elif c == "ь":
            out += "ʲ"
        elif c not in "'’":
            out += table.get(c, c)
    return out


# ── IPA → Cyrillic ────────────────────────────────────────────────────────

SOFT = {"tɕ": "ц", "dʑ": "дз", "ɕ": "с", "ʑ": "з", "ɲ": "н", "ʎ": "л"}
IOTA = {"a": "я", "ɑ": "я", "e": "є", "ɛ": "є", "i": "і", "u": "ю", "ʊ": "ю", "o": "ьо", "ɔ": "ьо", "ə": "є"}
YOT = {"ja": "я", "jɑ": "я", "je": "є", "jɛ": "є", "ju": "ю", "jʊ": "ю", "ji": "ї", "jo": "йо", "jɔ": "йо"}
CYRILLIC = {
    "ŋɡ": "нґ", "ŋk": "нк", "aɪ": "ай", "aʊ": "ау", "ɔʏ": "ой", "ts": "ц", "tʃ": "ч", "tʂ": "ч", "dʒ": "дж", "dʐ": "дж",
    "a": "а", "ɑ": "а", "ɐ": "а", "e": "е", "ɛ": "е", "ə": "е", "i": "і", "ɪ": "і", "o": "о", "ɔ": "о",
    "u": "у", "ʊ": "у", "y": "ю", "ʏ": "ю", "ø": "ьо", "œ": "ьо", "ɨ": "и",
    "p": "п", "b": "б", "t": "т", "d": "д", "k": "к", "ɡ": "ґ", "f": "ф", "v": "в", "s": "с",
    "z": "з", "ʃ": "ш", "ʂ": "ш", "ʒ": "ж", "ʐ": "ж", "m": "м", "n": "н", "ŋ": "нг", "l": "л",
    "r": "р", "ʁ": "р", "ɾ": "р", "x": "х", "ç": "х", "h": "г", "w": "в", "ɥ": "ю", "j": "й", "ʝ": "й",
}
CYRILLIC_VOWELS = "аеєиіїоуюя"


def cyrillic(ipa, w="в"):
    """[w] is how the reader hears /w/ in that language."""
    text = ipa
    for noise in ("ː", "ˌ", "͡", "̯", "̩", "ʔ", "."):
        text = text.replace(noise, "")
    text = text.replace("ʝ", "j")
    for nasal, heard in (("ɑ̃", "ɑn"), ("ɔ̃", "ɔn"), ("ɛ̃", "ɛn"), ("œ̃", "ɛn")):
        text = text.replace(nasal, heard)
    out, stress, i = "", False, 0
    while i < len(text):
        if text[i] == STRESS:
            stress, i = True, i + 1
            continue
        piece = None
        soft = next((s for s in SOFT if text.startswith(s, i)), None)
        if soft:
            following = text[i + len(soft):i + len(soft) + 1]
            i += len(soft)
            if following in IOTA:
                piece = SOFT[soft] + IOTA[following]
                i += 1
            else:
                piece = SOFT[soft] + "ь"
        else:
            for size in (2, 1):
                chunk = text[i:i + size]
                if len(chunk) == size and (chunk in YOT or chunk in CYRILLIC):
                    piece = w if chunk == "w" else YOT.get(chunk) or CYRILLIC[chunk]
                    i += size
                    break
            if piece is None:
                raise ValueError(f"no Cyrillic for '{text[i]}' in {ipa}")
        if piece.startswith("ьо") and (not out or out[-1] in CYRILLIC_VOWELS):
            piece = "йо" if out else "ьо"
        if stress:
            for n, letter in enumerate(piece):
                if letter in CYRILLIC_VOWELS:
                    piece = piece[: n + 1] + ACUTE + piece[n + 1 :]
                    stress = False
                    break
        out += piece
    return out


def sound(language, word):
    if language == "uk":
        return None, ukrainian(word)
    if language == "es":
        ipa = spanish(word)
    elif language == "pl":
        ipa = polish(word)
    else:
        ipa = LISTED[language].get(word)
        if ipa is None:
            raise KeyError(f"{language}: no transcription for '{word}'")
    return cyrillic(ipa, w={"es": "у", "fr": "у", "pl": "ў"}.get(language, "в")), ipa
