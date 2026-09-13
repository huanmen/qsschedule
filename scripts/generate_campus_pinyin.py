from pathlib import Path
import json
from pypinyin import Style, lazy_pinyin

root = Path(__file__).resolve().parents[1]
places = json.loads(
    (root / "android/feature/timetable/src/main/assets/campus/places.json").read_text(encoding="utf-8")
)
names = []
for place in places.get("places", []):
    names.append(place.get("name", ""))
    names.extend(place.get("aliases") or [])
chars = {character for name in names for character in name if "\u4e00" <= character <= "\u9fff"}
extra = "东南西北门区楼馆室号园场馆厅堂桥路街巷宿舍公寓食堂图书馆实验教学综合办公行政文史理工艺体音美浅水湾创新创业"
chars = sorted(chars | {character for character in extra if "\u4e00" <= character <= "\u9fff"})
pairs = []
for character in chars:
    syllable = lazy_pinyin(character, style=Style.NORMAL)[0]
    pairs.append(f"{character}{syllable}")
table = "|".join(pairs)
out = root / "android/feature/timetable/src/main/kotlin/cn/qztc/timetable/feature/timetable/CampusPinyin.kt"
out.write_text(
    """package cn.qztc.timetable.feature.timetable

/** Compact pinyin for campus names. Matching is always on, not a separate search mode. */
internal object CampusPinyin {
    private val syllables: Map<Char, String> = TABLE.split('|').associate { token ->
        token.first() to token.substring(1)
    }

    fun full(text: String): String = buildString {
        for (character in text) {
            val syllable = syllables[character]
            if (syllable != null) append(syllable)
            else if (character.isLetterOrDigit()) append(character.lowercaseChar())
        }
    }

    fun initials(text: String): String = buildString {
        for (character in text) {
            val syllable = syllables[character]
            if (!syllable.isNullOrEmpty()) append(syllable.first())
            else if (character.isLetter()) append(character.lowercaseChar())
        }
    }

    fun matches(query: String, text: String): Boolean {
        val needle = compact(query)
        if (needle.isEmpty()) return false
        return full(text).contains(needle) ||
            initials(text).contains(needle) ||
            compact(text).contains(needle)
    }

    fun compact(value: String): String = value.lowercase().filter { it.isLetterOrDigit() }
}

private const val TABLE = \"%s\"
"""
    % table.replace("\\", "\\\\").replace("\"", "\\\""),
    encoding="utf-8",
)
print(f"wrote {out} chars={len(chars)}")
