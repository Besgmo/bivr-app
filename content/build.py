#!/usr/bin/env python3
"""Checks content/cards.py and writes cards.sql and image-prompts.md."""

import json
import re
import sys
import uuid
from pathlib import Path

from cards import CARDS
from english import WORDS
from sounds import sound

HERE = Path(__file__).resolve().parent
LANGUAGES = ("en", "uk", "es", "de", "fr", "pl")
SOURCE = "hackathon_2026"
NAMESPACE = uuid.UUID("6f1b0d7e-3c55-4a43-9b0c-2a6b1d0e5b11")
PARTS = ("noun", "verb", "noun")
# Topics these cards add to the app: slug, name, place in the list.
NEW_TOPICS = (("gnoland", "Gno.land", 1),)


def strip(token):
    """What the app keeps of a word in a phrase: letters, ' and -."""
    return re.sub(r"[^\w'-]|[\d_]", "", token).lower()


def stems(word):
    """The English endings the app's stemmer takes off."""
    found = {word}
    for ending, put in (("ies", "y"), ("ied", "y"), ("ing", ""), ("ed", ""), ("es", ""), ("s", "")):
        if word.endswith(ending) and len(word) > len(ending) + 1:
            found.add(word[: -len(ending)] + put)
    return found


def matches(token, keywords):
    """Which key word the app shows this token as, if any (see SentenceChipRow)."""
    candidates = stems(token)
    for i, keyword in enumerate(keywords):
        if keyword in candidates:
            return i
    for i, keyword in enumerate(keywords):
        for c in candidates:
            if (len(keyword) >= 4 and c.startswith(keyword)) or (len(c) >= 4 and keyword.startswith(c)):
                return i
    return None


def check():
    problems = []
    for number, (topic, _, _, _, text) in enumerate(CARDS, 1):
        for language in LANGUAGES:
            phrase, *keywords = text[language]
            keys = [k.lower() for k in keywords]
            hits = [matches(strip(t), keys) for t in phrase.split()]
            for i, keyword in enumerate(keywords):
                count = hits.count(i)
                if count != 1:
                    problems.append(f"#{number} {topic} {language}: '{keyword}' matches {count} words of '{phrase}'")
        for token in text["en"][0].split() + list(text["en"][1:]):
            if strip(token) not in WORDS:
                problems.append(f"#{number}: no transcription for '{strip(token)}'")
        for language in LANGUAGES[1:]:
            for token in text[language][0].split() + list(text[language][1:]):
                try:
                    sound(language, strip(token))
                except (KeyError, ValueError) as error:
                    problems.append(f"#{number}: {error}")
    return problems


def heard(language, word):
    """(Cyrillic respelling or None, IPA) of one word."""
    word = strip(word)
    return WORDS[word] if language == "en" else sound(language, word)


def whole(language, phrase):
    """A phrase transcription with one piece per word, so the app can show any
    word's own piece when it is tapped."""
    pieces = [heard(language, token) for token in phrase.split()]
    cyr = " ".join(p[0] for p in pieces) if pieces[0][0] else None
    return cyr, " ".join(p[1] for p in pieces)


def quote(value):
    return "'" + value.replace("'", "''") + "'"


def as_json(value):
    return quote(json.dumps(value, ensure_ascii=False)) + "::jsonb"


def cyrillic(phrase):
    return " ".join(WORDS[strip(t)][0] for t in phrase.split())


def sql():
    cards, translations = [], []
    for number, (topic, level, emoji, scene, text) in enumerate(CARDS, 1):
        phrase, *english = text["en"]
        card_id = str(uuid.uuid5(NAMESPACE, f"{SOURCE}:{number}"))
        keywords = [
            {"pos": part, "word": word, "transcription": WORDS[word][0], "translation_uk": uk}
            for word, part, uk in zip(english, PARTS, text["uk"][1:])
        ]
        cards.append("(" + ", ".join([
            str(number), quote(card_id), quote("emoji:" + emoji), quote(phrase), quote(cyrillic(phrase)),
            quote(text["uk"][0]), quote(scene), as_json(keywords), quote(topic), quote(level),
        ]) + ")")
        for language in LANGUAGES:
            translated, *words = text[language]
            cyr, ipa = whole(language, translated)
            each = [heard(language, w) for w in words]
            translations.append("(" + ", ".join([
                str(number), quote(language), quote(translated),
                as_json(dict(zip(english, words))),
                quote(cyr) if cyr else "null",
                as_json({k: h[0] for k, h in zip(english, each)}) if cyr else "null",
                as_json({k: h[1] for k, h in zip(english, each)}),
                quote(ipa),
            ]) + ")")
    topics = [
        "insert into topics (slug, name_translations, description_translations, sort_order, is_primary)\n"
        f"select {quote(slug)}, {as_json({language: name for language in LANGUAGES})}, '{{}}'::jsonb, {order}, false\n"
        f"where not exists (select 1 from topics where slug = {quote(slug)});"
        for slug, name, order in NEW_TOPICS
    ]
    mine = f"c.source_file = '{SOURCE}'"
    return "\n".join([
        f"-- {len(CARDS)} cards. Safe to run again: a card is found by its number and updated,",
        "-- and a picture that is already uploaded stays. To take the cards out again:",
        f"--   delete from card_translations where card_id in (select id from cards where source_file = '{SOURCE}');",
        f"--   delete from cards where source_file = '{SOURCE}';",
        "begin;",
        *topics,
        "with n (source_row, id, image_url, phrase_en, transcription, translation_uk, source_prompt,",
        "  keywords, topic, level) as (values",
        ",\n".join(cards),
        "), changed as (",
        "  update cards c set phrase_en = n.phrase_en, transcription = n.transcription,",
        "    translation_uk = n.translation_uk, source_prompt = n.source_prompt, keywords = n.keywords,",
        "    topic = n.topic, level = n.level,",
        "    image_url = case when c.image_url like 'emoji:%' then n.image_url else c.image_url end,",
        "    image_version = (extract(epoch from clock_timestamp()) * 1000)::bigint",
        f"  from n where {mine} and c.source_row = n.source_row",
        "  returning c.source_row",
        ")",
        "insert into cards (id, image_url, phrase_en, transcription, translation_uk, source_prompt,",
        "  source_file, source_row, keywords, topic, level)",
        "select n.id::uuid, n.image_url, n.phrase_en, n.transcription, n.translation_uk, n.source_prompt,",
        f"  '{SOURCE}', n.source_row, n.keywords, n.topic, n.level",
        "from n where n.source_row not in (select source_row from changed);",
        "with w (source_row, language, phrase, words, cyr, words_cyr, words_ipa, ipa) as (values",
        ",\n".join(translations),
        "), target as (",
        f"  select c.id as card_id, w.* from w join cards c on {mine} and c.source_row = w.source_row",
        "), changed as (",
        "  update card_translations t set phrase_translation = g.phrase, keyword_translations = g.words,",
        "    transcription = g.cyr, keyword_transcriptions = g.words_cyr,",
        "    keyword_transcriptions_ipa = g.words_ipa, transcription_ipa = g.ipa, updated_at = now()",
        "  from target g where t.card_id = g.card_id and t.language = g.language",
        "  returning t.card_id, t.language",
        ")",
        "insert into card_translations (card_id, language, phrase_translation, keyword_translations,",
        "  transcription, keyword_transcriptions, keyword_transcriptions_ipa, transcription_ipa)",
        "select g.card_id, g.language, g.phrase, g.words, g.cyr, g.words_cyr, g.words_ipa, g.ipa",
        "from target g where not exists (select 1 from changed u",
        "  where u.card_id = g.card_id and u.language = g.language);",
        "commit;",
        f"select source_row, topic, image_url, phrase_en from cards where source_file = '{SOURCE}' order by source_row;",
        "",
    ])


STYLE = (
    "A die-cut sticker of a funny 3D animated-film scene: expressive characters with detailed "
    "fur, feathers or skin, big glossy eyes, soft studio lighting, rich natural colours. The absurd "
    "action must be obvious at first glance. A thick, smooth, even pure white sticker border follows "
    "the outline of the whole character and its props. One sticker, centred, filling about 85% of a "
    "square 1:1 image. Outside the white border the background is one flat solid magenta (#FF00FF): "
    "no gradient, no shadow, no floor, no text, no letters, no frame."
)

def block(scene):
    return ["```text", f"Draw: {scene}.", f"Style: {STYLE}", "```", ""]


def prompts():
    lines = [
        "# Промти для Gemini: картинки одразу стікерами",
        "",
        "Копіюй блок цілком і встав у Gemini: стиль і біла обводка вже всередині.",
        "Фуксієвий фон так і має бути, я приберу його скриптом.",
        f"Усього карток: {len(CARDS)}. Зберігай у теку `content/images/` під номером: `01.png`, `02.png`, …",
        "",
    ]
    for number, (_, _, _, scene, text) in enumerate(CARDS, 1):
        lines += [f"## {number:02d}.png · {text['uk'][0]}", ""] + block(scene)
    return "\n".join(lines)


if __name__ == "__main__":
    problems = check()
    if problems:
        sys.exit("\n".join(problems))
    (HERE / "cards.sql").write_text(sql(), encoding="utf-8")
    (HERE / "image-prompts.md").write_text(prompts(), encoding="utf-8")
    topics = {c[0] for c in CARDS}
    print(f"{len(CARDS)} cards over {len(topics)} topics; cards.sql and image-prompts.md written")
