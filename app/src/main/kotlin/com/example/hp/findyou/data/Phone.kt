package com.example.hp.findyou.data

private val formattedPhone = Regex("""\+?[0-9]+(?:-[0-9]+)*""")
private val mainlandMobile = Regex("""1[3-9][0-9]{9}""")
private val mainlandLandline = Regex("""(?:10|2[0-9]|[3-9][0-9]{2})[1-9][0-9]{6,7}""")
private val international = Regex("""\+[1-9][0-9]{6,14}""")

/** Checks syntax only. Preserve the user's dialing prefix instead of guessing their region. */
fun normalizePhone(input: String): String? {
    if (input.length > 64) return null
    val text = buildString {
        for (c in input) {
            append(
                when (c) {
                    in '０'..'９' -> '0' + (c - '０')
                    '＋' -> '+'
                    '－', '‑', '–' -> '-'
                    '（' -> '('
                    '）' -> ')'
                    '\u00a0', '\u202f', '\u3000' -> ' '
                    else -> c
                },
            )
        }
    }.replace(" ", "")
    val plain = text.replaceFirst(Regex("""\(([0-9]+)\)"""), "$1")
    if (!formattedPhone.matches(plain)) return null
    val number = plain.replace("-", "")
    val valid = when {
        number.startsWith("+86") -> {
            val national = number.drop(3)
            mainlandMobile.matches(national) || mainlandLandline.matches(national)
        }
        number.startsWith('+') -> international.matches(number)
        number.startsWith('0') -> mainlandLandline.matches(number.drop(1))
        else -> mainlandMobile.matches(number)
    }
    return number.takeIf { valid }
}
